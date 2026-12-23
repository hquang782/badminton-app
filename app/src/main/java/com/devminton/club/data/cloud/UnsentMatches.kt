package com.devminton.club.data.cloud

import com.devminton.club.data.EloChange
import com.devminton.club.data.MatchRecord
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class UnsentMatch(
    val uid: String,
    val clubId: String,
    val record: MatchRecord,
    val changes: Map<String, EloChange>,
)

/**
 * Finished matches the server hasn't confirmed. Firestore queues writes itself, but forgets who to tell
 * when one is refused after a restart; this file is how we notice and send the match again.
 */
class UnsentMatches(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(UnsentMatch.serializer())
    private var items: List<UnsentMatch> = load()

    @Synchronized fun add(match: UnsentMatch) = save(items.filterNot { it.record.id == match.record.id } + match)

    @Synchronized fun remove(matchId: String) = save(items.filterNot { it.record.id == matchId })

    @Synchronized fun forUser(uid: String): List<UnsentMatch> = items.filter { it.uid == uid }

    private fun load(): List<UnsentMatch> {
        if (!file.exists()) return emptyList()
        return runCatching { json.decodeFromString(serializer, file.readText()) }.getOrElse {
            file.renameTo(File(file.parentFile, "${file.name}.broken-${System.currentTimeMillis()}"))
            emptyList()
        }
    }

    private fun save(next: List<UnsentMatch>) {
        items = next
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(serializer, next))
        tmp.renameTo(file)
    }
}
