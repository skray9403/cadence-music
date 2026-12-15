package com.cadence.music.catalog

import android.util.Base64
import android.util.Log
import com.enes.innertube.models.StreamInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

/**
 * Free, stateless JioSaavn 320 kbps AAC stream resolver.
 * No account, no online verification, and no session cache required:
 * queries JioSaavn's public HTTPS search endpoint, decrypts `encrypted_media_url`
 * locally via DES-ECB, and upgrades to 320 kbps only when `more_info.320kbps == "true"`.
 */
object JioSaavnResolver {

    private const val TAG = "JioSaavnResolver"
    private const val DES_KEY = "38346591"
    private const val MIN_USABLE_KBPS = 96
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Pixel 8a) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, StreamInfo>()

    private data class Candidate(
        val id: String,
        val title: String,
        val artists: String,
        val durationSec: Int?,
        val encryptedMediaUrl: String,
        val supports320: Boolean,
        val explicit: Boolean,
    )

    suspend fun resolve(
        cacheKey: String,
        title: String,
        artist: String,
        durationMs: Long,
    ): StreamInfo? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        cache[cacheKey]?.takeIf { it.expiresAtMs > now }?.let { return@withContext it }

        val cleanTitle = AppleMusicMatcher.cleanTitle(title).ifBlank { title }
        val primaryArtist = artist
            .split(",", "&", "feat.", "ft.", "x ", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty()
        val query = if (primaryArtist.isNotBlank() && !primaryArtist.equals("YouTube Music", ignoreCase = true)) {
            "$cleanTitle $primaryArtist"
        } else {
            cleanTitle
        }

        val candidates = search(query)
        if (candidates.isEmpty()) return@withContext null

        val targetDurSec = (durationMs / 1000L).toInt().takeIf { it > 0 }
        val best = pickBestMatch(candidates, cleanTitle, primaryArtist, targetDurSec) ?: return@withContext null
        val decrypted = decryptMediaUrl(best.encryptedMediaUrl) ?: return@withContext null
        val (streamUrl, kbps) = selectBestStream(decrypted, best.supports320) ?: return@withContext null

        // Never downgrade YouTube Music (~160 kbps Opus) to a 48/96 kbps rendition.
        if (kbps != null && kbps <= MIN_USABLE_KBPS) {
            Log.d(TAG, "Skipping JioSaavn ${kbps}kbps for '$title'")
            return@withContext null
        }

        val effectiveKbps = kbps ?: if (best.supports320) 320 else 160
        val secureUrl = streamUrl.replace(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
        val info = StreamInfo(
            url = secureUrl,
            mimeType = "audio/mp4",
            bitrate = effectiveKbps * 1000,
            userAgent = USER_AGENT,
            clientName = "JioSaavn ${effectiveKbps}k AAC",
            expiresAtMs = now + 2 * 60 * 60_000L,
        )
        cache[cacheKey] = info
        Log.i(TAG, "Matched JioSaavn ${effectiveKbps}kbps for '$title' -> '${best.title}' (${best.artists})")
        info
    }

    private fun search(query: String): List<Candidate> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val endpoint = "https://www.jiosaavn.com/api.php?__call=search.getResults&_format=json&_marker=0&api_version=4&cc=in&ctx=web6dot0&n=10&p=1&q=$encoded"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        val body = try {
            if (conn.responseCode !in 200..299) return emptyList()
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        val root = json.parseToJsonElement(body).jsonObject
        val results = root["results"] as? JsonArray ?: return emptyList()
        results.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val more = obj["more_info"] as? JsonObject
            val enc = (more?.get("encrypted_media_url") ?: obj["encrypted_media_url"])
                ?.jsonPrimitive?.contentOrNull.orEmpty()
            if (enc.isBlank()) return@mapNotNull null
            val rawTitle = (obj["title"] ?: obj["song"])?.jsonPrimitive?.contentOrNull.orEmpty()
            val title = decodeHtmlEntities(rawTitle)
            val artistMap = more?.get("artistMap") as? JsonObject
            val primaryArtists = (artistMap?.get("primary_artists") as? JsonArray)
                ?.mapNotNull { (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull }
                ?.joinToString(", ")
                .orEmpty()
                .ifBlank { obj["primary_artists"]?.jsonPrimitive?.contentOrNull.orEmpty() }
                .ifBlank { obj["subtitle"]?.jsonPrimitive?.contentOrNull.orEmpty() }
            val durationStr = (more?.get("duration") ?: obj["duration"])?.jsonPrimitive?.contentOrNull
            val supports320Str = (more?.get("320kbps") ?: obj["320kbps"])?.jsonPrimitive?.contentOrNull
            Candidate(
                id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                title = title,
                artists = decodeHtmlEntities(primaryArtists),
                durationSec = durationStr?.toIntOrNull(),
                encryptedMediaUrl = enc,
                supports320 = supports320Str.equals("true", ignoreCase = true),
                explicit = obj["explicit_content"]?.jsonPrimitive?.contentOrNull == "1",
            )
        }
    }.getOrDefault(emptyList())

    private fun pickBestMatch(
        candidates: List<Candidate>,
        cleanTitle: String,
        primaryArtist: String,
        targetDurSec: Int?,
    ): Candidate? {
        val normTitle = normalize(cleanTitle)
        val normArtist = normalize(primaryArtist)
        val targetVersionTokens = versionTokens(cleanTitle)

        var best: Candidate? = null
        var bestScore = Int.MIN_VALUE

        for (c in candidates) {
            val cClean = AppleMusicMatcher.cleanTitle(c.title).ifBlank { c.title }
            val cTitle = normalize(cClean)
            if (cTitle.isEmpty()) continue

            // Keep live/remix/acoustic/slowed editions strictly matched.
            if (versionTokens(c.title) != targetVersionTokens) continue

            val titleMatch = when {
                cTitle == normTitle -> 100
                cTitle.contains(normTitle) || normTitle.contains(cTitle) -> 70
                else -> tokenOverlapScore(normTitle, cTitle)
            }
            if (titleMatch < 55) continue

            val cArtist = normalize(c.artists)
            val artistScore = when {
                normArtist.isEmpty() -> 20
                cArtist.contains(normArtist) || normArtist.contains(cArtist) -> 40
                tokenOverlapScore(normArtist, cArtist) >= 50 -> 25
                else -> -45
            }

            val durScore = if (targetDurSec != null && c.durationSec != null) {
                val delta = abs(targetDurSec - c.durationSec)
                when {
                    delta <= 3 -> 30
                    delta <= 7 -> 15
                    delta <= 12 -> 0
                    else -> -80
                }
            } else {
                0
            }

            val qualityBonus = if (c.supports320) 15 else 0
            val explicitBonus = if (c.explicit) 4 else 0
            val score = titleMatch + artistScore + durScore + qualityBonus + explicitBonus

            if (score > bestScore && score >= 95) {
                bestScore = score
                best = c
            }
        }
        return best
    }

    private fun decryptMediaUrl(encryptedBase64: String): String? = runCatching {
        val encrypted = Base64.decode(encryptedBase64.trim(), Base64.DEFAULT)
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        val keySpec = SecretKeySpec(DES_KEY.toByteArray(Charsets.UTF_8), "DES")
        cipher.init(Cipher.DECRYPT_MODE, keySpec)
        String(cipher.doFinal(encrypted), Charsets.UTF_8).trim()
    }.getOrNull()

    private fun selectBestStream(decryptedUrl: String, supports320: Boolean): Pair<String, Int?>? {
        if (decryptedUrl.isBlank()) return null
        val match = Regex("""_(48|96|160|320)\.(mp4|aac|mp3)(?=[?#]|$)""", RegexOption.IGNORE_CASE)
            .find(decryptedUrl) ?: return decryptedUrl to null
        val offered = match.groupValues[1].toIntOrNull()
        if (!supports320) return decryptedUrl to offered
        val ext = match.groupValues[2]
        return decryptedUrl.replaceRange(match.range, "_320.$ext") to 320
    }

    private fun normalize(s: String): String =
        s.lowercase().replace(Regex("""[^a-z0-9\s]"""), " ").replace(Regex("""\s+"""), " ").trim()

    private fun versionTokens(s: String): Set<String> {
        val low = s.lowercase()
        val markers = listOf("remix", "live", "acoustic", "instrumental", "karaoke", "slowed", "reverb", "sped up", "lofi", "unplugged")
        return markers.filter { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(low) }.toSet()
    }

    private fun tokenOverlapScore(a: String, b: String): Int {
        val ta = a.split(" ").filter { it.length > 1 }.toSet()
        val tb = b.split(" ").filter { it.length > 1 }.toSet()
        if (ta.isEmpty() || tb.isEmpty()) return 0
        val overlap = ta.intersect(tb).size
        return (overlap * 100) / maxOf(ta.size, tb.size)
    }

    private fun decodeHtmlEntities(s: String): String = s
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
}
