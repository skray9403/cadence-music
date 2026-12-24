package com.cadence.music.lyrics

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Pure-Kotlin offline lyrics cache storing fetched LyricsDocument JSON alongside downloaded tracks
 * so lyrics load instantly with zero network access (Apple Music iOS 26.2+ parity).
 */
class OfflineLyricsCache(private val cacheDir: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun fileFor(trackKey: String): File {
        val safe = trackKey.replace(Regex("[^A-Za-z0-9._-]"), "_").take(96)
        return File(cacheDir, "$safe.lyrics.json")
    }

    fun save(trackKey: String, document: LyricsDocument) {
        if (trackKey.isBlank() || document.lines.isEmpty()) return
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val target = fileFor(trackKey)
        val tmp = File(cacheDir, "${target.name}.tmp")
        tmp.writeText(json.encodeToString(document))
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText())
            tmp.delete()
        }
    }

    fun load(trackKey: String): LyricsDocument? {
        if (trackKey.isBlank()) return null
        val file = fileFor(trackKey)
        if (!file.exists()) return null
        return runCatching { json.decodeFromString<LyricsDocument>(file.readText()) }.getOrNull()
    }

    fun hasCached(trackKey: String): Boolean = trackKey.isNotBlank() && fileFor(trackKey).exists()
}
