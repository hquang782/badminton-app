package com.devminton.club.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Player(
    val id: String,
    val name: String,
    val nickname: String = "",
    val style: String = "",
    val racket: String = "",
    val joinedAt: Long,
    val elo: Int = Elo.START,
    val eloSingles: Int = Elo.START,
    val eloDoubles: Int = Elo.START,
) {
    fun rating(mode: MatchMode?) = when (mode) {
        MatchMode.SINGLES -> eloSingles
        MatchMode.DOUBLES -> eloDoubles
        null -> elo
    }

    /** "Tuấn Anh" from "Nguyễn Tuấn Anh". */
    val shortName: String
        get() = name.trim().split(" ").let { if (it.size >= 3) it.takeLast(2).joinToString(" ") else name }
}

@Serializable
enum class MatchMode(val label: String, val code: String) {
    SINGLES("Đơn", "1v1"),
    DOUBLES("Đôi", "2v2"),
}

@Serializable
enum class MatchKind(val label: String, val rated: Boolean) {
    RANKED("Xếp hạng", true),
    CHALLENGE("Thách đấu", true),
    FRIENDLY("Giao hữu", false),
}

@Serializable
data class GameScore(val a: Int, val b: Int) {
    val winner: Int get() = if (a > b) 0 else 1
}

/** Won without dropping a game, over more than one game (2-0, 3-0, ...). */
val List<GameScore>.isSweep: Boolean get() = size > 1 && all { it.winner == first().winner }

@Serializable
data class MatchRecord(
    val id: String,
    val mode: MatchMode,
    val kind: MatchKind,
    val court: Int,
    val teamA: List<String>,
    val teamB: List<String>,
    val games: List<GameScore>,
    val startedAt: Long,
    val endedAt: Long,
    /** Change of the overall rating per player id (empty for friendly matches). */
    val eloDelta: Map<String, Int> = emptyMap(),
    /** Overall rating per player id after this match, used for form charts. */
    val eloAfter: Map<String, Int> = emptyMap(),
) {
    val gamesA: Int get() = games.count { it.winner == 0 }
    val gamesB: Int get() = games.count { it.winner == 1 }
    val winner: Int get() = if (gamesA > gamesB) 0 else 1
    val winners: List<String> get() = if (winner == 0) teamA else teamB
    val losers: List<String> get() = if (winner == 0) teamB else teamA
    val durationMin: Long get() = (endedAt - startedAt) / 60_000

    fun involves(playerId: String) = playerId in teamA || playerId in teamB
    fun teamOf(playerId: String) = if (playerId in teamA) 0 else 1
    fun won(playerId: String) = teamOf(playerId) == winner
    fun partnerOf(playerId: String): String? =
        (if (playerId in teamA) teamA else teamB).firstOrNull { it != playerId }
    fun opponentsOf(playerId: String) = if (playerId in teamA) teamB else teamA
}

@Serializable
data class ClubData(
    val players: List<Player> = emptyList(),
    val matches: List<MatchRecord> = emptyList(),
    /** Shuttlecocks used per day, keyed by [dayKey]; a shuttle is reused across matches, so it's counted per day. */
    @SerialName("extraShuttles") val shuttlesByDay: Map<String, Int> = emptyMap(),
) {
    private val byId: Map<String, Player> by lazy { players.associateBy { it.id } }
    fun player(id: String): Player? = byId[id]
    fun names(ids: List<String>) = ids.joinToString(" & ") { player(it)?.shortName ?: "Đã xóa" }
}
