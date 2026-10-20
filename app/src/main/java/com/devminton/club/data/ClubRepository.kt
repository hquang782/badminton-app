package com.devminton.club.data

import android.content.Context
import com.devminton.club.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/** Club data kept in memory and mirrored to a JSON file in app storage. */
class ClubRepository(context: Context) {
    private val file = File(context.filesDir, "club.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<ClubData> = _data.asStateFlow()

    private fun load(): ClubData {
        if (file.exists()) {
            runCatching { json.decodeFromString<ClubData>(file.readText()) }.onSuccess { return it }
            // Unreadable: keep the file aside rather than overwrite the club's only copy.
            file.copyTo(File(file.parentFile, "club.broken-${System.currentTimeMillis()}.json"))
        }
        // Debug builds start with a demo club; release builds start empty.
        return (if (BuildConfig.DEBUG) SampleData.build() else ClubData()).also { persist(it) }
    }

    private fun persist(data: ClubData) {
        scope.launch {
            writeLock.withLock {
                val tmp = File(file.parentFile, "club.json.tmp")
                tmp.writeText(json.encodeToString(ClubData.serializer(), data))
                tmp.renameTo(file)
            }
        }
    }

    private fun mutate(block: (ClubData) -> ClubData) {
        _data.update(block)
        persist(_data.value)
    }

    fun addPlayer(name: String, nickname: String, style: String, racket: String) = mutate {
        it.copy(players = it.players + Player(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            nickname = nickname.trim(),
            style = style.trim(),
            racket = racket.trim(),
            joinedAt = System.currentTimeMillis(),
        ))
    }

    fun updatePlayer(id: String, name: String, nickname: String, style: String, racket: String) = mutate {
        it.copy(players = it.players.map { p ->
            if (p.id != id) p
            else p.copy(name = name.trim(), nickname = nickname.trim(), style = style.trim(), racket = racket.trim())
        })
    }

    /** Removes the member; their past matches stay so other players' Elo history is unchanged. */
    fun deletePlayer(id: String) = mutate { it.copy(players = it.players.filterNot { p -> p.id == id }) }

    fun recordMatch(match: MatchRecord) = mutate { it.withMatch(match) }

    /** Adds [delta] (may be negative) to the day's shuttle count, never below zero. */
    fun addShuttles(day: String, delta: Int) = mutate {
        val n = ((it.shuttlesByDay[day] ?: 0) + delta).coerceAtLeast(0)
        it.copy(shuttlesByDay = if (n == 0) it.shuttlesByDay - day else it.shuttlesByDay + (day to n))
    }

    /** Replaces everything with imported data. */
    fun replaceAll(data: ClubData) = mutate { data }

    fun resetToSample() = mutate { SampleData.build() }

    fun clearAll() = mutate { ClubData() }
}
