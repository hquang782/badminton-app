package com.devminton.club.data.cloud

import com.devminton.club.data.GameScore
import com.devminton.club.data.MatchKind
import com.devminton.club.data.MatchMode
import com.devminton.club.data.MatchRecord
import com.devminton.club.data.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class MappingTest {

    private fun asStored(v: Any?): Any? {
        return when (v) {
            null -> null
            is Int -> v.toLong()
            is List<*> -> v.map { asStored(it) }
            is Map<*, *> -> v.mapValues { asStored(it.value) }
            else -> v
        }
    }

    @Test fun playerSurvivesRoundTrip() {
        val p = Player(
            id = "p1",
            name = "John",
            nickname = "Jo",
            style = "Aggressive",
            racket = "ProStaff",
            joinedAt = 1_000_000_000,
            elo = 1612,
            eloSingles = 1490,
            eloDoubles = 1701,
        )
        val map = asStored(p.toCloud()) as Map<String, Any?>
        assertEquals("id is not a key of toCloud()", false, map.containsKey("id"))
        assertEquals(p, playerFrom(p.id, map))
    }

    @Test fun matchSurvivesRoundTrip() {
        val m = MatchRecord(
            id = "m1",
            mode = MatchMode.DOUBLES,
            kind = MatchKind.RANKED,
            court = 1,
            teamA = listOf("a", "b"),
            teamB = listOf("c", "d"),
            games = listOf(GameScore(21, 18), GameScore(15, 21), GameScore(21, 19)),
            startedAt = 1_000_000_000L,
            endedAt = 1_000_001_200L,
            eloDelta = mapOf("p1" to 10, "p2" to -5),
            eloAfter = mapOf("p1" to 1622, "p2" to 1695),
        )
        val map = asStored(m.toCloud()) as Map<String, Any?>
        assertEquals("id is not a key of toCloud()", false, map.containsKey("id"))
        assertEquals(m, matchFrom(m.id, map))
    }

    @Test fun matchStoresPlainValues() {
        val m = MatchRecord(
            id = "m1",
            mode = MatchMode.DOUBLES,
            kind = MatchKind.RANKED,
            court = 1,
            teamA = listOf("a", "b"),
            teamB = listOf("c", "d"),
            games = listOf(GameScore(21, 18), GameScore(15, 21), GameScore(21, 19)),
            startedAt = 1_000_000_000L,
            endedAt = 1_000_001_200L,
        )
        val cloud = m.toCloud()
        assertEquals("DOUBLES", cloud["mode"])
        assertEquals("RANKED", cloud["kind"])
        assertEquals(
            listOf(mapOf("a" to 21, "b" to 18), mapOf("a" to 15, "b" to 21), mapOf("a" to 21, "b" to 19)),
            cloud["games"]
        )
    }

    @Test fun brokenDocumentsAreSkipped() {
        val m = MatchRecord(
            id = "m1",
            mode = MatchMode.SINGLES,
            kind = MatchKind.FRIENDLY,
            court = 1,
            teamA = listOf("a"),
            teamB = listOf("b"),
            games = listOf(GameScore(21, 10)),
            startedAt = 1L,
            endedAt = 2L,
        )
        assertEquals("x", matchFrom("x", m.toCloud())?.id)
        assertEquals(null, matchFrom("x", m.toCloud() + ("mode" to "TRIPLES")))
        assertEquals(null, playerFrom("x", emptyMap()))
        assertEquals(null, clubFrom("c", mapOf("name" to "A")))
        assertEquals(null, profileFrom(emptyMap()))
    }

    @Test fun matchesTheScreenCannotShowAreSkipped() {
        val base = mapOf<String, Any?>(
            "mode" to "SINGLES", "kind" to "FRIENDLY", "court" to 1, "teamA" to listOf("a"), "teamB" to listOf("b"),
            "games" to listOf(mapOf("a" to 21, "b" to 10)), "startedAt" to 1L, "endedAt" to 2L,
        )
        assertEquals("x", matchFrom("x", base)?.id)
        listOf(
            "teamA" to listOf("a", 1),
            "teamA" to emptyList<String>(),
            "teamB" to listOf("b", "c"),
            "mode" to "DOUBLES",
            "teamA" to listOf(" "),
            "teamB" to listOf("b/c"),
            "games" to emptyList<Any>(),
            "games" to List(6) { mapOf("a" to 21, "b" to 10) },
        ).forEach { assertEquals("$it", null, matchFrom("x", base + it)) }
    }

    @Test fun clubIsRead() {
        val result = clubFrom(
            "c1",
            mapOf("name" to "A", "ownerId" to "u1", "code" to "AB2CD3", "memberIds" to listOf("u1", "u2"))
        )
        assertEquals(ClubInfo("c1", "A", "u1", "AB2CD3", listOf("u1", "u2")), result)
    }

    @Test fun profileKeepsPending() {
        val result = profileFrom(mapOf("name" to "An", "pending" to mapOf("c1" to "Club")))
        assertEquals(UserProfile("An", "", "", "", mapOf("c1" to "Club")), result)
        assertEquals(UserProfile("An", "", "", "").toCloud().keys, setOf("name", "nickname", "style", "racket"))
    }
}