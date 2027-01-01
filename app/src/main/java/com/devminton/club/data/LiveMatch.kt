package com.devminton.club.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/** The score before a point, and the team that won that point. */
@Serializable
data class PastPoint(val before: ScoreState, val team: Int)

/** The match being scored on this phone. */
@Serializable
data class LiveMatch(
    val state: ScoreState,
    /** The players as they were at the start: some may leave the club before the match ends. */
    val roster: List<Player> = emptyList(),
    /** Display team B on top when true ("Đổi sân"). */
    val sidesSwapped: Boolean = false,
    val history: List<PastPoint> = emptyList(),
    /** Fixed from the start, so a match saved twice around a crash is still one match. */
    val id: String = UUID.randomUUID().toString(),
) {
    /** Team whose last point can be taken back with "-1", if any. */
    val undoTeam: Int? get() = history.lastOrNull()?.team

    fun point(team: Int): LiveMatch =
        if (state.finished) this else copy(state = state.point(team), history = history + PastPoint(state, team))

    fun undo(): LiveMatch =
        history.lastOrNull()?.let { copy(state = it.before, history = history.dropLast(1)) } ?: this

    fun toggleServe(): LiveMatch = if (state.finished) this else copy(state = state.toggleServe())

    /** Swaps a pair's court positions; past states get the same correction so undo keeps working. */
    fun swapPartners(team: Int): LiveMatch =
        if (state.finished) this
        else copy(state = state.swapPartners(team), history = history.map { it.copy(before = it.before.swapPartners(team)) })
}

/** Keeps the match being scored on disk, as Android may close the app between two points. */
class LiveMatchStore(private val file: File) {
    /** [key] is the club and user the match belongs to. */
    @Serializable
    private data class Saved(val key: String, val match: LiveMatch)

    // Defaults are written out: an omitted startedAt would read back as the time of reading.
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Runs on every point, so only the most recent undo steps are kept. */
    fun save(key: String, match: LiveMatch) =
        file.writeAtomically(json.encodeToString(Saved.serializer(), Saved(key, match.copy(history = match.history.takeLast(MAX_UNDO)))))

    /** The saved match, or null when there is none for [key]. */
    fun load(key: String): LiveMatch? {
        if (!file.exists()) return null
        return runCatching { json.decodeFromString(Saved.serializer(), file.readText()) }.getOrNull()
            ?.takeIf { it.key == key }?.match
    }

    fun clear() { file.delete() }

    private companion object { const val MAX_UNDO = 30 }
}

/** Replaces the whole file or leaves the old one; File.renameTo can't replace a file on Windows and fails silently. */
fun File.writeAtomically(text: String) {
    val tmp = File(parentFile, "$name.tmp")
    tmp.writeText(text)
    Files.move(tmp.toPath(), toPath(), StandardCopyOption.REPLACE_EXISTING)
}
