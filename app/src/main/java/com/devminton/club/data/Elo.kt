package com.devminton.club.data

import kotlinx.serialization.Serializable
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

/** What one match changes in one player's ratings. */
@Serializable
data class EloChange(val overall: Int, val singles: Int, val doubles: Int)

/** A finished match with its Elo filled in; [changes] is empty for unrated matches. */
data class RatedMatch(val record: MatchRecord, val changes: Map<String, EloChange>)

/** Computes a finished match's Elo; every player must be in [ClubData.players] (see [withRoster]). */
fun ClubData.rate(match: MatchRecord): RatedMatch {
    if (!match.kind.rated) return RatedMatch(match, emptyMap())

    val aWon = match.winner == 0
    val sweep = match.games.isSweep
    fun ratings(ids: List<String>, mode: MatchMode?) = ids.map { player(it)!!.rating(mode) }

    val overall = Elo.delta(ratings(match.teamA, null), ratings(match.teamB, null), aWon, sweep)
    val byMode = Elo.delta(ratings(match.teamA, match.mode), ratings(match.teamB, match.mode), aWon, sweep)

    val changes = (match.teamA + match.teamB).associateWith {
        val sign = if (it in match.teamA) 1 else -1
        EloChange(
            overall = sign * overall,
            singles = if (match.mode == MatchMode.SINGLES) sign * byMode else 0,
            doubles = if (match.mode == MatchMode.DOUBLES) sign * byMode else 0,
        )
    }
    val record = match.copy(
        eloDelta = changes.mapValues { it.value.overall },
        eloAfter = changes.mapValues { (id, change) -> player(id)!!.elo + change.overall },
    )
    return RatedMatch(record, changes)
}

/** Applies a finished match: computes Elo changes and appends the record. */
fun ClubData.withMatch(match: MatchRecord): ClubData {
    val (record, changes) = rate(match)
    return copy(
        players = players.map { p ->
            val c = changes[p.id] ?: return@map p
            p.copy(elo = p.elo + c.overall, eloSingles = p.eloSingles + c.singles, eloDoubles = p.eloDoubles + c.doubles)
        },
        matches = matches + record,
    )
}

/** Adds the players of [roster] who have left the club since, so a match in progress can still show and rate them. */
fun ClubData.withRoster(roster: List<Player>): ClubData {
    val gone = roster.filter { player(it.id) == null }
    return if (gone.isEmpty()) this else copy(players = players + gone)
}
