package com.devminton.club.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupTest {
    @Test fun roundTripKeepsEverything() {
        val data = SampleData.build()
        val file = Backup.decode(Backup.encode(data, now = 42))
        assertEquals(42, file.exportedAt)
        assertEquals(data.players, file.data.players)
        assertEquals(data.matches, file.data.matches)
        assertEquals(data.shuttlesByDay, file.data.shuttlesByDay)
    }

    @Test fun acceptsRawClubJson() {
        val file = Backup.decode("""{"players":[{"id":"p1","name":"An","joinedAt":1}],"matches":[]}""")
        assertEquals("An", file.data.players.single().name)
    }

    @Test fun rejectsForeignOrNewerFiles() {
        assertThrows(IllegalArgumentException::class.java) { Backup.decode("not json") }
        assertThrows(IllegalArgumentException::class.java) { Backup.decode("""{"hello":1}""") }
        val e = assertThrows(IllegalArgumentException::class.java) { Backup.decode("""{"app":"devminton","version":99,"exportedAt":1,"data":{}}""") }
        assertEquals("File được xuất từ phiên bản app mới hơn, hãy cập nhật app", e.message)
    }
}
