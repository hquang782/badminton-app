package com.devminton.club.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScorerTest {
    private val doubles = ScoreState(MatchConfig(MatchMode.DOUBLES, MatchKind.RANKED, 1, listOf("a1", "a2"), listOf("b1", "b2")))
    private val singles = ScoreState(MatchConfig(MatchMode.SINGLES, MatchKind.RANKED, 1, listOf("a"), listOf("b")))

    private fun ScoreState.points(vararg teams: Int) = teams.fold(this) { s, t -> s.point(t) }

    @Test fun serverRotatesPerBwfDoubles() {
        assertEquals("a1", doubles.server) // 0-0, right court
        assertEquals("b1", doubles.receiver)
        val s1 = doubles.point(0) // A wins on serve -> same server, swaps to left
        assertEquals("a1", s1.server)
        assertFalse(s1.serveFromRight)
        val s2 = s1.point(1) // B wins -> B serves at 1 (odd) from left, no swap
        assertEquals(1, s2.servingTeam)
        assertEquals("b2", s2.server)
        assertEquals("a1", s2.receiver)
        val s3 = s2.point(0) // A regains serve at 2 (even) -> right court player = a2
        assertEquals("a2", s3.server)
    }

    @Test fun elevenPointGameIntervalAndCap() {
        var s = ScoreState(singles.config.copy(points = 11))
        repeat(6) { s = s.point(0) }
        assertTrue(s.atInterval) // 6-0
        s = ScoreState(s.config)
        repeat(10) { s = s.point(0).point(1) } // 10-10
        assertTrue(s.isGamePoint(0).not() && s.point(0).isGamePoint(0))
        repeat(4) { s = s.point(0).point(1) } // 14-14
        assertEquals(listOf(GameScore(15, 14)), s.point(0).completed)
    }

    @Test fun swapPartnersOnlyMovesThatPair() {
        val s = doubles.swapPartners(0)
        assertEquals("a2", s.server)
        assertEquals("b1", s.receiver)
    }

    @Test fun singlesSidesFollowScoreParity() {
        val s = singles.points(0, 0, 0)
        assertEquals("a", s.server)
        assertFalse(s.serveFromRight)
    }

    @Test fun gameNeedsTwoPointLeadAndCapsAt30() {
        var s = singles
        repeat(20) { s = s.point(0).point(1) } // 20-20
        s = s.point(0)
        assertEquals(21, s.a); assertTrue(s.completed.isEmpty())
        s = s.point(0)
        assertEquals(listOf(GameScore(22, 20)), s.completed)

        var c = singles
        repeat(29) { c = c.point(0).point(1) } // 29-29
        c = c.point(1)
        assertEquals(GameScore(29, 30), c.completed.single())
        assertEquals(1, c.servingTeam) // game winner serves next game
    }

    @Test fun bestOfThree() {
        var s = singles
        repeat(21) { s = s.point(0) }
        repeat(21) { s = s.point(1) }
        assertFalse(s.finished); assertTrue(s.isDecider)
        repeat(21) { s = s.point(0) }
        assertTrue(s.finished); assertEquals(0, s.matchWinner)
        assertEquals(s, s.point(1)) // no scoring after match end
    }

    @Test fun eloIsZeroSumAndFavoursUpsets() {
        val p = listOf(Player("x", "X", joinedAt = 0, elo = 1500), Player("y", "Y", joinedAt = 0, elo = 1700))
        val m = MatchRecord("m", MatchMode.SINGLES, MatchKind.RANKED, 1, listOf("x"), listOf("y"),
            listOf(GameScore(21, 10), GameScore(21, 15)), 0, 1)
        val d = ClubData(p).withMatch(m)
        val gain = d.player("x")!!.elo - 1500
        assertTrue(gain > 20)
        assertEquals(-gain, d.player("y")!!.elo - 1700)
        assertEquals(gain, d.matches.single().eloDelta["x"])
    }

    @Test fun clockSetBackMidMatchStillEndsAfterItStarted() {
        val match = singles.copy(startedAt = 1_000)
        assertEquals(500L, match.toRecord("m", endedAt = 500).startedAt)
        assertEquals(1_000L, match.toRecord("m", endedAt = 2_000).startedAt)
    }

    @Test fun friendlyDoesNotChangeElo() {
        val p = listOf(Player("x", "X", joinedAt = 0), Player("y", "Y", joinedAt = 0))
        val m = MatchRecord("m", MatchMode.SINGLES, MatchKind.FRIENDLY, 1, listOf("x"), listOf("y"),
            listOf(GameScore(21, 10), GameScore(21, 15)), 0, 1)
        assertEquals(Elo.START, ClubData(p).withMatch(m).player("x")!!.elo)
    }

    @Test fun sampleDataIsConsistent() {
        val d = SampleData.build()
        assertEquals(80, d.matches.size)
        val initial = d.players.sumOf { d.eloHistory(it.id).first() }
        assertEquals(initial, d.players.sumOf { it.elo }) // zero-sum over the whole history
        d.players.forEach { p -> assertEquals(p.elo, d.eloHistory(p.id).last()) }
    }
}
