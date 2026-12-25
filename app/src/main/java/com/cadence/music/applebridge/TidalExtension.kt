package com.cadence.music.applebridge

import com.cadence.music.lyrics.LyricsDocument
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
import java.util.Base64

/**
 * Pure-Kotlin Tidal extension supporting Bearer auth, /v1/search/tracks,
 * base64 BTS JSON manifest decoding for lossless/hi-res playback, radio, and lyrics.
 */
class TidalExtension(
    private val config: TidalConfig,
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
            ExtensionCapability.LYRICS,
        ),
        priority = priority,
        enabled = enabled,
        requiresAuth = true,
        homepageUrl = "https://tidal.com",
    )

    override suspend fun healthCheck(): ExtensionHealthState {
        if (config.accessToken.isBlank()) return ExtensionHealthState.AuthRequired
        val url = "${config.normalizedBaseUrl()}/v1/search/tracks?query=test&limit=1&countryCode=${config.countryCode}"
        val res = transport.get(url, bearerHeaders())
        if (res.isFailure) {
            val code = (res.exceptionOrNull() as? YouTubeHttpException)?.statusCode
            return if (code == 401 || code == 403) {
                ExtensionHealthState.AuthRequired
            } else {
                ExtensionHealthState.Error(res.exceptionOrNull()?.message ?: "Tidal health check failed")
            }
        }
        return ExtensionHealthState.Ready
    }

    override suspend fun search(
        query: String,
        category: YouTubeSearchCategory,
    ): List<Track> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "${config.normalizedBaseUrl()}/v1/search/tracks?query=$encoded&limit=20&countryCode=${config.countryCode}"
        val body = transport.get(url, bearerHeaders()).getOrThrow()
        val items = json.parseToJsonElement(body).jsonObject["items"]?.jsonArray ?: return emptyList()
        return parseTracks(items)
    }

    override suspend fun resolveStream(
        trackId: String,
        quality: AudioQualityTier,
    ): StreamResolutionOutcome {
        val audioQuality = StreamingProviderQuality.tidalAudioQualityParam(quality)
        val url = "${config.normalizedBaseUrl()}/v1/tracks/$trackId/playbackinfopostpaywall?audioquality=$audioQuality&playbackmode=STREAM&assetpresentation=FULL&countryCode=${config.countryCode}"
        val body = transport.get(url, bearerHeaders()).getOrElse { ex ->
            val code = (ex as? YouTubeHttpException)?.statusCode
            return if (code == 401 || code == 403) {
                StreamResolutionOutcome.Failure(YouTubeBackendError.LoginRequired(trackId, "Tidal unauthorized ($code)"), emptyList())
            } else {
                StreamResolutionOutcome.Failure(YouTubeBackendError.NetworkError(ex.message ?: "Tidal stream error", code), emptyList())
            }
        }

        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return StreamResolutionOutcome.Failure(YouTubeBackendError.NetworkError("Malformed Tidal playback JSON"), emptyList())

        val manifestMime = root["manifestMimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val manifestB64 = root["manifest"]?.jsonPrimitive?.contentOrNull
            ?: return StreamResolutionOutcome.Failure(YouTubeBackendError.Unplayable(trackId, "Missing Tidal manifest"), emptyList())

        if (!manifestMime.contains("vnd.tidal.bts", ignoreCase = true)) {
            return StreamResolutionOutcome.Failure(YouTubeBackendError.Unplayable(trackId, "Unsupported manifest type: $manifestMime"), emptyList())
        }

        val decoded = decodeBtsManifest(manifestB64, json)
            ?: return StreamResolutionOutcome.Failure(YouTubeBackendError.Unplayable(trackId, "Invalid base64 BTS manifest"), emptyList())

        return StreamResolutionOutcome.Success(
            StreamResult(
                url = decoded.url,
                mimeType = decoded.mimeType,
                bitrateKbps = StreamingProviderQuality.tidalBitrateKbps(quality),
                expiresAtEpochMs = System.currentTimeMillis() + 6L * 60L * 60L * 1000L,
                contentLength = 0L,
                clientUsed = YouTubeClientContext.ANDROID_VR,
            )
        )
    }

    override suspend fun getUpNext(trackId: String): List<Track> {
        val url = "${config.normalizedBaseUrl()}/v1/tracks/$trackId/radio?limit=20&countryCode=${config.countryCode}"
        val body = transport.get(url, bearerHeaders()).getOrNull() ?: return emptyList()
        val items = runCatching { json.parseToJsonElement(body).jsonObject["items"]?.jsonArray }.getOrNull()
            ?: return emptyList()
        return parseTracks(items)
    }

    override suspend fun getLyrics(track: Track): LyricsDocument? {
        val trackId = track.ytVideoId?.takeIf { it.isNotBlank() } ?: return null
        val url = "${config.normalizedBaseUrl()}/v1/tracks/$trackId/lyrics?countryCode=${config.countryCode}"
        val body = transport.get(url, bearerHeaders()).getOrNull() ?: return null
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val subtitles = obj["subtitles"]?.jsonPrimitive?.contentOrNull
        if (!subtitles.isNullOrBlank()) {
            return YouTubeInnerTubeClient.parseLrcSyncedLyrics(subtitles, source = "Tidal")
        }
        return null
    }

    private fun bearerHeaders(): Map<String, String> =
        mapOf("Authorization" to "Bearer ${config.accessToken.trim()}")

    private fun parseTracks(items: JsonArray): List<Track> =
        items.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull
                ?: obj["id"]?.jsonPrimitive?.longOrNull?.toString()
                ?: return@mapIndexedNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val artist = obj["artist"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull
                ?: obj["artists"]?.jsonArray?.firstOrNull()?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull
                ?: "Unknown Artist"
            val albumObj = obj["album"]?.jsonObject
            val album = albumObj?.get("title")?.jsonPrimitive?.contentOrNull.orEmpty()
            val coverUuid = albumObj?.get("cover")?.jsonPrimitive?.contentOrNull?.replace("-", "/")
            val artUrl = coverUuid?.let { "https://resources.tidal.com/images/$it/640x640.jpg" }
            val durationSec = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
            val audioQuality = obj["audioQuality"]?.jsonPrimitive?.contentOrNull.orEmpty().uppercase()
            val isLossless = audioQuality == "LOSSLESS" || audioQuality == "HI_RES_LOSSLESS" || audioQuality == "HI_RES"
            Track(
                id = id.hashCode().toLong() + idx,
                title = title,
                artist = artist,
                album = album,
                albumId = 0L,
                durationMs = durationSec * 1000L,
                contentUri = null,
                artUri = artUrl,
                ytVideoId = id,
                isLossless = isLossless,
                codecLabel = when (audioQuality) {
                    "HI_RES_LOSSLESS", "HI_RES" -> "Hi-Res FLAC"
                    "LOSSLESS" -> "FLAC"
                    else -> "Tidal AAC"
                },
            )
        }

    data class DecodedBtsManifest(val url: String, val mimeType: String, val codecs: String)

    companion object {
        fun decodeBtsManifest(base64Manifest: String, json: Json = Json { ignoreUnknownKeys = true }): DecodedBtsManifest? {
            val decodedBytes = runCatching { Base64.getDecoder().decode(base64Manifest.trim()) }.getOrNull()
                ?: return null
            val obj = runCatching { json.parseToJsonElement(String(decodedBytes, Charsets.UTF_8)).jsonObject }.getOrNull()
                ?: return null
            val url = obj["urls"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: return null
            val mimeType = obj["mimeType"]?.jsonPrimitive?.contentOrNull ?: "audio/flac"
            val codecs = obj["codecs"]?.jsonPrimitive?.contentOrNull.orEmpty()
            return DecodedBtsManifest(url = url, mimeType = mimeType, codecs = codecs)
        }
    }
}
