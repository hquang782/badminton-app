package com.devminton.club.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RateTest {
    private fun player(id: String, elo: Int = Elo.START) =
        Player(id = id, name = id, joinedAt = 1, elo = elo, eloSingles = elo + 10, eloDoubles = elo - 10)

    private val club = ClubData(players = listOf(player("a", 1600), player("b", 1450), player("c"), player("d", 1700)))

    private fun match(mode: MatchMode, kind: MatchKind, a: List<String>, b: List<String>) = MatchRecord(
        id = "m", mode = mode, kind = kind, court = 1, teamA = a, teamB = b,
        games = listOf(GameScore(21, 10), GameScore(21, 15)), startedAt = 1, endedAt = 2,
    )

    private fun Player.plus(c: EloChange?) =
        if (c == null) this else copy(elo = elo + c.overall, eloSingles = eloSingles + c.singles, eloDoubles = eloDoubles + c.doubles)

    @Test fun changesAddUpToWithMatch() {
        listOf(
            match(MatchMode.SINGLES, MatchKind.RANKED, listOf("a"), listOf("b")),
            match(MatchMode.DOUBLES, MatchKind.CHALLENGE, listOf("a", "b"), listOf("c", "d")),
            match(MatchMode.SINGLES, MatchKind.FRIENDLY, listOf("c"), listOf("d")),
        ).forEach { m ->
            val rated = club.rate(m)
            val applied = club.withMatch(m)
            assertEquals(applied.players, club.players.map { it.plus(rated.changes[it.id]) })
            assertEquals(applied.matches, listOf(rated.record))
        }
    }

    @Test fun friendlyChangesNothing() {
        val m = match(MatchMode.SINGLES, MatchKind.FRIENDLY, listOf("c"), listOf("d"))
        assertEquals(RatedMatch(m, emptyMap()), club.rate(m))
    }

    @Test fun sweepBetweenEqualsIsWorth18() {
        val even = ClubData(players = listOf(Player("x", "x", joinedAt = 1), Player("y", "y", joinedAt = 1)))
        val rated = even.rate(match(MatchMode.SINGLES, MatchKind.RANKED, listOf("x"), listOf("y")))
        assertEquals(EloChange(18, 18, 0), rated.changes["x"])
        assertEquals(EloChange(-18, -18, 0), rated.changes["y"])
        assertEquals(mapOf("x" to 1518, "y" to 1482), rated.record.eloAfter)
    }

    @Test fun removedPlayerIsStillRatedFromRoster() {
        val left = ClubData(players = listOf(player("a", 1650)))
        val full = left.withRoster(listOf(player("a", 1600), player("b", 1450)))
        assertEquals(1650, full.player("a")!!.elo)
        assertEquals(setOf("a", "b"), full.rate(match(MatchMode.SINGLES, MatchKind.RANKED, listOf("a"), listOf("b"))).changes.keys)
    }

    /** firestore.rules refuses a bigger step. */
    @Test fun changeNeverExceeds37() {
        for (a in 800..2400 step 50) for (b in 800..2400 step 50) for (won in listOf(true, false)) {
            assertTrue(kotlin.math.abs(Elo.delta(listOf(a), listOf(b), won, sweep = true)) <= 37)
        }
    }
}
