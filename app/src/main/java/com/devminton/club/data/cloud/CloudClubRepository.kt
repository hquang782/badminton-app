package com.devminton.club.data.cloud

import com.devminton.club.data.ClubData
import com.devminton.club.data.MatchRecord
import com.devminton.club.data.Player
import com.devminton.club.data.rate
import com.devminton.club.data.withRoster
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QueryDocumentSnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/** The club that is open right now, mirrored live from Firestore. Used from the main thread. */
class CloudClubRepository(
    private val db: FirebaseFirestore,
    private val unsent: UnsentMatches,
    private val scope: CoroutineScope,
    private val currentUid: () -> String?,
) {
    private data class Open(val clubId: String, val uid: String, val isOwner: Boolean)

    private val _data = MutableStateFlow(ClubData())
    val data: StateFlow<ClubData> = _data.asStateFlow()
    /** Join requests to answer; always empty for members who aren't the owner. */
    private val _requests = MutableStateFlow(emptyList<JoinRequest>())
    val requests: StateFlow<List<JoinRequest>> = _requests.asStateFlow()
    private val _notices = Channel<Notice>(Channel.UNLIMITED)
    val notices: Flow<Notice> = _notices.receiveAsFlow()

    /** Changes whenever another club, or the same one as another user, is open. */
    private val _openKey = MutableStateFlow<String?>(null)
    val openKey: StateFlow<String?> = _openKey.asStateFlow()

    private var open: Open? = null
    private var listeners = emptyList<ListenerRegistration>()
    private var pushedProfile: UserProfile? = null
    private val resending = Mutex()
    /** Matches refused for good, waiting for the user to see that before they are dropped. */
    private val refused = mutableSetOf<String>()

    /** Shows [club] as [uid]; nulls close it. Repeating the same call changes nothing. */
    fun open(club: ClubInfo?, uid: String?) {
        val next = if (club == null || uid == null) null else Open(club.id, uid, club.ownerId == uid)
        if (next == open) return
        open = next
        _openKey.value = next?.let { "${it.clubId}/${it.uid}" }
        pushedProfile = null
        _data.value = ClubData()
        _requests.value = emptyList()
        listen()
    }

    /** Copies profile edits made before joining, or while another write was refused, onto my member entry. */
    fun syncMyProfile(profile: UserProfile) {
        val at = open ?: return
        val me = _data.value.player(at.uid) ?: return
        val fields = profile.toCloud()
        // Once per edit: a refused write would otherwise come back and be sent again forever.
        if (profile == pushedProfile || me.toCloud().filterKeys { it in fields } == fields) return
        pushedProfile = profile
        members(at.clubId).document(at.uid).update(fields)
    }

    /**
     * Saves a finished match and its Elo without waiting for the server. [roster] holds the players as they
     * were when the match started, as some may have left since; those get no Elo.
     */
    fun recordMatch(match: MatchRecord, roster: List<Player>) {
        val at = open ?: return
        val here = _data.value.players.mapTo(mutableSetOf()) { it.id }
        val rated = _data.value.withRoster(roster).rate(match)
        val item = UnsentMatch(at.uid, at.clubId, rated.record, rated.changes)
        unsent.add(item)
        send(item, here)
            .addOnSuccessListener { unsent.remove(match.id) }
            .addOnFailureListener { scope.launch { resendUnsent(at.uid) } }
    }

    /** Sends matches the server refused or never confirmed, including those from before a restart. */
    suspend fun resendUnsent(uid: String) = resending.withLock {
        while (currentUid() == uid) {
            val item = unsent.forUser(uid).firstOrNull { it.record.id !in refused } ?: break
            try {
                db.waitForPendingWrites().await()
                resend(item)
                unsent.remove(item.record.id)
            } catch (e: FirebaseFirestoreException) {
                // Signed out meanwhile: the refusal says nothing about this match.
                if (currentUid() != uid) break
                if (e.code == PERMISSION_DENIED) {
                    val id = item.record.id
                    refused += id
                    val text = "Không lưu được trận ${item.record.gamesA}-${item.record.gamesB}: bạn không còn quyền ghi vào CLB đó"
                    _notices.trySend(Notice(text) {
                        unsent.remove(id)
                        refused -= id
                    })
                } else {
                    delay(RETRY_MS)
                }
            }
        }
    }

    /** Adds [delta] (may be negative) to the day's shuttle count, never below zero. */
    fun addShuttles(day: String, delta: Int) {
        val at = open ?: return
        val change = delta.coerceAtLeast(-(_data.value.shuttlesByDay[day] ?: 0))
        if (change == 0) return
        club(at.clubId).collection("shuttles").document(day)
            .set(mapOf("count" to FieldValue.increment(change.toLong())), SetOptions.merge())
            .addOnFailureListener { _notices.trySend(Notice("Số cầu vừa được máy khác sửa, đã cập nhật lại")) }
    }

    suspend fun approve(request: JoinRequest) {
        val clubRef = club((open ?: return).clubId)
        val requestRef = clubRef.collection("requests").document(request.uid)
        db.runTransaction { tx ->
            // Read again: the profile may be newer than the one on screen, or the request gone.
            val profile = tx.get(requestRef).data?.let(::profileFrom)
                ?: throw FirebaseFirestoreException("answered", FirebaseFirestoreException.Code.NOT_FOUND)
            tx.set(clubRef.collection("members").document(request.uid), profile.newPlayer(request.uid).toCloud())
            tx.update(clubRef, "memberIds", FieldValue.arrayUnion(request.uid))
            tx.delete(requestRef)
        }.await()
    }

    suspend fun reject(uid: String) {
        val requestRef = club((open ?: return).clubId).collection("requests").document(uid)
        db.runTransaction { tx ->
            if (!tx.get(requestRef).exists()) throw FirebaseFirestoreException("answered", FirebaseFirestoreException.Code.NOT_FOUND)
            tx.delete(requestRef)
        }.await()
    }

    /** Removes a member, or leaves the club when [id] is me. Past matches stay. */
    suspend fun removeMember(id: String) {
        val clubRef = club((open ?: return).clubId)
        db.runTransaction { tx ->
            // Imported members without an account are not in memberIds.
            val hasAccount = (tx.get(clubRef).get("memberIds") as? List<*>).orEmpty().contains(id)
            if (hasAccount) tx.update(clubRef, "memberIds", FieldValue.arrayRemove(id))
            tx.delete(members(clubRef.id).document(id))
        }.await()
    }

    private suspend fun resend(item: UnsentMatch) {
        if (matches(item.clubId).document(item.record.id).get(Source.SERVER).await().exists()) return
        // A member may be removed between reading the list and sending, so a refusal gets a second try.
        repeat(2) { attempt ->
            val here = members(item.clubId).get(Source.SERVER).await().mapTo(mutableSetOf()) { it.id }
            try {
                send(item, here).await()
                return
            } catch (e: FirebaseFirestoreException) {
                if (e.code != PERMISSION_DENIED || attempt == 1) throw e
            }
        }
    }

    /** One atomic write: the match can't be stored without its Elo, nor its Elo counted twice. */
    private fun send(item: UnsentMatch, here: Set<String>): Task<Void> {
        val batch = db.batch()
        batch.set(
            matches(item.clubId).document(item.record.id),
            item.record.toCloud() + mapOf("recordedBy" to item.uid, "savedAt" to FieldValue.serverTimestamp()),
        )
        item.changes.filterKeys { it in here }.forEach { (id, change) ->
            batch.update(members(item.clubId).document(id), mapOf(
                "elo" to FieldValue.increment(change.overall.toLong()),
                "eloSingles" to FieldValue.increment(change.singles.toLong()),
                "eloDoubles" to FieldValue.increment(change.doubles.toLong()),
            ))
        }
        return batch.commit()
    }

    private fun listen() {
        listeners.forEach { it.remove() }
        val at = open
        listeners = if (at == null) emptyList() else listOfNotNull(
            members(at.clubId).follow { docs -> _data.value = _data.value.copy(players = docs.mapNotNull { playerFrom(it.id, it.data) }) },
            // shortcut: loads every match of the club, switch to a savedAt cursor before ~50,000 reads a day
            matches(at.clubId).orderBy("endedAt").follow { docs -> _data.value = _data.value.copy(matches = docs.mapNotNull { matchFrom(it.id, it.data) }) },
            club(at.clubId).collection("shuttles").follow { docs ->
                _data.value = _data.value.copy(shuttlesByDay = docs.associate { it.id to (it.getLong("count") ?: 0).toInt() }.filterValues { it > 0 })
            },
            if (at.isOwner) club(at.clubId).collection("requests").orderBy("createdAt").follow { docs ->
                _requests.value = docs.mapNotNull { doc -> profileFrom(doc.data)?.let { JoinRequest(doc.id, it) } }
            } else null,
        )
    }

    private fun Query.follow(onDocs: (List<QueryDocumentSnapshot>) -> Unit): ListenerRegistration {
        val at = open
        return addSnapshotListener { docs, error ->
            if (at != open) return@addSnapshotListener
            if (docs != null) onDocs(docs.toList())
            // A refused listener is dead for good; if the club is still open shortly after, start over.
            if (error != null) scope.launch { delay(RELISTEN_MS); if (at == open) listen() }
        }
    }

    private fun club(id: String) = db.collection("clubs").document(id)
    private fun members(clubId: String) = club(clubId).collection("members")
    private fun matches(clubId: String) = club(clubId).collection("matches")

    private companion object {
        const val RETRY_MS = 30_000L
        const val RELISTEN_MS = 3_000L
    }
}
