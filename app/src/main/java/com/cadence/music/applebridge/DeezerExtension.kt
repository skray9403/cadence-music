package com.cadence.music.applebridge

import com.cadence.music.model.Track
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder

/**
 * Pure-Kotlin Deezer extension supporting search, stream/preview URL resolution
 * (with optional ARL-cookie auth header hook), and artist top tracks / track radio.
 */
class DeezerExtension(
    private val config: DeezerConfig = DeezerConfig(),
    private val transport: YouTubeHttpTransport = DefaultYouTubeHttpTransport,
    priority: Int = config.priority,
    enabled: Boolean = config.enabled,
) : CadenceMusicExtension {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override val manifest: ExtensionManifest = ExtensionManifest(
        id = config.id,
        name = config.displayName,
        version = "1.0.0",
        author = "Cadence",
        capabilities = setOf(
            ExtensionCapability.SEARCH,
            ExtensionCapability.STREAM_RESOLVE,
            ExtensionCapability.UP_NEXT_RADIO,
        ),
        priority = priority,
        enabled = enabled,
        requiresAuth = false,
        homepageUrl = "https://www.deezer.com",
    )

    override suspend fun healthCheck(): ExtensionHealthState {
        val url = "${config.normalizedBaseUrl()}/search?q=test&limit=1"
        val res = transport.get(url, authHeaders())
        return if (res.isSuccess) {
            ExtensionHealthState.Ready
        } else {
            val code = (res.exceptionOrNull() as? YouTubeHttpException)?.statusCode
            if (code == 401 || code == 403) ExtensionHealthState.AuthRequired
            else ExtensionHealthState.Error(res.exceptionOrNull()?.message ?: "Deezer health check failed")
        }
    }

    override suspend fun search(
        query: String,
        category: YouTubeSearchCategory,
    ): List<Track> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "${config.normalizedBaseUrl()}/search?q=$encoded"
        val body = transport.get(url, authHeaders()).getOrThrow()
        val data = json.parseToJsonElement(body).jsonObject["data"]?.jsonArray ?: return emptyList()
        return parseTrackArray(data)
    }

    override suspend fun resolveStream(
        trackId: String,
        quality: AudioQualityTier,
    ): StreamResolutionOutcome {
        val url = "${config.normalizedBaseUrl()}/track/$trackId"
        val body = transport.get(url, authHeaders()).getOrElse { ex ->
            val code = (ex as? YouTubeHttpException)?.statusCode
            return if (code == 401 || code == 403) {
                StreamResolutionOutcome.Failure(YouTubeBackendError.LoginRequired(trackId, "Deezer auth required"), emptyList())
            } else {
                StreamResolutionOutcome.Failure(YouTubeBackendError.NetworkError(ex.message ?: "Deezer track fetch failed", code), emptyList())
            }
        }
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return StreamResolutionOutcome.Failure(YouTubeBackendError.NetworkError("Malformed Deezer track JSON"), emptyList())

        val streamUrl = obj["stream_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: obj["preview"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return StreamResolutionOutcome.Failure(YouTubeBackendError.Unplayable(trackId, "No preview/stream URL"), emptyList())

        val bitrateKbps = when (quality) {
            AudioQualityTier.LOW -> 128
            AudioQualityTier.MEDIUM -> 256
            AudioQualityTier.HIGH -> if (config.arlCookie.isNullOrBlank()) 128 else 320
        }
        return StreamResolutionOutcome.Success(
            StreamResult(
                url = streamUrl,
                mimeType = "audio/mpeg",
                bitrateKbps = bitrateKbps,
                expiresAtEpochMs = System.currentTimeMillis() + 6L * 60L * 60L * 1000L,
                contentLength = 0L,
                clientUsed = YouTubeClientContext.ANDROID_VR,
            )
        )
    }

    override suspend fun getUpNext(trackId: String): List<Track> {
        val radioUrl = "${config.normalizedBaseUrl()}/track/$trackId/radio"
        val body = transport.get(radioUrl, authHeaders()).getOrNull()
            ?: return emptyList()
        val data = runCatching { json.parseToJsonElement(body).jsonObject["data"]?.jsonArray }.getOrNull()
            ?: return emptyList()
        return parseTrackArray(data)
    }

    private fun authHeaders(): Map<String, String> {
        val arl = config.arlCookie?.trim().orEmpty()
        return if (arl.isNotEmpty()) mapOf("Cookie" to "arl=$arl") else emptyMap()
    }

    private fun parseTrackArray(arr: JsonArray): List<Track> =
        arr.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull
                ?: obj["id"]?.jsonPrimitive?.longOrNull?.toString()
                ?: return@mapIndexedNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val artist = obj["artist"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull
                ?: "Unknown Artist"
            val albumObj = obj["album"]?.jsonObject
            val album = albumObj?.get("title")?.jsonPrimitive?.contentOrNull.orEmpty()
            val coverUrl = albumObj?.get("cover_xl")?.jsonPrimitive?.contentOrNull
                ?: albumObj?.get("cover_big")?.jsonPrimitive?.contentOrNull
                ?: albumObj?.get("cover_medium")?.jsonPrimitive?.contentOrNull
            val durationSec = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
            Track(
                id = id.hashCode().toLong() + idx,
                title = title,
                artist = artist,
                album = album,
                albumId = 0L,
                durationMs = durationSec * 1000L,
                contentUri = null,
                artUri = coverUrl,
                ytVideoId = id,
                isLossless = false,
                codecLabel = "Deezer",
            )
        }
}
