package com.devminton.club.data

import kotlin.math.pow
import kotlin.math.roundToInt

object Elo {
    const val START = 1500
    private const val K = 32.0

    fun expected(ratingA: Double, ratingB: Double) = 1.0 / (1.0 + 10.0.pow((ratingB - ratingA) / 400.0))

    /**
     * Rating change for team A (team B gets the negation). Team rating is the
     * average of its players; a sweep (2-0, 3-0) counts slightly more than a contested win.
     */
    fun delta(teamA: List<Int>, teamB: List<Int>, aWon: Boolean, sweep: Boolean): Int {
        val e = expected(teamA.average(), teamB.average())
        val margin = if (sweep) 1.15 else 1.0
        return (K * margin * ((if (aWon) 1.0 else 0.0) - e)).roundToInt()
    }

    fun tier(elo: Int): Tier = Tier.entries.first { elo >= it.min }
}

enum class Tier(val min: Int, val label: String) {
    DIAMOND(1800, "Kim Cương"),
    PLATINUM(1700, "Bạch Kim"),
    GOLD(1600, "Vàng"),
    SILVER(1500, "Bạc"),
    BRONZE(Int.MIN_VALUE, "Đồng"),
}

/** Applies a finished match: computes Elo changes and appends the record. */
fun ClubData.withMatch(match: MatchRecord): ClubData {
    if (!match.kind.rated) return copy(matches = matches + match)

    val aWon = match.winner == 0
    val sweep = match.games.isSweep
    fun ratings(ids: List<String>, mode: MatchMode?) = ids.map { player(it)!!.rating(mode) }

    val overall = Elo.delta(ratings(match.teamA, null), ratings(match.teamB, null), aWon, sweep)
    val byMode = Elo.delta(ratings(match.teamA, match.mode), ratings(match.teamB, match.mode), aWon, sweep)

    val updated = players.map { p ->
        val sign = when (p.id) {
            in match.teamA -> 1
            in match.teamB -> -1
            else -> return@map p
        }
        p.copy(
            elo = p.elo + sign * overall,
            eloSingles = if (match.mode == MatchMode.SINGLES) p.eloSingles + sign * byMode else p.eloSingles,
            eloDoubles = if (match.mode == MatchMode.DOUBLES) p.eloDoubles + sign * byMode else p.eloDoubles,
        )
    }
    val ids = match.teamA + match.teamB
    val record = match.copy(
        eloDelta = ids.associateWith { if (it in match.teamA) overall else -overall },
        eloAfter = updated.filter { it.id in ids }.associate { it.id to it.elo },
    )
    return copy(players = updated, matches = matches + record)
}
