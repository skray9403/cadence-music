package com.cadence.music.applebridge

import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.model.Track

enum class ExtensionCapability {
    SEARCH,
    STREAM_RESOLVE,
    UP_NEXT_RADIO,
    LYRICS,
    HOME_FEED,
    EXTERNAL_LIBRARY,
    OFFLINE_DOWNLOAD,
}

data class ExtensionManifest(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val capabilities: Set<ExtensionCapability>,
    val priority: Int,
    val enabled: Boolean = true,
    val requiresAuth: Boolean = false,
    val homepageUrl: String? = null,
)

sealed interface ExtensionHealthState {
    data object Ready : ExtensionHealthState
    data class Degraded(val reason: String) : ExtensionHealthState
    data object AuthRequired : ExtensionHealthState
    data object Disabled : ExtensionHealthState
    data class Error(val message: String) : ExtensionHealthState
}

data class ExtensionDescriptor(
    val manifest: ExtensionManifest,
    val health: ExtensionHealthState,
)

interface CadenceMusicExtension {
    val manifest: ExtensionManifest

    suspend fun search(
        query: String,
        category: YouTubeSearchCategory = YouTubeSearchCategory.SONGS,
    ): List<Track>

    suspend fun resolveStream(
        trackId: String,
        quality: AudioQualityTier = AudioQualityTier.HIGH,
    ): StreamResolutionOutcome

    suspend fun getUpNext(trackId: String): List<Track> = emptyList()

    suspend fun getLyrics(track: Track): LyricsDocument? = null

    suspend fun healthCheck(): ExtensionHealthState = ExtensionHealthState.Ready
}
