package com.devminton.club.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ShuttleTest {
    private val day = startOfToday()

    private fun match(id: String, endedAt: Long) = MatchRecord(
        id = id, mode = MatchMode.SINGLES, kind = MatchKind.FRIENDLY, court = 1,
        teamA = listOf("a"), teamB = listOf("b"), games = listOf(GameScore(21, 10)),
        startedAt = endedAt - 600_000, endedAt = endedAt,
    )

    @Test fun dayCountsShuttlesAndOnlyThatDaysMatches() {
        val data = ClubData(
            matches = listOf(match("yesterday", day - 1), match("m1", day + 3_600_000), match("m2", day + 7_200_000), match("tomorrow", day + 86_400_000)),
            shuttlesByDay = mapOf(dayKey(day) to 12, dayKey(day - 1) to 5),
        )
        val usage = data.shuttlesOn(day)
        assertEquals(12, usage.total)
        assertEquals(2, usage.matches)
        assertEquals(1f, usage.tubes)
    }

    @Test fun daysCoverWholeRangeIncludingEmptyDays() {
        val data = ClubData(shuttlesByDay = mapOf(dayKey(day) to 2))
        val days = data.shuttleDays(Period.WEEK.startMillis())
        assertEquals(7, days.size)
        assertEquals(day, days.last().start)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 2), days.map { it.usage.total })
    }
}
