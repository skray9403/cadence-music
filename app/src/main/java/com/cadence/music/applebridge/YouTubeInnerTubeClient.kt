package com.cadence.music.applebridge

import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.lyrics.SyncedLyricLine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.net.URLEncoder
import kotlin.math.abs

/**
 * 100% pure-Kotlin YouTube / InnerTube Music client & stream resolver:
 * - Search (songs, albums, artists, playlists) via WEB_REMIX
 * - Multi-client /player stream resolution (ANDROID_VR -> IOS -> TVHTML5_SIMPLY_EMBEDDED_PLAYER)
 * - /next Up Next radio queue parser
 * - LRCLIB synced lyrics bridge compatible with R2 continuous karaoke sweep
 */
class YouTubeInnerTubeClient(
    private val transport: YouTubeHttpTransport = DefaultYouTubeHttpTransport,
    private val clientOrder: List<YouTubeClientContext> = DEFAULT_CLIENT_ORDER,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun search(
        query: String,
        category: YouTubeSearchCategory = YouTubeSearchCategory.SONGS,
    ): Result<List<YouTubeSearchItem>> {
        val payload = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", "1.20241118.01.00")
                    put("hl", "en")
                    put("gl", "US")
                }
            }
            put("query", query)
            put("params", category.params)
        }.toString()

        val headers = mapOf(
            "User-Agent" to WEB_REMIX_USER_AGENT,
            "Origin" to "https://music.youtube.com",
            "Referer" to "https://music.youtube.com/",
        )
        return transport.postJson(SEARCH_ENDPOINT, headers, payload)
            .map { body -> parseSearchResponse(body, category) }
    }

    suspend fun resolveStream(
        videoId: String,
        qualityTier: AudioQualityTier = AudioQualityTier.HIGH,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): StreamResolutionOutcome {
        val attempted = mutableListOf<YouTubeClientContext>()
        var lastError: YouTubeBackendError = YouTubeBackendError.Unplayable(
            videoId = videoId,
            reason = "No InnerTube clients configured",
        )

        for (clientCtx in clientOrder) {
            attempted.add(clientCtx)
            val payload = buildPlayerPayload(videoId, clientCtx)
            val headers = mapOf("User-Agent" to clientCtx.userAgent)
            val response = transport.postJson(PLAYER_ENDPOINT, headers, payload)
            if (response.isFailure) {
                val ex = response.exceptionOrNull()
                val statusCode = (ex as? YouTubeHttpException)?.statusCode
                lastError = YouTubeBackendError.NetworkError(
                    message = ex?.message ?: "Network request failed",
                    statusCode = statusCode,
                )
                continue
            }

            when (val parsed = parsePlayerResponse(videoId, response.getOrThrow(), clientCtx, qualityTier, nowEpochMs)) {
                is StreamResolutionOutcome.Success -> return parsed
                is StreamResolutionOutcome.Failure -> lastError = parsed.error
            }
        }
        return StreamResolutionOutcome.Failure(error = lastError, attemptedClients = attempted)
    }

    suspend fun fetchUpNextQueue(videoId: String): Result<List<YouTubeQueueTrack>> {
        val payload = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", "1.20241118.01.00")
                    put("hl", "en")
                    put("gl", "US")
                }
            }
            put("videoId", videoId)
            put("enablePersistentPlaylistPanel", true)
            put("isAudioOnly", true)
        }.toString()

        val headers = mapOf(
            "User-Agent" to WEB_REMIX_USER_AGENT,
            "Origin" to "https://music.youtube.com",
            "Referer" to "https://music.youtube.com/",
        )
        return transport.postJson(NEXT_ENDPOINT, headers, payload)
            .map { body -> parseUpNextQueue(body) }
    }

    suspend fun fetchSyncedLyrics(
        title: String,
        artist: String,
        durationSec: Int? = null,
    ): LyricsDocument? {
        val encodedTrack = URLEncoder.encode(title, "UTF-8")
        val encodedArtist = URLEncoder.encode(artist, "UTF-8")
        val getUrl = buildString {
            append("https://lrclib.net/api/get?track_name=").append(encodedTrack)
            append("&artist_name=").append(encodedArtist)
            if (durationSec != null && durationSec > 0) append("&duration=").append(durationSec)
        }
        transport.get(getUrl).getOrNull()?.let { body ->
            parseLrcLibGetResponse(body)?.let { return it }
        }

        val searchUrl = "https://lrclib.net/api/search?track_name=$encodedTrack&artist_name=$encodedArtist"
        val searchBody = transport.get(searchUrl).getOrNull() ?: return null
        return parseLrcLibSearchResponse(searchBody)
    }

    fun parsePlayerResponse(
        videoId: String,
        jsonBody: String,
        clientUsed: YouTubeClientContext,
        qualityTier: AudioQualityTier = AudioQualityTier.HIGH,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): StreamResolutionOutcome {
        val root = runCatching { json.parseToJsonElement(jsonBody).jsonObject }.getOrNull()
            ?: return StreamResolutionOutcome.Failure(
                error = YouTubeBackendError.NetworkError("Malformed /player JSON response"),
                attemptedClients = listOf(clientUsed),
            )

        val playability = root["playabilityStatus"]?.jsonObject
        val status = playability?.get("status")?.jsonPrimitive?.contentOrNull.orEmpty().uppercase()
        val reason = playability?.get("reason")?.jsonPrimitive?.contentOrNull.orEmpty()

        if (status.isNotEmpty() && status != "OK") {
            return StreamResolutionOutcome.Failure(
                error = mapPlayabilityError(videoId, status, reason),
                attemptedClients = listOf(clientUsed),
            )
        }

        val adaptiveFormats = root["streamingData"]?.jsonObject
            ?.get("adaptiveFormats")?.jsonArray
            ?: return StreamResolutionOutcome.Failure(
                error = YouTubeBackendError.Unplayable(videoId, "Missing adaptiveFormats"),
                attemptedClients = listOf(clientUsed),
            )

        val selected = selectBestAudioFormat(
            adaptiveFormats = adaptiveFormats,
            qualityTier = qualityTier,
            clientUsed = clientUsed,
            nowEpochMs = nowEpochMs,
        ) ?: return StreamResolutionOutcome.Failure(
            error = YouTubeBackendError.Unplayable(videoId, "No playable audio-only format found"),
            attemptedClients = listOf(clientUsed),
        )

        return StreamResolutionOutcome.Success(selected)
    }

    fun parseSearchResponse(
        jsonBody: String,
        categoryHint: YouTubeSearchCategory = YouTubeSearchCategory.SONGS,
    ): List<YouTubeSearchItem> {
        val root = runCatching { json.parseToJsonElement(jsonBody).jsonObject }.getOrNull()
            ?: return emptyList()
        val items = mutableListOf<YouTubeSearchItem>()
        collectByKey(root, "musicResponsiveListItemRenderer") { elem ->
            val obj = elem as? JsonObject ?: return@collectByKey
            val parsed = parseResponsiveListItem(obj, categoryHint)
            if (parsed != null) items.add(parsed)
        }
        return items
    }

    fun parseUpNextQueue(jsonBody: String): List<YouTubeQueueTrack> {
        val root = runCatching { json.parseToJsonElement(jsonBody).jsonObject }.getOrNull()
            ?: return emptyList()
        val tracks = mutableListOf<YouTubeQueueTrack>()
        collectByKey(root, "playlistPanelVideoRenderer") { elem ->
            val obj = elem as? JsonObject ?: return@collectByKey
            val videoId = obj["videoId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: return@collectByKey
            val title = extractRunsText(obj["title"])
            val bylineRuns = extractRunsList(obj["shortBylineText"]).ifEmpty { extractRunsList(obj["longBylineText"]) }
            val parts = bylineRuns.filter { it.isNotBlank() && it != " • " && it != "•" }
            val artist = parts.getOrNull(0).orEmpty().ifBlank { "Unknown Artist" }
            val album = parts.getOrNull(1).orEmpty()
            val durationText = extractRunsText(obj["lengthText"])
            val thumbUrl = extractBestThumbnailUrl(obj["thumbnail"]?.jsonObject)
            val isExplicit = hasExplicitBadge(obj["badges"]?.jsonArray)
            tracks.add(
                YouTubeQueueTrack(
                    videoId = videoId,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = parseDurationMs(durationText),
                    artworkUrl = normalizeSquareArtworkUrl(thumbUrl),
                    isExplicit = isExplicit,
                )
            )
        }
        return tracks
    }

    fun parseLrcLibGetResponse(jsonBody: String): LyricsDocument? {
        val obj = runCatching { json.parseToJsonElement(jsonBody).jsonObject }.getOrNull() ?: return null
        val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull
        if (!synced.isNullOrBlank()) {
            return parseLrcSyncedLyrics(synced, source = "LRCLIB")
        }
        return null
    }

    fun parseLrcLibSearchResponse(jsonBody: String): LyricsDocument? {
        val arr = runCatching { json.parseToJsonElement(jsonBody).jsonArray }.getOrNull() ?: return null
        for (elem in arr) {
            val obj = elem as? JsonObject ?: continue
            val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull
            if (!synced.isNullOrBlank()) {
                return parseLrcSyncedLyrics(synced, source = "LRCLIB")
            }
        }
        return null
    }

    private fun parseResponsiveListItem(
        obj: JsonObject,
        categoryHint: YouTubeSearchCategory,
    ): YouTubeSearchItem? {
        val flexColumns = obj["flexColumns"]?.jsonArray ?: return null
        val firstColText = extractFlexColumnRuns(flexColumns.getOrNull(0))
        val title = firstColText.joinToString("").trim()
        if (title.isBlank()) return null

        val secondColRuns = extractFlexColumnRuns(flexColumns.getOrNull(1))
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "•" && it != "·" }

        val durationRaw = secondColRuns.lastOrNull { DURATION_REGEX.matches(it) }.orEmpty()
        val metaTokens = secondColRuns.filterNot { DURATION_REGEX.matches(it) || CATEGORY_LABELS.contains(it.lowercase()) }
        val artist = metaTokens.getOrNull(0).orEmpty().ifBlank { "Unknown Artist" }
        val album = metaTokens.getOrNull(1).orEmpty()

        val id = obj["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: obj["navigationEndpoint"]?.jsonObject?.get("watchEndpoint")?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: obj["navigationEndpoint"]?.jsonObject?.get("browseEndpoint")?.jsonObject?.get("browseId")?.jsonPrimitive?.contentOrNull
            ?: return null

        val thumbUrl = extractBestThumbnailUrl(
            obj["thumbnail"]?.jsonObject?.get("musicThumbnailRenderer")?.jsonObject?.get("thumbnail")?.jsonObject
        )
        val isExplicit = hasExplicitBadge(obj["badges"]?.jsonArray)

        return YouTubeSearchItem(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = parseDurationMs(durationRaw),
            artworkUrl = normalizeSquareArtworkUrl(thumbUrl),
            isExplicit = isExplicit,
            category = categoryHint,
        )
    }

    private fun buildPlayerPayload(videoId: String, clientCtx: YouTubeClientContext): String =
        buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", clientCtx.clientName)
                    put("clientVersion", clientCtx.clientVersion)
                    if (clientCtx.androidSdkVersion != null) {
                        put("androidSdkVersion", clientCtx.androidSdkVersion)
                    }
                    put("hl", "en")
                    put("gl", "US")
                }
            }
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }.toString()

    private fun collectByKey(element: JsonElement, targetKey: String, onFound: (JsonElement) -> Unit) {
        when (element) {
            is JsonObject -> {
                for ((k, v) in element) {
                    if (k == targetKey) {
                        onFound(v)
                    } else {
                        collectByKey(v, targetKey, onFound)
                    }
                }
            }
            is JsonArray -> {
                for (child in element) {
                    collectByKey(child, targetKey, onFound)
                }
            }
            else -> Unit
        }
    }

    private fun extractFlexColumnRuns(colElement: JsonElement?): List<String> {
        val runs = colElement?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject
            ?.get("runs")?.jsonArray
            ?: return emptyList()
        return runs.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
    }

    private fun extractRunsList(objElement: JsonElement?): List<String> {
        val runs = objElement?.jsonObject?.get("runs")?.jsonArray ?: return emptyList()
        return runs.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
    }

    private fun extractRunsText(objElement: JsonElement?): String {
        val simple = objElement?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
        if (!simple.isNullOrBlank()) return simple
        return extractRunsList(objElement).joinToString("").trim()
    }

    private fun extractBestThumbnailUrl(thumbnailObj: JsonObject?): String {
        val thumbs = thumbnailObj?.get("thumbnails")?.jsonArray ?: return ""
        return thumbs.maxByOrNull { elem ->
            val w = elem.jsonObject["width"]?.jsonPrimitive?.intOrNull ?: 0
            val h = elem.jsonObject["height"]?.jsonPrimitive?.intOrNull ?: 0
            w * h
        }?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull.orEmpty()
    }

    private fun hasExplicitBadge(badges: JsonArray?): Boolean {
        if (badges == null) return false
        return badges.any { elem ->
            val iconType = elem.jsonObject["musicInlineBadgeRenderer"]?.jsonObject
                ?.get("icon")?.jsonObject
                ?.get("iconType")?.jsonPrimitive?.contentOrNull
            iconType.equals("MUSIC_EXPLICIT_BADGE", ignoreCase = true)
        }
    }

    companion object {
        const val SEARCH_ENDPOINT = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false"
        const val PLAYER_ENDPOINT = "https://music.youtube.com/youtubei/v1/player?prettyPrint=false"
        const val NEXT_ENDPOINT = "https://music.youtube.com/youtubei/v1/next?prettyPrint=false"
        const val SQUARE_ART_SUFFIX = "=w544-h544-l90-rj"
        const val DEFAULT_STREAM_TTL_MS = 6L * 60L * 60L * 1000L

        private const val WEB_REMIX_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:132.0) Gecko/20100101 Firefox/132.0"

        val DEFAULT_CLIENT_ORDER: List<YouTubeClientContext> = listOf(
            YouTubeClientContext.ANDROID_VR,
            YouTubeClientContext.IOS,
            YouTubeClientContext.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
        )

        private val DURATION_REGEX = Regex("""^\d{1,2}(:\d{2}){1,2}$""")
        private val SIZE_SUFFIX_REGEX = Regex("""=(?:w\d+-h\d+[^/\s]*|s\d+[^/\s]*)$""")
        private val EXPIRE_PARAM_REGEX = Regex("""[?&]expire=(\d+)""")
        private val LRC_LINE_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?](.*)""")
        private val CATEGORY_LABELS = setOf("song", "video", "album", "artist", "playlist", "single", "ep")

        fun normalizeSquareArtworkUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return ""
            val isGoogleArt = trimmed.contains("googleusercontent.com") || trimmed.contains("ggpht.com")
            if (!isGoogleArt) return trimmed
            return if (SIZE_SUFFIX_REGEX.containsMatchIn(trimmed)) {
                trimmed.replace(SIZE_SUFFIX_REGEX, SQUARE_ART_SUFFIX)
            } else {
                "$trimmed$SQUARE_ART_SUFFIX"
            }
        }

        fun parseDurationMs(raw: String): Long {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return 0L
            val parts = trimmed.split(":")
            return when (parts.size) {
                1 -> (parts[0].toLongOrNull() ?: 0L) * 1000L
                2 -> {
                    val mins = parts[0].toLongOrNull() ?: return 0L
                    val secs = parts[1].toLongOrNull() ?: return 0L
                    (mins * 60L + secs) * 1000L
                }
                3 -> {
                    val hrs = parts[0].toLongOrNull() ?: return 0L
                    val mins = parts[1].toLongOrNull() ?: return 0L
                    val secs = parts[2].toLongOrNull() ?: return 0L
                    (hrs * 3600L + mins * 60L + secs) * 1000L
                }
                else -> 0L
            }
        }

        fun mapPlayabilityError(videoId: String, status: String, reason: String): YouTubeBackendError {
            val lower = reason.lowercase()
            return when {
                lower.contains("age") || lower.contains("confirm your age") ->
                    YouTubeBackendError.AgeRestricted(videoId, reason.ifBlank { status })
                lower.contains("country") || lower.contains("not available in your") || lower.contains("geo") ->
                    YouTubeBackendError.GeoBlocked(videoId, reason.ifBlank { status })
                status == "LOGIN_REQUIRED" || lower.contains("sign in") ->
                    YouTubeBackendError.LoginRequired(videoId, reason.ifBlank { status })
                else ->
                    YouTubeBackendError.Unplayable(videoId, reason.ifBlank { status })
            }
        }

        fun selectBestAudioFormat(
            adaptiveFormats: JsonArray,
            qualityTier: AudioQualityTier,
            clientUsed: YouTubeClientContext,
            nowEpochMs: Long = System.currentTimeMillis(),
        ): StreamResult? {
            data class Candidate(
                val url: String,
                val mimeType: String,
                val bitrateKbps: Int,
                val contentLength: Long,
                val codecRank: Int,
            )

            val candidates = adaptiveFormats.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val url = obj["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val mimeType = obj["mimeType"]?.jsonPrimitive?.contentOrNull?.takeIf {
                    it.startsWith("audio/", ignoreCase = true)
                } ?: return@mapNotNull null
                val bitrateBps = obj["bitrate"]?.jsonPrimitive?.longOrNull
                    ?: obj["averageBitrate"]?.jsonPrimitive?.longOrNull
                    ?: 0L
                val bitrateKbps = (bitrateBps / 1000L).toInt().coerceAtLeast(1)
                val contentLength = obj["contentLength"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    ?: obj["contentLength"]?.jsonPrimitive?.longOrNull
                    ?: 0L
                val codecRank = when {
                    mimeType.contains("opus", ignoreCase = true) -> 2
                    mimeType.contains("audio/mp4", ignoreCase = true) -> 2
                    mimeType.contains("audio/webm", ignoreCase = true) -> 1
                    else -> 0
                }
                Candidate(url, mimeType, bitrateKbps, contentLength, codecRank)
            }

            if (candidates.isEmpty()) return null

            val chosen = when (qualityTier) {
                AudioQualityTier.LOW -> candidates.minWithOrNull(
                    compareBy<Candidate> { abs(it.bitrateKbps - 64) }.thenByDescending { it.codecRank }
                )
                AudioQualityTier.MEDIUM -> candidates.minWithOrNull(
                    compareBy<Candidate> { abs(it.bitrateKbps - 128) }.thenByDescending { it.codecRank }
                )
                AudioQualityTier.HIGH -> candidates.maxWithOrNull(
                    compareBy<Candidate> { it.bitrateKbps }.thenBy { it.codecRank }
                )
            } ?: return null

            val expireEpochSec = EXPIRE_PARAM_REGEX.find(chosen.url)?.groupValues?.getOrNull(1)?.toLongOrNull()
            val expiresAtMs = if (expireEpochSec != null && expireEpochSec > 0L) {
                expireEpochSec * 1000L
            } else {
                nowEpochMs + DEFAULT_STREAM_TTL_MS
            }

            return StreamResult(
                url = chosen.url,
                mimeType = chosen.mimeType,
                bitrateKbps = chosen.bitrateKbps,
                expiresAtEpochMs = expiresAtMs,
                contentLength = chosen.contentLength,
                clientUsed = clientUsed,
            )
        }

        /**
         * Pure-Kotlin LRC timestamp parser returning a [LyricsDocument] compatible with
         * R2 continuous karaoke word-sweep playback.
         */
        fun parseLrcSyncedLyrics(
            lrcText: String,
            source: String = "LRCLIB",
        ): LyricsDocument {
            val rawEntries = mutableListOf<Pair<Long, String>>()
            for (line in lrcText.lineSequence()) {
                val match = LRC_LINE_REGEX.matchEntire(line.trim()) ?: continue
                val mins = match.groupValues[1].toLongOrNull() ?: continue
                val secs = match.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = match.groupValues[3]
                val fracMs = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> (fracRaw.take(3).toLongOrNull() ?: 0L)
                }
                val startMs = (mins * 60L + secs) * 1000L + fracMs
                val text = match.groupValues[4].trim()
                if (text.isNotEmpty()) {
                    rawEntries.add(startMs to text)
                }
            }
            rawEntries.sortBy { it.first }

            val lines = rawEntries.mapIndexed { idx, (startMs, text) ->
                val nextStart = rawEntries.getOrNull(idx + 1)?.first ?: (startMs + 4500L)
                val endMs = nextStart.coerceAtLeast(startMs + 400L)
                SyncedLyricLine(
                    startMs = startMs,
                    endMs = endMs,
                    text = text,
                )
            }

            return LyricsDocument(
                lines = lines,
                source = source,
                isWordSynced = false,
                isSynced = lines.isNotEmpty(),
            )
        }
    }
}
