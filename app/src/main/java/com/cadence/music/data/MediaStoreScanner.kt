package com.cadence.music.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.cadence.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MediaStoreScanner {

    private val paletteRotation = listOf("cobalt", "amber", "sage", "terracotta")

    private val nonMusicPathTokens = listOf(
        "/recordings/",
        "/voice recorder/",
        "/voicerecorder/",
        "/call/",
        "/call recordings/",
        "/whatsapp audio/",
        "/whatsapp voice notes/",
        "/telegram/telegram audio/",
        "/notifications/",
        "/ringtones/",
        "/alarms/",
        "/screenrecorder/",
        "/podcasts/",
        "/audiobooks/",
    )

    suspend fun scanLocalAudio(
        context: Context,
        minDurationSec: Int = 30,
        filterNonMusic: Boolean = true,
        skipNomedia: Boolean = true,
    ): List<Track> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Track>()
        val minDurationMs = (minDurationSec.coerceIn(0, 120) * 1000L).coerceAtLeast(1_000L)
        @Suppress("DEPRECATION")
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= $minDurationMs"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"
        val nomediaDirCache = HashMap<String, Boolean>()

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

                while (cursor.moveToNext()) {
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val lowerPath = filePath.lowercase()
                    val durationMs = cursor.getLong(durationCol)
                    val mime = cursor.getString(mimeCol).orEmpty()

                    if (filterNonMusic) {
                        if (nonMusicPathTokens.any { token -> lowerPath.contains(token) }) continue
                        if (lowerPath.endsWith(".wav") && durationMs < 60_000L) continue
                    }

                    if (skipNomedia && filePath.isNotBlank()) {
                        val parentDir = File(filePath).parent
                        if (!parentDir.isNullOrBlank()) {
                            val hasNomedia = nomediaDirCache.getOrPut(parentDir) {
                                File(parentDir, ".nomedia").exists()
                            }
                            if (hasNomedia) continue
                        }
                    }

                    val id = cursor.getLong(idCol)
                    val albumId = cursor.getLong(albumIdCol)
                    val isLossless = mime.contains("flac", true) ||
                        mime.contains("wav", true) ||
                        mime.contains("alac", true)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    ).toString()
                    val artUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId,
                    ).toString()

                    result += Track(
                        id = id,
                        title = cursor.getString(titleCol).orEmpty().ifBlank { "Untitled Track" },
                        artist = cursor.getString(artistCol).orEmpty().ifBlank { "Unknown Artist" },
                        album = cursor.getString(albumCol).orEmpty().ifBlank { "Unknown Album" },
                        albumId = albumId,
                        durationMs = durationMs,
                        contentUri = contentUri,
                        artUri = artUri,
                        paletteKey = paletteRotation[(albumId.toInt() and Int.MAX_VALUE) % paletteRotation.size],
                        codecLabel = if (isLossless) "24-BIT / 96 kHz LOSSLESS" else "AAC 320 kbps",
                        isLossless = isLossless,
                    )
                }
            }
        }
        result
    }
}
