package com.cadence.music.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.cadence.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaStoreScanner {

    private val paletteRotation = listOf("terracotta", "cobalt", "sage", "amber")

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
                        codecLabel = if (isLossless) "FLAC Lossless" else "AAC 320 kbps",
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
            title = "Sunlit Courtyard",
            artist = "Maren Lind",
            album = "Clay & Geometry",
            albumId = 1L,
            durationMs = 228_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "terracotta",
            codecLabel = "FLAC 24-bit",
            isLossless = true,
            lyrics = listOf(
                "Warm clay walls hold the afternoon hush",
                "Shadows stretch slow across the stone arch",
                "Soft brass echoes in the open courtyard",
                "Stay until the ochre light turns deep"
            )
        ),
        Track(
            id = 102L,
            title = "Afternoon Plaster",
            artist = "Maren Lind",
            album = "Clay & Geometry",
            albumId = 1L,
            durationMs = 194_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "terracotta",
            codecLabel = "FLAC 24-bit",
            isLossless = true,
            lyrics = listOf(
                "Dust motes drift through a narrow window",
                "Cedar and linen in the quiet room",
                "Every note settles like dry terracotta"
            )
        ),
        Track(
            id = 103L,
            title = "Midnight Harbour",
            artist = "K. Solberg",
            album = "Tidal Nocturnes",
            albumId = 2L,
            durationMs = 262_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "cobalt",
            codecLabel = "FLAC 24-bit",
            isLossless = true,
            lyrics = listOf(
                "Harbour beacons blink on cobalt water",
                "Distant foghorn answers the breakwater",
                "Low cello hums beneath the pier",
                "Night tide pulls the horizon closer"
            )
        ),
        Track(
            id = 104L,
            title = "Silver Swell",
            artist = "K. Solberg",
            album = "Tidal Nocturnes",
            albumId = 2L,
            durationMs = 215_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "cobalt",
            codecLabel = "AAC 320 kbps",
            isLossless = false,
            lyrics = listOf(
                "Cold spray rising on the outer buoy",
                "Moonlight folds across the dark swell"
            )
        ),
        Track(
            id = 105L,
            title = "Glasshouse Morning",
            artist = "Eucalyptus Trio",
            album = "Glasshouse Studies",
            albumId = 3L,
            durationMs = 248_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "sage",
            codecLabel = "FLAC 24-bit",
            isLossless = true,
            lyrics = listOf(
                "Condensation beads on iron mullions",
                "Ferns uncurl in pale botanical green",
                "Brush snare whispers like garden rain"
            )
        ),
        Track(
            id = 106L,
            title = "Linen & Stone",
            artist = "Eucalyptus Trio",
            album = "Glasshouse Studies",
            albumId = 3L,
            durationMs = 187_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "sage",
            codecLabel = "FLAC 16-bit",
            isLossless = true,
            lyrics = listOf(
                "Quiet footsteps on the conservatory tile",
                "Acoustic guitar rings in humid air"
            )
        ),
        Track(
            id = 107L,
            title = "Tape Loop 04",
            artist = "Studio Noma",
            album = "Amber Reel",
            albumId = 4L,
            durationMs = 274_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "amber",
            codecLabel = "FLAC 24-bit",
            isLossless = true,
            lyrics = listOf(
                "Analog hiss warms the quarter-inch splice",
                "Golden Rhodes chords bloom in slow motion",
                "Tape wheels turn past midnight"
            )
        ),
        Track(
            id = 108L,
            title = "Sodium Streetlight",
            artist = "Studio Noma",
            album = "Amber Reel",
            albumId = 4L,
            durationMs = 203_000L,
            contentUri = null,
            artUri = null,
            paletteKey = "amber",
            codecLabel = "AAC 320 kbps",
            isLossless = false,
            lyrics = listOf(
                "Amber reflections on wet asphalt",
                "Late tram rattles past the corner cafe"
            )
        )
    )
}
