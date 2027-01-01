package com.devminton.club.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LiveMatchTest {
    @get:Rule val dir = TemporaryFolder()
    private val file by lazy { File(dir.root, "live.json") }
    private val start = LiveMatch(
        ScoreState(MatchConfig(MatchMode.DOUBLES, MatchKind.RANKED, 1, listOf("a1", "a2"), listOf("b1", "b2")), startedAt = 5),
        roster = listOf(Player("a1", "An", joinedAt = 1)),
    )

    @Test fun changingServeKeepsUndo() {
        val before = start.point(0)
        val match = before.point(1).toggleServe()
        assertEquals(0, match.state.servingTeam)
        assertEquals(1, match.undoTeam)
        assertEquals(before, match.undo())
        assertEquals(start, match.undo().undo())
    }

    @Test fun undoReturnsToTheCorrectedServe() {
        assertEquals(1, start.toggleServe().point(0).undo().state.servingTeam)
    }

    @Test fun undoWithNothingToUndoChangesNothing() = assertEquals(start, start.undo())

    @Test fun matchSurvivesReopening() {
        val match = start.point(0).point(1).copy(sidesSwapped = true)
        LiveMatchStore(file).save("club/u", start)
        LiveMatchStore(file).save("club/u", match)
        assertEquals(match, LiveMatchStore(file).load("club/u"))
    }

    @Test fun startTimeIsKeptEvenWhenSavedAtOnce() {
        val match = LiveMatch(ScoreState(start.state.config))
        LiveMatchStore(file).save("club/u", match)
        Thread.sleep(5)
        assertEquals(match.state.startedAt, LiveMatchStore(file).load("club/u")!!.state.startedAt)
    }

    @Test fun otherClubsBrokenAndClearedMatchesAreNotLoaded() {
        val store = LiveMatchStore(file)
        assertNull(store.load("club/u"))
        store.save("club/u", start)
        assertNull(store.load("other/u"))
        store.clear()
        assertNull(store.load("club/u"))
        file.writeText("{oops")
        assertNull(store.load("club/u"))
    }
}
