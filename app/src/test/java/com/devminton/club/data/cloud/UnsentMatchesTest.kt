package com.devminton.club.data.cloud

import com.devminton.club.data.EloChange
import com.devminton.club.data.GameScore
import com.devminton.club.data.MatchKind
import com.devminton.club.data.MatchMode
import com.devminton.club.data.MatchRecord
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UnsentMatchesTest {
    @get:Rule val dir = TemporaryFolder()
    private val file by lazy { File(dir.root, "unsent.json") }

    private fun unsent(id: String, uid: String = "u") = UnsentMatch(
        uid, "club",
        MatchRecord(id, MatchMode.SINGLES, MatchKind.RANKED, 1, listOf("a"), listOf("b"), listOf(GameScore(21, 9)), 1, 2),
        mapOf("a" to EloChange(18, 18, 0), "b" to EloChange(-18, -18, 0)),
    )

    @Test fun survivesReopening() {
        UnsentMatches(file).add(unsent("m1"))
        assertEquals(listOf(unsent("m1")), UnsentMatches(file).forUser("u"))
    }

    @Test fun removesOnlyThatMatch() {
        val store = UnsentMatches(file)
        store.add(unsent("m1")); store.add(unsent("m2"))
        store.remove("m1")
        assertEquals(listOf("m2"), UnsentMatches(file).forUser("u").map { it.record.id })
    }

    @Test fun addingTwiceKeepsOne() {
        val store = UnsentMatches(file)
        store.add(unsent("m1")); store.add(unsent("m1"))
        assertEquals(1, store.forUser("u").size)
    }

    @Test fun otherUsersMatchesStayHidden() {
        val store = UnsentMatches(file)
        store.add(unsent("m1", uid = "someone"))
        assertEquals(emptyList<UnsentMatch>(), store.forUser("u"))
        assertEquals(1, store.forUser("someone").size)
    }

    @Test fun brokenFileIsKeptAside() {
        file.writeText("{oops")
        val store = UnsentMatches(file)
        assertEquals(emptyList<UnsentMatch>(), store.forUser("u"))
        store.add(unsent("m1"))
        assertEquals(1, UnsentMatches(file).forUser("u").size)
        assertEquals(1, dir.root.listFiles()!!.count { it.name.startsWith("unsent.json.broken") })
    }
}
