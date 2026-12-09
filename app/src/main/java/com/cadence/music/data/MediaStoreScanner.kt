package com.cadence.music.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.cadence.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaStoreScanner {

    private val paletteRotation = listOf("cobalt", "amber", "sage", "terracotta")

    suspend fun scanLocalAudio(context: Context): List<Track> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 15000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val albumId = cursor.getLong(albumIdCol)
                    val mime = cursor.getString(mimeCol).orEmpty()
                    val isLossless = mime.contains("flac", true) ||
                        mime.contains("wav", true) ||
                        mime.contains("alac", true)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()
                    val artUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()

                    result += Track(
                        id = id,
                        title = cursor.getString(titleCol).orEmpty().ifBlank { "Untitled Track" },
                        artist = cursor.getString(artistCol).orEmpty().ifBlank { "Unknown Artist" },
                        album = cursor.getString(albumCol).orEmpty().ifBlank { "Unknown Album" },
                        albumId = albumId,
                        durationMs = cursor.getLong(durationCol),
                        contentUri = contentUri,
                        artUri = artUri,
                        paletteKey = paletteRotation[(albumId.toInt() and Int.MAX_VALUE) % paletteRotation.size],
                        codecLabel = if (isLossless) "24-BIT / 96 kHz LOSSLESS" else "AAC 320 kbps",
                        isLossless = isLossless
                    )
                }
            }
        }
        result
    }

    fun sampleTracks(): List<Track> = listOf(
        Track(
            id = 101L,
            title = "Nocturne Glass",
            artist = "Sora Takahashi",
            album = "Rain Over Shibuya",
            albumId = 1L,
            durationMs = 224_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "cobalt",
            codecLabel = "24-BIT / 96 kHz LOSSLESS",
            isLossless = true,
            lyrics = listOf(
                "Crimson reflections across the midnight glass",
                "Every raindrop holds a signal from the avenue",
                "Static hums softly while the city slows down",
                "Hold the frequency until the skyline turns blue",
                "Neon drifts in stereo, weightless in the dark",
                "Stay inside the afterglow before the morning breaks"
            )
        ),
        Track(
            id = 102L,
            title = "Amber Solitude",
            artist = "Kaelen Vance",
            album = "Monolith & Sand",
            albumId = 2L,
            durationMs = 258_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "amber",
            codecLabel = "24-BIT / 192 kHz HI-RES",
            isLossless = true,
            lyrics = listOf(
                "Golden dust settles on the basalt stone",
                "Wind writes quiet geometry across the ridge",
                "No horizon left, only warm terracotta light",
                "Analog chords echoing through the open valley",
                "Slow down the pulse and breathe in the stillness",
                "Shadows lengthen as the desert turns to gold"
            )
        ),
        Track(
            id = 103L,
            title = "Emerald Static",
            artist = "Vespera",
            album = "Glasshouse Echoes",
            albumId = 3L,
            durationMs = 206_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "sage",
            codecLabel = "24-BIT / 96 kHz LOSSLESS",
            isLossless = true,
            lyrics = listOf(
                "Morning mist gathers beneath the iron dome",
                "Prism light splits through emerald leaves",
                "Soft percussion like rain on conservatory glass",
                "Every breath blooms in slow harmonic waves",
                "Let the green silence carry the melody home"
            )
        ),
        Track(
            id = 104L,
            title = "Velvet Eclipse",
            artist = "Mira Solis",
            album = "Obsidian Halo",
            albumId = 4L,
            durationMs = 242_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "terracotta",
            codecLabel = "DOLBY ATMOS · LOSSLESS",
            isLossless = true,
            lyrics = listOf(
                "Silk and shadow folding beneath a silver ring",
                "Sub-bass rising through the quiet atmosphere",
                "Violet corona burning at the edge of night",
                "Zero gravity inside the velvet frequency",
                "Watch the eclipse turn darkness into sound"
            )
        ),
        Track(
            id = 105L,
            title = "Afterglow Transit",
            artist = "Sora Takahashi",
            album = "Rain Over Shibuya",
            albumId = 1L,
            durationMs = 198_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "cobalt",
            codecLabel = "FLAC 24-BIT",
            isLossless = true,
            lyrics = listOf(
                "Last train gliding over wet steel rails",
                "Reflections blur into long crimson lines",
                "Headphones on while the platform disappears",
                "Everything slows to sixty beats a minute"
            )
        ),
        Track(
            id = 106L,
            title = "Dune Reverie",
            artist = "Kaelen Vance",
            album = "Monolith & Sand",
            albumId = 2L,
            durationMs = 231_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "amber",
            codecLabel = "AAC 320 kbps",
            isLossless = false,
            lyrics = listOf(
                "Warm tape hiss under twilight skies",
                "Footprints fade before the stars arrive",
                "Drift into the quiet amber horizon"
            )
        )
    )
}
