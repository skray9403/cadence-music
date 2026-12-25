package com.cadence.music.applebridge

import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.model.Track

/**
 * Built-in YouTube Music extension wrapping R5's [YouTubeInnerTubeClient].
 */
class YouTubeMusicExtension(
    private val client: YouTubeInnerTubeClient = YouTubeInnerTubeClient(),
    priority: Int = 100,
    enabled: Boolean = true,
) : CadenceMusicExtension {

    override val manifest: ExtensionManifest = ExtensionManifest(
        id = EXTENSION_ID,
        name = "YouTube Music (Built-In)",
        version = "1.0.0",
        author = "Cadence",
        capabilities = setOf(
            ExtensionCapability.SEARCH,
            ExtensionCapability.STREAM_RESOLVE,
            ExtensionCapability.UP_NEXT_RADIO,
            ExtensionCapability.LYRICS,
        ),
        priority = priority,
        enabled = enabled,
        requiresAuth = false,
        homepageUrl = "https://music.youtube.com",
    )

    override suspend fun search(
        query: String,
        category: YouTubeSearchCategory,
    ): List<Track> = client.search(query, category)
        .getOrThrow()
        .mapIndexed { idx, item -> item.toCadenceTrack(fallbackId = (item.id.hashCode().toLong() shl 4) + idx) }

    override suspend fun resolveStream(
        trackId: String,
        quality: AudioQualityTier,
    ): StreamResolutionOutcome = client.resolveStream(trackId, quality)

    override suspend fun getUpNext(trackId: String): List<Track> =
        client.fetchUpNextQueue(trackId)
            .getOrThrow()
            .mapIndexed { idx, item -> item.toCadenceTrack(fallbackId = (item.videoId.hashCode().toLong() shl 4) + idx) }

    override suspend fun getLyrics(track: Track): LyricsDocument? {
        val durationSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 }
        return client.fetchSyncedLyrics(
            title = track.title,
            artist = track.artist,
            durationSec = durationSec,
        )
    }

    override suspend fun healthCheck(): ExtensionHealthState = ExtensionHealthState.Ready

    companion object {
        const val EXTENSION_ID = "cadence.builtin.youtube"
    }
}
