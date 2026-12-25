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
 * Pure-Kotlin Jellyfin music extension plugged into R6's [CadenceExtensionEngine].
 */
class JellyfinMusicExtension(
    private val config: ExternalServerConfig,
    private val transport: YouTubeHttpTransport = DefaultYouTubeHttpTransport,
    priority: Int = 110,
    enabled: Boolean = true,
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
            ExtensionCapability.EXTERNAL_LIBRARY,
        ),
        priority = priority,
        enabled = enabled,
        requiresAuth = true,
        homepageUrl = config.normalizedBaseUrl(),
    )

    override suspend fun healthCheck(): ExtensionHealthState {
        val url = "${config.normalizedBaseUrl()}/System/Info/Public"
        val headers = ExternalServerAuth.buildJellyfinHeaders(config)
        val result = transport.get(url, headers)
        if (result.isFailure) {
            val ex = result.exceptionOrNull()
            val code = (ex as? YouTubeHttpException)?.statusCode
            return if (code == 401 || code == 403) {
                ExtensionHealthState.AuthRequired
            } else {
                ExtensionHealthState.Error(ex?.message ?: "Jellyfin health check failed")
            }
        }
        return ExtensionHealthState.Ready
    }

    override suspend fun search(
        query: String,
        category: YouTubeSearchCategory,
    ): List<Track> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "${config.normalizedBaseUrl()}/Items?IncludeItemTypes=Audio&Recursive=true&SearchTerm=$encoded"
        val body = transport.get(url, ExternalServerAuth.buildJellyfinHeaders(config)).getOrThrow()
        val items = parseItemsArray(body)
        return mapItemsToTracks(items)
    }

    override suspend fun resolveStream(
        trackId: String,
        quality: AudioQualityTier,
    ): StreamResolutionOutcome {
        val apiKey = URLEncoder.encode(config.passwordOrApiKey.trim(), "UTF-8")
        val base = config.normalizedBaseUrl()
        val (streamUrl, mimeType, bitrateKbps) = when {
            quality == AudioQualityTier.LOW && config.allowTranscoding -> {
                val cap = (config.maxBitRateKbps ?: 96) * 1000
                Triple("$base/Audio/$trackId/stream?audioBitRate=$cap&api_key=$apiKey", "audio/mpeg", cap / 1000)
            }
            quality == AudioQualityTier.MEDIUM && config.allowTranscoding -> {
                val cap = (config.maxBitRateKbps ?: 192) * 1000
                Triple("$base/Audio/$trackId/stream?audioBitRate=$cap&api_key=$apiKey", "audio/mpeg", cap / 1000)
            }
            else -> {
                Triple("$base/Audio/$trackId/stream?static=true&api_key=$apiKey", "audio/flac", 1411)
            }
        }
        return StreamResolutionOutcome.Success(
            StreamResult(
                url = streamUrl,
                mimeType = mimeType,
                bitrateKbps = bitrateKbps,
                expiresAtEpochMs = System.currentTimeMillis() + 24L * 60L * 60L * 1000L,
                contentLength = 0L,
                clientUsed = YouTubeClientContext.ANDROID_VR,
            )
        )
    }

    override suspend fun getUpNext(trackId: String): List<Track> {
        val url = "${config.normalizedBaseUrl()}/Items/$trackId/InstantMix?Limit=20"
        val body = transport.get(url, ExternalServerAuth.buildJellyfinHeaders(config)).getOrThrow()
        val items = parseItemsArray(body)
        return mapItemsToTracks(items)
    }

    private fun parseItemsArray(jsonBody: String): JsonArray =
        runCatching {
            json.parseToJsonElement(jsonBody).jsonObject["Items"]?.jsonArray
        }.getOrNull() ?: JsonArray(emptyList())

    private fun mapItemsToTracks(items: JsonArray): List<Track> {
        val base = config.normalizedBaseUrl()
        return items.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val id = obj["Id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: return@mapIndexedNotNull null
            val title = obj["Name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val artist = obj["Artists"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.contentOrNull
                ?: obj["AlbumArtist"]?.jsonPrimitive?.contentOrNull
                ?: "Unknown Artist"
            val album = obj["Album"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val runTimeTicks = obj["RunTimeTicks"]?.jsonPrimitive?.longOrNull ?: 0L
            val durationMs = runTimeTicks / 10_000L
            val artUrl = "$base/Items/$id/Images/Primary"
            Track(
                id = id.hashCode().toLong() + idx,
                title = title,
                artist = artist,
                album = album,
                albumId = 0L,
                durationMs = durationMs,
                contentUri = null,
                artUri = artUrl,
                ytVideoId = id,
                isLossless = false,
                codecLabel = "Jellyfin",
            )
        }
    }
}
