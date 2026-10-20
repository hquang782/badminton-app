package com.devminton.club.data

import java.util.Calendar

enum class Period(val label: String) {
    WEEK("Tuần"), MONTH("Tháng"), SEASON("Mùa");

    fun startMillis(now: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        when (this) {
            WEEK -> c.add(Calendar.DAY_OF_YEAR, -6)
            MONTH -> c.set(Calendar.DAY_OF_MONTH, 1)
            SEASON -> c.set(Calendar.DAY_OF_YEAR, 1)
        }
        return c.timeInMillis
    }
}

fun startOfToday(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** "2026-10-20" for the local day containing [time]; key of [ClubData.shuttlesByDay]. */
fun dayKey(time: Long = System.currentTimeMillis()): String = Calendar.getInstance().run {
    timeInMillis = time
    "%04d-%02d-%02d".format(get(Calendar.YEAR), get(Calendar.MONTH) + 1, get(Calendar.DAY_OF_MONTH))
}

/** Shuttles in a tube, the unit clubs buy them in. */
const val SHUTTLES_PER_TUBE = 12

data class ShuttleDay(
    /** Shuttles used that day. */
    val total: Int,
    /** Matches played that day. */
    val matches: Int,
) {
    val tubes: Float get() = total.toFloat() / SHUTTLES_PER_TUBE
}

/** Shuttle usage of the local day starting at [dayStart]. */
fun ClubData.shuttlesOn(dayStart: Long): ShuttleDay = ShuttleDay(
    total = shuttlesByDay[dayKey(dayStart)] ?: 0,
    matches = matches.count { it.endedAt in dayStart..<dayStart + 86_400_000 },
)

/** One local day of shuttle usage. */
data class ShuttleDayAt(val start: Long, val usage: ShuttleDay)

/** Every local day from [since] through today, oldest first, including days without shuttles. */
fun ClubData.shuttleDays(since: Long, now: Long = System.currentTimeMillis()): List<ShuttleDayAt> {
    val c = Calendar.getInstance().apply { timeInMillis = since }
    val days = mutableListOf<ShuttleDayAt>()
    while (c.timeInMillis <= now) {
        days += ShuttleDayAt(c.timeInMillis, shuttlesOn(c.timeInMillis))
        c.add(Calendar.DAY_OF_YEAR, 1)
    }
    return days
}

data class PlayerStats(
    val played: Int,
    val wins: Int,
    val eloGain: Int,
    /** Positive = current win streak, negative = current losing streak. */
    val streak: Int,
    val bestStreak: Int,
    /** Most recent last. */
    val form: List<Boolean>,
) {
    val losses get() = played - wins
    val winRate get() = if (played == 0) 0f else wins.toFloat() / played
}

/** Matches of a player, oldest first. */
fun ClubData.matchesOf(playerId: String, mode: MatchMode? = null, since: Long = 0L) =
    matches.filter { it.involves(playerId) && (mode == null || it.mode == mode) && it.endedAt >= since }
        .sortedBy { it.endedAt }

fun ClubData.statsFor(playerId: String, mode: MatchMode? = null, since: Long = 0L): PlayerStats {
    val list = matchesOf(playerId, mode, since)
    val results = list.map { it.won(playerId) }
    var streak = 0
    for (r in results.asReversed()) {
        if (streak == 0) streak = if (r) 1 else -1
        else if (r && streak > 0) streak++
        else if (!r && streak < 0) streak--
        else break
    }
    var best = 0; var run = 0
    results.forEach { if (it) { run++; best = maxOf(best, run) } else run = 0 }
    return PlayerStats(
        played = list.size,
        wins = results.count { it },
        eloGain = list.sumOf { it.eloDelta[playerId] ?: 0 },
        streak = streak,
        bestStreak = best,
        form = results.takeLast(10),
    )
}

data class Relation(val otherIds: List<String>, val played: Int, val wins: Int) {
    val winRate get() = if (played == 0) 0f else wins.toFloat() / played
}

/** Doubles partners ordered by chemistry (win rate, then games played). */
fun ClubData.partnersOf(playerId: String): List<Relation> =
    matchesOf(playerId, MatchMode.DOUBLES)
        .groupBy { it.partnerOf(playerId) }
        .filterKeys { it != null }
        .map { (partner, ms) -> Relation(listOf(partner!!), ms.size, ms.count { it.won(playerId) }) }
        .sortedWith(compareByDescending<Relation> { it.winRate * minOf(it.played, 5) }.thenByDescending { it.played })

/** Individual opponents ordered by how often they met. */
fun ClubData.rivalsOf(playerId: String): List<Relation> {
    val tally = mutableMapOf<String, IntArray>()
    matchesOf(playerId).forEach { m ->
        m.opponentsOf(playerId).forEach { o ->
            val t = tally.getOrPut(o) { IntArray(2) }
            t[0]++; if (m.won(playerId)) t[1]++
        }
    }
    return tally.map { (id, t) -> Relation(listOf(id), t[0], t[1]) }.sortedByDescending { it.played }
}

/** Overall Elo after each rated match, oldest first, starting from the initial rating. */
fun ClubData.eloHistory(playerId: String): List<Int> {
    val points = matchesOf(playerId).mapNotNull { it.eloAfter[playerId] }
    val first = matchesOf(playerId).firstOrNull { it.eloAfter.containsKey(playerId) }
    val start = first?.let { it.eloAfter[playerId]!! - (it.eloDelta[playerId] ?: 0) } ?: player(playerId)?.elo ?: Elo.START
    return listOf(start) + points
}

data class RankRow(val player: Player, val rating: Int, val stats: PlayerStats)

fun ClubData.leaderboard(mode: MatchMode?, period: Period): List<RankRow> {
    val since = period.startMillis()
    return players.map { RankRow(it, it.rating(mode), statsFor(it.id, mode, since)) }
        .sortedWith(compareByDescending<RankRow> { it.rating }.thenByDescending { it.stats.wins })
}

fun ClubData.overallRank(playerId: String, mode: MatchMode? = null): Int =
    players.sortedByDescending { it.rating(mode) }.indexOfFirst { it.id == playerId } + 1
