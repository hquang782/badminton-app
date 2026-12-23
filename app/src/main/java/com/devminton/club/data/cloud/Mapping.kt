package com.devminton.club.data.cloud

import com.devminton.club.data.Elo
import com.devminton.club.data.GameScore
import com.devminton.club.data.MatchKind
import com.devminton.club.data.MatchMode
import com.devminton.club.data.MatchRecord
import com.devminton.club.data.Player

/** [pending] maps club id to club name for join requests awaiting approval; it is written separately from [toCloud]. */
data class UserProfile(
    val name: String,
    val nickname: String = "",
    val style: String = "",
    val racket: String = "",
    val pending: Map<String, String> = emptyMap(),
)

data class ClubInfo(val id: String, val name: String, val ownerId: String, val code: String, val memberIds: List<String>)

data class JoinRequest(val uid: String, val profile: UserProfile)

fun UserProfile.toCloud(): Map<String, Any?> =
    mapOf("name" to name, "nickname" to nickname, "style" to style, "racket" to racket)

fun Player.toCloud(): Map<String, Any?> = mapOf(
    "name" to name, "nickname" to nickname, "style" to style, "racket" to racket, "joinedAt" to joinedAt,
    "elo" to elo, "eloSingles" to eloSingles, "eloDoubles" to eloDoubles,
)

/** This user as a fresh member of a club. */
fun UserProfile.newPlayer(uid: String): Player =
    Player(id = uid, name = name, nickname = nickname, style = style, racket = racket, joinedAt = System.currentTimeMillis())

fun MatchRecord.toCloud(): Map<String, Any?> = mapOf(
    "mode" to mode.name, "kind" to kind.name, "court" to court, "teamA" to teamA, "teamB" to teamB,
    "games" to games.map { mapOf("a" to it.a, "b" to it.b) },
    "startedAt" to startedAt, "endedAt" to endedAt, "eloDelta" to eloDelta, "eloAfter" to eloAfter,
)

// Readers return null for documents this version can't understand, so one bad document never breaks the club.

fun profileFrom(map: Map<String, Any?>): UserProfile? {
    return UserProfile(
        name = map.text("name") ?: return null,
        nickname = map.text("nickname").orEmpty(),
        style = map.text("style").orEmpty(),
        racket = map.text("racket").orEmpty(),
        pending = map.entriesOf("pending") { it as? String },
    )
}

fun playerFrom(id: String, map: Map<String, Any?>): Player? {
    return Player(
        id = id,
        name = map.text("name") ?: return null,
        nickname = map.text("nickname").orEmpty(),
        style = map.text("style").orEmpty(),
        racket = map.text("racket").orEmpty(),
        joinedAt = map.long("joinedAt") ?: return null,
        elo = map.int("elo") ?: Elo.START,
        eloSingles = map.int("eloSingles") ?: Elo.START,
        eloDoubles = map.int("eloDoubles") ?: Elo.START,
    )
}

fun matchFrom(id: String, map: Map<String, Any?>): MatchRecord? {
    val mode = MatchMode.entries.firstOrNull { it.name == map["mode"] } ?: return null
    return MatchRecord(
        id = id,
        mode = mode,
        kind = MatchKind.entries.firstOrNull { it.name == map["kind"] } ?: return null,
        court = map.int("court") ?: return null,
        teamA = map.team("teamA", mode) ?: return null,
        teamB = map.team("teamB", mode) ?: return null,
        games = (map["games"] as? List<*>)?.map {
            val game = it as? Map<*, *>
            GameScore((game?.get("a") as? Number)?.toInt() ?: return null, (game["b"] as? Number)?.toInt() ?: return null)
        }?.takeIf { it.size in 1..5 } ?: return null,
        startedAt = map.long("startedAt") ?: return null,
        endedAt = map.long("endedAt") ?: return null,
        eloDelta = map.entriesOf("eloDelta") { (it as? Number)?.toInt() },
        eloAfter = map.entriesOf("eloAfter") { (it as? Number)?.toInt() },
    )
}

fun clubFrom(id: String, map: Map<String, Any?>): ClubInfo? {
    return ClubInfo(
        id = id,
        name = map.text("name") ?: return null,
        ownerId = map.text("ownerId") ?: return null,
        code = map.text("code") ?: return null,
        memberIds = map.strings("memberIds") ?: return null,
    )
}

private fun Map<String, Any?>.text(key: String) = this[key] as? String
private fun Map<String, Any?>.int(key: String) = (this[key] as? Number)?.toInt()
private fun Map<String, Any?>.long(key: String) = (this[key] as? Number)?.toLong()
private fun Map<String, Any?>.strings(key: String) = (this[key] as? List<*>)?.filterIsInstance<String>()

/** The screens index players by team size and use ids as document paths. */
private fun Map<String, Any?>.team(key: String, mode: MatchMode): List<String>? =
    (this[key] as? List<*>)
        ?.takeIf { it.size == if (mode == MatchMode.SINGLES) 1 else 2 }
        ?.map { (it as? String)?.takeIf { id -> id.isNotBlank() && '/' !in id } ?: return null }

private fun <T : Any> Map<String, Any?>.entriesOf(key: String, read: (Any?) -> T?): Map<String, T> =
    (this[key] as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) ->
        val value = read(v)
        if (k is String && value != null) k to value else null
    }.toMap()
