package com.cadence.music.applebridge

import java.io.File

data class OfflineCacheConfig(
    val cacheRootDir: File,
    val maxAudioBytes: Long = 512L * 1024L * 1024L,
    val maxArtworkBytes: Long = 64L * 1024L * 1024L,
    val maxLyricsBytes: Long = 16L * 1024L * 1024L,
)

sealed interface DownloadStatus {
    data object NotDownloaded : DownloadStatus
    data object Queued : DownloadStatus
    data class Downloading(val progress: Float) : DownloadStatus
    data class Completed(val localPath: String) : DownloadStatus
    data class Failed(val reason: String) : DownloadStatus
}

data class CachedTrackRecord(
    val trackId: String,
    val providerId: String,
    val localAudioPath: String? = null,
    val localArtworkPath: String? = null,
    val localLyricsPath: String? = null,
    val byteSize: Long = 0L,
    val audioBytes: Long = 0L,
    val artworkBytes: Long = 0L,
    val lyricsBytes: Long = 0L,
    val lastAccessedEpochMs: Long = 0L,
    val pinnedOffline: Boolean = false,
)

data class CacheStats(
    val totalAudioBytes: Long,
    val totalArtworkBytes: Long,
    val totalLyricsBytes: Long,
    val entryCount: Int,
    val hitCount: Long,
    val missCount: Long,
    val evictionCount: Long,
)

class OfflineCacheMissException(
    val trackId: String,
    override val message: String = "No cached offline copy for track '$trackId'",
) : RuntimeException(message)
