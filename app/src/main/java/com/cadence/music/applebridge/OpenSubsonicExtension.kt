package com.cadence.music.applebridge

import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.lyrics.SyncedLyricLine
import com.cadence.music.model.Track
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder

/**
 * Pure-Kotlin OpenSubsonic / Navidrome extension plugged into R6's [CadenceExtensionEngine].
 */
class OpenSubsonicExtension(
    private val config: ExternalServerConfig,
    private val transport: YouTubeHttpTransport = DefaultYouTubeHttpTransport,
    private val saltProvider: () -> String = { "cadence_salt" },
    priority: Int = 120,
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
            ExtensionCapability.LYRICS,
        ),
        priority = priority,
        enabled = enabled,
        requiresAuth = true,
        homepageUrl = config.normalizedBaseUrl(),
    )

    override suspend fun healthCheck(): ExtensionHealthState {
        val url = buildEndpointUrl("/rest/ping.view")
        val body = transport.get(url).getOrElse { ex ->
            val code = (ex as? YouTubeHttpException)?.statusCode
            return if (code == 401 || code == 403) {
                ExtensionHealthState.AuthRequired
            } else {
                ExtensionHealthState.Error(ex.message ?: "Ping failed")
            }
        }
        val subsonic = parseSubsonicResponse(body)
            ?: return ExtensionHealthState.Error("Malformed Subsonic ping response")
        val status = subsonic["status"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (status.equals("ok", ignoreCase = true)) {
            return ExtensionHealthState.Ready
        }
        val errObj = subsonic["error"]?.jsonObject
        val code = errObj?.get("code")?.jsonPrimitive?.intOrNull
        val msg = errObj?.get("message")?.jsonPrimitive?.contentOrNull ?: "Subsonic error"
        return if (code == 40 || code == 41) {
            ExtensionHealthState.AuthRequired
        } else {
            ExtensionHealthState.Error(msg)
        }
    }

    override suspend fun search(
        query: String,
        category: YouTubeSearchCategory,
    ): List<Track> {
        val url = buildEndpointUrl(
            "/rest/search3.view",
            mapOf("query" to query, "songCount" to "25", "albumCount" to "0", "artistCount" to "0"),
        )
        val body = transport.get(url).getOrThrow()
        val subsonic = parseSubsonicResponse(body) ?: return emptyList()
        val songs = subsonic["searchResult3"]?.jsonObject?.get("song")?.jsonArray ?: return emptyList()
        return parseSongs(songs)
    }

    override suspend fun resolveStream(
        trackId: String,
        quality: AudioQualityTier,
    ): StreamResolutionOutcome {
        val extras = linkedMapOf("id" to trackId)
        val bitrateKbps = when {
            quality == AudioQualityTier.LOW && config.allowTranscoding -> {
                val cap = config.maxBitRateKbps ?: 96
                extras["maxBitRate"] = cap.toString()
                cap
            }
            quality == AudioQualityTier.MEDIUM && config.allowTranscoding -> {
                val cap = config.maxBitRateKbps ?: 192
                extras["maxBitRate"] = cap.toString()
                cap
            }
            else -> 1411 // Raw/original lossless stream
        }
        val mimeType = if (extras.containsKey("maxBitRate")) "audio/mpeg" else "audio/flac"
        val streamUrl = buildEndpointUrl("/rest/stream.view", extras)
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
        val url = buildEndpointUrl(
            "/rest/getSimilarSongs2.view",
            mapOf("id" to trackId, "count" to "20"),
        )
        val body = transport.get(url).getOrThrow()
        val subsonic = parseSubsonicResponse(body) ?: return emptyList()
        val songs = subsonic["similarSongs2"]?.jsonObject?.get("song")?.jsonArray ?: return emptyList()
        return parseSongs(songs)
    }

    override suspend fun getLyrics(track: Track): LyricsDocument? {
        val songId = track.ytVideoId?.takeIf { it.isNotBlank() } ?: track.id.toString()
        val url = buildEndpointUrl("/rest/getLyricsBySongId.view", mapOf("id" to songId))
        val body = transport.get(url).getOrNull() ?: return null
        val subsonic = parseSubsonicResponse(body) ?: return null
        val structured = subsonic["lyricsList"]?.jsonObject?.get("structuredLyrics")?.jsonArray
            ?: return null

        val chosen = structured.firstOrNull { elem ->
            elem.jsonObject["synced"]?.jsonPrimitive?.booleanOrNull == true
        }?.jsonObject ?: structured.firstOrNull()?.jsonObject ?: return null

        val isSynced = chosen["synced"]?.jsonPrimitive?.booleanOrNull == true
        val rawLines = chosen["line"]?.jsonArray ?: return null
        val entries = rawLines.mapNotNull { elem ->
            val obj = elem.jsonObject
            val text = obj["value"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (text.isEmpty()) return@mapNotNull null
            val startMs = obj["start"]?.jsonPrimitive?.longOrNull ?: 0L
            startMs to text
        }
        if (entries.isEmpty()) return null

        val sorted = if (isSynced) entries.sortedBy { it.first } else entries
        val syncedLines = sorted.mapIndexed { idx, (startMs, text) ->
            val nextStart = sorted.getOrNull(idx + 1)?.first ?: (startMs + 4500L)
            val endMs = if (isSynced) nextStart.coerceAtLeast(startMs + 400L) else (idx + 1) * 4500L
            SyncedLyricLine(
                startMs = if (isSynced) startMs else idx * 4500L,
                endMs = endMs,
                text = text,
            )
        }
        return LyricsDocument(
            lines = syncedLines,
            source = "OpenSubsonic",
            isWordSynced = false,
            isSynced = isSynced,
        )
    }

    private fun parseSongs(songs: JsonArray): List<Track> =
        songs.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: return@mapIndexedNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val artist = obj["artist"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val album = obj["album"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val durationSec = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
            val coverArtId = obj["coverArt"]?.jsonPrimitive?.contentOrNull ?: id
            val suffix = obj["suffix"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
            val isLossless = suffix in LOSSLESS_SUFFIXES
            val artUrl = buildEndpointUrl("/rest/getCoverArt.view", mapOf("id" to coverArtId, "size" to "600"))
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
                codecLabel = if (isLossless) suffix.uppercase() else suffix.uppercase().ifBlank { "Subsonic" },
            )
        }

    private fun parseSubsonicResponse(jsonBody: String): JsonObject? =
        runCatching {
            json.parseToJsonElement(jsonBody).jsonObject["subsonic-response"]?.jsonObject
        }.getOrNull()

    private fun buildEndpointUrl(path: String, extraParams: Map<String, String> = emptyMap()): String {
        val base = config.normalizedBaseUrl()
        val qs = ExternalServerAuth.buildOpenSubsonicQueryParams(config, saltProvider(), extraParams)
        return "$base$path?$qs"
    }

    companion object {
        private val LOSSLESS_SUFFIXES = setOf("flac", "alac", "wav", "aiff", "dsf", "dff", "ape", "wv")
    }
}
