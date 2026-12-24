package com.cadence.music.data.importer

data class ImportedTrackStub(
    val title: String,
    val artist: String,
    val durationMs: Long = 0L,
    val isrc: String? = null,
)

/**
 * Zero-API-key playlist importer extracting track stubs from Spotify /embed/playlist HTML
 * and Apple Music serialized-server-data JSON payloads.
 */
object ExternalPlaylistImporter {
    private val SPOTIFY_TRACK_REGEX = Regex(
        """"title"\s*:\s*"([^"]+)"[^\}]{0,240}?"subtitle"\s*:\s*"([^"]+)"[^\}]{0,240}?"duration"\s*:\s*(\d+)""",
    )
    private val APPLE_SONG_REGEX = Regex(
        """"name"\s*:\s*"([^"]+)"[^\}]{0,300}?"artistName"\s*:\s*"([^"]+)"[^\}]{0,300}?"durationInMillis"\s*:\s*(\d+)""",
    )

    fun parseSpotifyEmbedHtml(html: String): List<ImportedTrackStub> =
        SPOTIFY_TRACK_REGEX.findAll(html).map { m ->
            ImportedTrackStub(
                title = m.groupValues[1],
                artist = m.groupValues[2],
                durationMs = m.groupValues[3].toLongOrNull() ?: 0L,
            )
        }.toList()

    fun parseAppleMusicServerData(json: String): List<ImportedTrackStub> =
        APPLE_SONG_REGEX.findAll(json).map { m ->
            ImportedTrackStub(
                title = m.groupValues[1],
                artist = m.groupValues[2],
                durationMs = m.groupValues[3].toLongOrNull() ?: 0L,
            )
        }.toList()
}
