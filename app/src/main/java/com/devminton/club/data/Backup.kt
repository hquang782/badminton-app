package com.devminton.club.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Whole-club export: the only way to move data between phones, as there is no server. */
@Serializable
data class BackupFile(
    val app: String = APP,
    val version: Int = VERSION,
    val exportedAt: Long,
    val data: ClubData,
) {
    companion object {
        const val APP = "devminton"
        const val VERSION = 1
    }
}

object Backup {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    fun encode(data: ClubData, now: Long = System.currentTimeMillis()): String =
        json.encodeToString(BackupFile.serializer(), BackupFile(exportedAt = now, data = data))

    /** Reads an export, or a raw `club.json` copied off a phone; throws with a user-facing message otherwise. */
    fun decode(text: String): BackupFile {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }
            .getOrElse { throw IllegalArgumentException("File không phải JSON hợp lệ") }
        val file = when {
            root["app"]?.jsonPrimitive?.content == BackupFile.APP -> {
                val version = root["version"]?.jsonPrimitive?.int ?: 0
                require(version <= BackupFile.VERSION) { "File được xuất từ phiên bản app mới hơn, hãy cập nhật app" }
                readOrFail { json.decodeFromJsonElement<BackupFile>(root) }
            }
            "players" in root -> BackupFile(exportedAt = 0, data = readOrFail { json.decodeFromJsonElement<ClubData>(JsonObject(root)) })
            else -> throw IllegalArgumentException("File không phải dữ liệu Devminton")
        }
        require(file.data.players.distinctBy { it.id }.size == file.data.players.size) { "File có thành viên bị trùng mã" }
        return file
    }

    private inline fun <T> readOrFail(block: () -> T): T =
        runCatching(block).getOrElse { throw IllegalArgumentException("Dữ liệu trong file bị lỗi hoặc thiếu") }
}
