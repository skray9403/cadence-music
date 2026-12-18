package com.cadence.music.playback

import android.util.Log
import com.enes.innertube.models.StreamInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Per-stream request headers for providers whose CDN requires an authorization header.
 * Keys remain in memory only. The resolver persists provider credentials through LosslessStore.
 */
object ExternalStreamHeaders {
    private data class Entry(val headers: Map<String, String>, val expiresAtMs: Long)
    private val entries = ConcurrentHashMap<String, Entry>()

    fun remember(url: String, headers: Map<String, String>, expiresAtMs: Long) {
        if (headers.isEmpty()) entries.remove(url)
        else entries[url] = Entry(headers.toMap(), expiresAtMs)
    }

    fun forUrl(url: String): Map<String, String> {
        val entry = entries[url] ?: return emptyMap()
        if (entry.expiresAtMs <= System.currentTimeMillis()) {
            entries.remove(url, entry)
            return emptyMap()
        }
        return entry.headers
    }
}

/** Reads FLAC STREAMINFO instead of trusting a provider's quality label. */
object FlacStreamInfo {
    data class Details(val sampleRateHz: Int, val bitDepth: Int)

    fun parse(header: ByteArray): Details? {
        if (header.size < 26) return null
        if (header[0] != 'f'.code.toByte() ||
            header[1] != 'L'.code.toByte() ||
            header[2] != 'a'.code.toByte() ||
            header[3] != 'C'.code.toByte()
        ) return null

        val blockType = header[4].toInt() and 0x7F
        val blockLength = ((header[5].toInt() and 0xFF) shl 16) or
            ((header[6].toInt() and 0xFF) shl 8) or
            (header[7].toInt() and 0xFF)
        if (blockType != 0 || blockLength < 34) return null

        var packed = 0L
        for (index in 18..25) {
            packed = (packed shl 8) or (header[index].toLong() and 0xFFL)
        }

        val sampleRate = ((packed ushr 44) and 0xFFFFF).toInt()
        val bitDepth = (((packed ushr 36) and 0x1F) + 1L).toInt()
        if (sampleRate !in 1_000..768_000 || bitDepth !in 4..32) return null
        return Details(sampleRate, bitDepth)
    }

    fun probe(
        url: String,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = "Cadence/1.0",
    ): Details? {
        val connection = runCatching { URL(url).openConnection() as? HttpURLConnection }.getOrNull() ?: return null
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 4_500
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Range", "bytes=0-63")
            connection.setRequestProperty("Accept", "audio/flac, application/octet-stream;q=0.9")
            connection.setRequestProperty("User-Agent", userAgent)
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }

            val status = connection.responseCode
            if (status !in 200..206) return null
            val bytes = connection.inputStream.use { input ->
                val buffer = ByteArray(64)
                var count = 0
                while (count < buffer.size) {
                    val read = input.read(buffer, count, buffer.size - count)
                    if (read <= 0) break
                    count += read
                }
                buffer.copyOf(count)
            }
            parse(bytes)
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }
}

/**
 * Native Muzo Data resolver. It consumes the YouTube video ID already attached to a Cadence
 * track, avoiding a second catalogue search or fuzzy-match step.
 */
object MuzoDataSourceResolver : AudioSourceResolver {
    private const val TAG = "MuzoDataResolver"
    private const val API_BASE = "https://data.kouzu.in/api/v1"
    private const val STREAM_TTL_MS = 2 * 60 * 60 * 1_000L

    override val id: String = "muzo-data"
    override val displayName: String = "Muzo Data"
    override val priority: Int = 98
    override val isLosslessCapable: Boolean = true

    override fun isEnabled(): Boolean = AudioSourceModulePrefs.muzoApiKey.isNotBlank()

    override suspend fun resolve(request: AudioSourceRequest): ResolvedAudioSource? =
        withContext(Dispatchers.IO) {
            if (!isEnabled()) return@withContext null
            val videoId = request.cacheKey.substringAfterLast(':').trim()
            if (!videoIdPattern.matches(videoId)) return@withContext null

            val apiKey = AudioSourceModulePrefs.muzoApiKey.trim()
            val response = requestJson(
                url = "$API_BASE/stream/lossless?id=${encode(videoId)}",
                headers = mapOf("X-API-Key" to apiKey),
            ) ?: return@withContext null

            val (status, body) = response
            if (status !in 200..299 || !body.optString("format").equals("flac", ignoreCase = true)) {
                if (status != 404) Log.w(TAG, "Muzo stream lookup returned HTTP $status")
                return@withContext null
            }

            val urls = buildList {
                body.optString("url").takeIf(String::isNotBlank)?.let(::add)
                body.optJSONArray("urls")?.let { array ->
                    for (index in 0 until array.length()) {
                        array.optString(index).takeIf(String::isNotBlank)?.let(::add)
                    }
                }
            }.distinct()

            val authRequired = body.optBoolean("authRequired", false)
            val authHeader = buildMuzoStreamHeaders(body, apiKey, authRequired)
            val now = System.currentTimeMillis()

            for (streamUrl in urls) {
                val parsedUrl = runCatching { URL(streamUrl) }.getOrNull() ?: continue
                if (parsedUrl.protocol != "https" || parsedUrl.host.isBlank()) continue
                // Never send the account key to an arbitrary third-party host.
                val trustedMuzoHost = parsedUrl.host.equals("data.kouzu.in", ignoreCase = true) ||
                    parsedUrl.host.endsWith(".kouzu.in", ignoreCase = true)
                val streamHeaders = if (authRequired && trustedMuzoHost) authHeader else emptyMap()
                val authenticatedDetails = FlacStreamInfo.probe(streamUrl, streamHeaders, "CadenceMuzo/1.0")
                val (details, resolvedHeaders) = if (authenticatedDetails != null) {
                    authenticatedDetails to streamHeaders
                } else if (authRequired && streamHeaders.isNotEmpty()) {
                    // The API guide also documents unauthenticated CDN URLs. Try that mode once
                    // when a response advertises an obsolete auth requirement.
                    val publicDetails = FlacStreamInfo.probe(streamUrl, emptyMap(), "CadenceMuzo/1.0")
                    publicDetails to emptyMap()
                } else {
                    null to emptyMap()
                }
                if (details == null) continue

                val ttl = STREAM_TTL_MS
                ExternalStreamHeaders.remember(streamUrl, resolvedHeaders, now + ttl)
                val bitrate = details.sampleRateHz.toLong() * details.bitDepth * 2
                val rateLabel = "${details.sampleRateHz / 1_000}kHz"
                val stream = StreamInfo(
                    url = streamUrl,
                    mimeType = "audio/flac",
                    bitrate = bitrate.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    userAgent = "CadenceMuzo/1.0",
                    clientName = "Muzo Data ${details.bitDepth}-bit/$rateLabel FLAC",
                    expiresAtMs = now + ttl,
                )
                return@withContext ResolvedAudioSource(
                    providerId = id,
                    stream = stream,
                    bitDepth = details.bitDepth,
                    sampleRateHz = details.sampleRateHz,
                )
            }
            null
        }

    private fun buildMuzoStreamHeaders(
        body: JSONObject,
        apiKey: String,
        authRequired: Boolean,
    ): Map<String, String> {
        if (!authRequired) return emptyMap()
        val advertised = body.optString("authHeader").trim()
        if (advertised.contains(':')) {
            val name = advertised.substringBefore(':').trim()
            val value = advertised.substringAfter(':').trim()
                .replace("<YOUR_API_KEY>", apiKey)
                .replace("<API_KEY>", apiKey)
            if (name.isNotBlank() && value.isNotBlank() && !value.contains('<')) {
                return mapOf(name to value)
            }
        }
        return mapOf("Authorization" to "Bearer $apiKey")
    }

    private val videoIdPattern = Regex("[A-Za-z0-9_-]{11}")
}

/**
 * Configurable adapter for unprotected BitChord-compatible addon endpoints.
 * Addons declaring bitchordAuth=true are skipped because their hardware-backed proof is
 * specific to the official BitChord app.
 */
object ConfiguredBitChordAddonResolver : AudioSourceResolver {
    private const val TAG = "BitChordAddonResolver"
    private const val USER_AGENT = "CadenceBitChordAddon/1.0"

    override val id: String = "bitchord-addon"
    override val displayName: String = "BitChord-compatible FLAC add-ons"
    override val priority: Int = 95
    override val isLosslessCapable: Boolean = true

    override fun isEnabled(): Boolean = AudioSourceModulePrefs.bitChordAddonUrls.isNotBlank()

    override suspend fun resolve(request: AudioSourceRequest): ResolvedAudioSource? =
        withContext(Dispatchers.IO) {
            if (!isEnabled()) return@withContext null
            val query = listOf(request.title, request.artist)
                .filter(String::isNotBlank)
                .joinToString(" ")
            if (query.isBlank()) return@withContext null

            val endpoints = AudioSourceModulePrefs.bitChordAddonUrls
                .lineSequence()
                .map(String::trim)
                .filter(String::isNotBlank)
                .distinct()
                .take(8)

            for (configuredUrl in endpoints) {
                val root = normalizeRoot(configuredUrl) ?: continue
                val manifestResponse = requestJson("$root/manifest.json") ?: continue
                val (manifestStatus, manifest) = manifestResponse
                if (manifestStatus !in 200..299) continue
                if (manifest.optBoolean("bitchordAuth", false)) {
                    Log.i(TAG, "Skipping protected addon manifest at $root")
                    continue
                }

                val resources = manifest.optJSONArray("resources")
                if (resources != null &&
                    (!resources.hasString("search") || !resources.hasString("stream"))
                ) continue

                val searchUrl = "$root/search?q=${encode(query)}&quality=lossless"
                val searchResponse = requestJson(searchUrl) ?: continue
                val (searchStatus, searchBody) = searchResponse
                if (searchStatus !in 200..299) continue

                val tracks = searchBody.optJSONArray("tracks") ?: continue
                for (index in 0 until tracks.length()) {
                    val candidate = tracks.optJSONObject(index) ?: continue
                    val candidateTitle = candidate.optString("title")
                    val candidateArtist = candidate.optString("artist")
                    val durationMs = (candidate.optDouble("duration", 0.0) * 1_000.0).toLong()

                    if (!AudioSourceMatcher.isConfidentMatch(
                            queryTitle = request.title,
                            queryArtist = request.artist,
                            queryDurationMs = request.durationMs,
                            candidateTitle = candidateTitle,
                            candidateArtist = candidateArtist,
                            candidateDurationMs = durationMs,
                        )
                    ) continue

                    val trackId = candidate.optString("id")
                    if (trackId.isBlank()) continue

                    val streamResponse = requestJson(
                        "$root/stream/${encodePath(trackId)}?quality=lossless",
                    )
                    val streamBody = streamResponse
                        ?.takeIf { it.first in 200..299 }
                        ?.second

                    val streamUrl = streamBody?.optString("url")?.takeIf(String::isNotBlank)
                        ?: candidate.optString("streamURL").takeIf(String::isNotBlank)
                        ?: candidate.optString("url").takeIf(String::isNotBlank)
                        ?: continue

                    if (streamBody?.optBoolean("encrypted", false) == true) continue

                    val codecHint = listOf(
                        streamBody?.optString("codec").orEmpty(),
                        streamBody?.optString("format").orEmpty(),
                        streamBody?.optString("container").orEmpty(),
                        candidate.optString("format"),
                    ).joinToString(" ").lowercase()
                    if (codecHint.isNotBlank() &&
                        listOf("flac", "wav", "alac").none(codecHint::contains)
                    ) continue

                    // A declared FLAC result is not enough. Verify the returned media bytes.
                    val details = FlacStreamInfo.probe(streamUrl, userAgent = USER_AGENT) ?: continue
                    val expiresAt = System.currentTimeMillis() + ADDON_STREAM_TTL_MS
                    val rateLabel = "${details.sampleRateHz / 1_000}kHz"
                    val bitrate = details.sampleRateHz.toLong() * details.bitDepth * 2
                    val stream = StreamInfo(
                        url = streamUrl,
                        mimeType = "audio/flac",
                        bitrate = bitrate.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        userAgent = USER_AGENT,
                        clientName = "BitChord Add-on ${details.bitDepth}-bit/$rateLabel FLAC",
                        expiresAtMs = expiresAt,
                    )
                    return@withContext ResolvedAudioSource(
                        providerId = id,
                        stream = stream,
                        bitDepth = details.bitDepth,
                        sampleRateHz = details.sampleRateHz,
                    )
                }
            }
            null
        }

    private fun normalizeRoot(raw: String): String? {
        val input = raw.trim().trimEnd('/')
        if (input.isBlank()) return null
        val normalized = if (input.endsWith("/manifest.json", ignoreCase = true)) {
            input.dropLast("/manifest.json".length)
        } else input
        val parsed = runCatching { URL(normalized) }.getOrNull() ?: return null
        val localHttp = parsed.protocol == "http" &&
            parsed.host.lowercase() in setOf("localhost", "127.0.0.1")
        if ((parsed.protocol != "https" && !localHttp) || parsed.host.isBlank()) return null
        return normalized
    }

    private fun JSONArray.hasString(value: String): Boolean =
        (0 until length()).any { optString(it).equals(value, ignoreCase = true) }

    private fun encodePath(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private const val ADDON_STREAM_TTL_MS = 30 * 60 * 1_000L
}

private fun encode(value: String): String =
    URLEncoder.encode(value, Charsets.UTF_8.name())

private fun requestJson(
    url: String,
    headers: Map<String, String> = emptyMap(),
): Pair<Int, JSONObject>? {
    val connection = (URL(url).openConnection() as? HttpURLConnection) ?: return null
    return try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 3_500
        connection.readTimeout = 4_500
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "Cadence/1.0")
        headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }

        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        status to runCatching { JSONObject(text) }.getOrElse { JSONObject() }
    } catch (error: Exception) {
        Log.w("ExternalLosslessSources", "Request failed for ${URL(url).host}: ${error.message}")
        null
    } finally {
        connection.disconnect()
    }
}
