package com.cadence.music.applebridge

import com.cadence.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pure-Kotlin client contexts ordered for InnerTube /player audio stream fallback.
 */
enum class YouTubeClientContext(
    val clientName: String,
    val clientVersion: String,
    val androidSdkVersion: Int? = null,
    val userAgent: String,
) {
    ANDROID_VR(
        clientName = "ANDROID_VR",
        clientVersion = "1.60.19",
        androidSdkVersion = 32,
        userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
    ),
    IOS(
        clientName = "IOS",
        clientVersion = "19.45.4",
        userAgent = "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)",
    ),
    TVHTML5_SIMPLY_EMBEDDED_PLAYER(
        clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
        clientVersion = "2.0",
        userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
    ),
}

enum class AudioQualityTier {
    LOW,
    MEDIUM,
    HIGH,
}

enum class YouTubeSearchCategory(val params: String) {
    SONGS("EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"),
    ALBUMS("EgWKAQIYAWoKEAkQBRAKEAMQBA%3D%3D"),
    ARTISTS("EgWKAQIgAWoKEAkQBRAKEAMQBA%3D%3D"),
    PLAYLISTS("EgeKAQQoAEABagoQAxAEEAkQChAF"),
}

sealed class YouTubeBackendError {
    data class Unplayable(val videoId: String, val reason: String) : YouTubeBackendError()
    data class GeoBlocked(val videoId: String, val reason: String) : YouTubeBackendError()
    data class AgeRestricted(val videoId: String, val reason: String) : YouTubeBackendError()
    data class LoginRequired(val videoId: String, val reason: String) : YouTubeBackendError()
    data class NetworkError(val message: String, val statusCode: Int? = null) : YouTubeBackendError()
}

data class StreamResult(
    val url: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val expiresAtEpochMs: Long,
    val contentLength: Long,
    val clientUsed: YouTubeClientContext,
)

sealed class StreamResolutionOutcome {
    data class Success(val stream: StreamResult) : StreamResolutionOutcome()
    data class Failure(
        val error: YouTubeBackendError,
        val attemptedClients: List<YouTubeClientContext>,
    ) : StreamResolutionOutcome()
}

data class YouTubeSearchItem(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String,
    val isExplicit: Boolean,
    val category: YouTubeSearchCategory,
) {
    fun toCadenceTrack(fallbackId: Long = id.hashCode().toLong()): Track = Track(
        id = fallbackId,
        title = title,
        artist = artist,
        album = album,
        albumId = 0L,
        durationMs = durationMs,
        contentUri = null,
        artUri = artworkUrl.ifBlank { null },
        ytVideoId = id.takeIf { category == YouTubeSearchCategory.SONGS },
        isLossless = false,
        codecLabel = "YT Music",
    )
}

data class YouTubeQueueTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String,
    val isExplicit: Boolean,
) {
    fun toCadenceTrack(fallbackId: Long = videoId.hashCode().toLong()): Track = Track(
        id = fallbackId,
        title = title,
        artist = artist,
        album = album,
        albumId = 0L,
        durationMs = durationMs,
        contentUri = null,
        artUri = artworkUrl.ifBlank { null },
        ytVideoId = videoId,
        isLossless = false,
        codecLabel = "YT Music",
    )
}

interface YouTubeHttpTransport {
    suspend fun postJson(url: String, headers: Map<String, String>, body: String): Result<String>
    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): Result<String>
}

object DefaultYouTubeHttpTransport : YouTubeHttpTransport {
    private const val TIMEOUT_MS = 10_000

    override suspend fun postJson(
        url: String,
        headers: Map<String, String>,
        body: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw YouTubeHttpException(code, "HTTP $code from $url")
                }
                response
            } finally {
                conn.disconnect()
            }
        }
    }

    override suspend fun get(
        url: String,
        headers: Map<String, String>,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw YouTubeHttpException(code, "HTTP $code from $url")
                }
                response
            } finally {
                conn.disconnect()
            }
        }
    }
}

class YouTubeHttpException(
    val statusCode: Int,
    override val message: String,
) : RuntimeException(message)
