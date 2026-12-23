package com.devminton.club.data.cloud

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** A failure whose message can be shown to the user as is. */
class UserMessage(message: String) : Exception(message)

/** Who is signed in, their profile, and the clubs they belong to or asked to join. Used from the main thread. */
class AccountRepository(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val scope: CoroutineScope,
) {
    private val _authReady = MutableStateFlow(false)
    val authReady: StateFlow<Boolean> = _authReady.asStateFlow()
    private val _uid = MutableStateFlow<String?>(null)
    val uid: StateFlow<String?> = _uid.asStateFlow()
    private val _profile = MutableStateFlow<Loaded<UserProfile?>?>(null)
    val profile: StateFlow<Loaded<UserProfile?>?> = _profile.asStateFlow()
    private val _clubs = MutableStateFlow<Loaded<List<ClubInfo>>?>(null)
    val clubs: StateFlow<Loaded<List<ClubInfo>>?> = _clubs.asStateFlow()
    private val _notices = Channel<Notice>(Channel.UNLIMITED)
    val notices: Flow<Notice> = _notices.receiveAsFlow()

    val googleName: String get() = auth.currentUser?.displayName.orEmpty()

    private var listeners = emptyList<ListenerRegistration>()
    private val requestListeners = mutableMapOf<String, ListenerRegistration>()
    /** Requests being cancelled or answered here, whose disappearance must not be reported as a rejection. */
    private val settling = mutableSetOf<String>()

    init {
        auth.addAuthStateListener {
            val next = it.currentUser?.uid
            if (next != _uid.value) switchTo(next)
            _authReady.value = true
        }
    }

    suspend fun signIn(googleIdToken: String) {
        auth.signInWithCredential(GoogleAuthProvider.getCredential(googleIdToken, null)).await()
    }

    /** True when something saved on this phone hasn't reached the server (checked for up to 3 seconds). */
    suspend fun hasUnsyncedWrites(): Boolean =
        withTimeoutOrNull(3_000) { db.waitForPendingWrites().await(); true } == null

    fun signOut() = auth.signOut()

    /** Saves at once on this phone and syncs later. Each club is written on its own so one refusal can't undo the rest. */
    fun saveProfile(profile: UserProfile) {
        val uid = _uid.value ?: return
        val fields = profile.toCloud()
        user(uid).set(fields, SetOptions.merge())
        _clubs.value?.value.orEmpty().forEach { club(it.id).collection("members").document(uid).update(fields) }
    }

    /** Returns the new club's id. Needs a connection. */
    suspend fun createClub(name: String): String {
        val (uid, me) = signedIn()
        repeat(5) {
            val code = newClubCode()
            val codeRef = db.collection("clubCodes").document(code)
            val clubRef = db.collection("clubs").document()
            val created = db.runTransaction { tx ->
                val taken = tx.get(codeRef)
                // My own code means an earlier attempt went through and only the answer was lost.
                if (taken.exists()) return@runTransaction taken.getString("clubId") == clubRef.id
                tx.set(clubRef, mapOf(
                    "name" to name, "ownerId" to uid, "code" to code,
                    "createdAt" to FieldValue.serverTimestamp(), "memberIds" to listOf(uid),
                ))
                tx.set(clubRef.collection("members").document(uid), me.newPlayer(uid).toCloud())
                tx.set(codeRef, mapOf("clubId" to clubRef.id, "name" to name))
                true
            }.await()
            if (created) return clubRef.id
        }
        throw UserMessage("Chưa tạo được mã mời, hãy thử lại")
    }

    /** The club's (id, name) behind an invite code, or null when there is none. Needs a connection. */
    suspend fun findClub(code: String): Pair<String, String>? {
        val doc = db.collection("clubCodes").document(code).get(Source.SERVER).await()
        return (doc.getString("clubId") ?: return null) to doc.getString("name").orEmpty()
    }

    suspend fun requestJoin(clubId: String, clubName: String) {
        val (uid, me) = signedIn()
        val request = request(clubId, uid)
        db.runTransaction { tx ->
            // Already there when an earlier attempt went through but this phone missed the answer.
            if (!tx.get(request).exists()) tx.set(request, me.toCloud() + ("createdAt" to FieldValue.serverTimestamp()))
            tx.update(user(uid), FieldPath.of("pending", clubId), clubName)
        }.await()
    }

    suspend fun cancelRequest(clubId: String) {
        val (uid, _) = signedIn()
        settling += clubId
        try {
            db.runTransaction { tx ->
                tx.delete(request(clubId, uid))
                tx.update(user(uid), FieldPath.of("pending", clubId), FieldValue.delete())
            }.await()
        } catch (e: Exception) {
            // Kept on success until watchRequests sees the request gone from my profile.
            settling -= clubId
            throw e
        }
    }

    private fun switchTo(next: String?) {
        listeners.forEach { it.remove() }
        requestListeners.values.forEach { it.remove() }
        requestListeners.clear()
        settling.clear()
        // Cleared before the new uid shows, so nobody sees the previous user's data.
        _profile.value = null
        _clubs.value = null
        _uid.value = next
        listeners = if (next == null) emptyList() else listOf(
            user(next).addSnapshotListener(MetadataChanges.INCLUDE) { doc, _ ->
                if (doc == null) return@addSnapshotListener
                val profile = doc.data?.let(::profileFrom)
                _profile.value = Loaded(profile, !doc.metadata.isFromCache)
                watchRequests(next, profile?.pending.orEmpty())
            },
            db.collection("clubs").whereArrayContains("memberIds", next).addSnapshotListener(MetadataChanges.INCLUDE) { docs, _ ->
                if (docs == null) return@addSnapshotListener
                _clubs.value = Loaded(docs.mapNotNull { clubFrom(it.id, it.data) }, !docs.metadata.isFromCache)
            },
        )
    }

    private fun watchRequests(uid: String, pending: Map<String, String>) {
        settling.retainAll(pending.keys)
        (requestListeners.keys - pending.keys).forEach { requestListeners.remove(it)?.remove() }
        (pending.keys - requestListeners.keys).forEach { clubId ->
            requestListeners[clubId] = request(clubId, uid).addSnapshotListener(MetadataChanges.INCLUDE) { doc, _ ->
                if (doc != null && !doc.exists() && !doc.metadata.isFromCache && settling.add(clubId)) {
                    scope.launch { reportAnswer(uid, clubId, pending.getValue(clubId)) }
                }
            }
        }
    }

    /** The owner removed my request: they approved it if I can read the club now, and rejected it otherwise. */
    private suspend fun reportAnswer(uid: String, clubId: String, clubName: String) {
        val approved = try {
            club(clubId).get(Source.SERVER).await()
            true
        } catch (e: FirebaseFirestoreException) {
            // Anything else (no connection) proves nothing: ask again next time.
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                settling -= clubId
                return
            }
            false
        }
        // No longer pending means I cancelled it myself.
        if (_uid.value != uid || _profile.value?.value?.pending?.containsKey(clubId) != true) return
        val text = if (approved) "Bạn đã được duyệt vào CLB $clubName" else "Yêu cầu vào CLB $clubName bị từ chối"
        // Forgotten only once seen, so an unseen answer is reported again after a restart.
        _notices.trySend(Notice(text) {
            if (_uid.value == uid) user(uid).update(FieldPath.of("pending", clubId), FieldValue.delete())
        })
    }

    private fun signedIn(): Pair<String, UserProfile> {
        val uid = _uid.value
        val me = _profile.value?.value
        if (uid == null || me == null) throw UserMessage("Hãy đăng nhập lại")
        return uid to me
    }

    private fun user(uid: String) = db.collection("users").document(uid)
    private fun club(id: String) = db.collection("clubs").document(id)
    private fun request(clubId: String, uid: String) = club(clubId).collection("requests").document(uid)
}
