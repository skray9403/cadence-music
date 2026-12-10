package com.cadence.music.catalog

import android.util.LruCache
import com.cadence.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

data class AppleMusicMatch(
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String?,
    val durationMs: Long,
)

object AppleMusicMatcher {
    private val cache = LruCache<String, AppleMusicMatch>(256)
    private val noiseRegex = Regex(
        """(?i)\s*[\(\[](official\s*(music\s*)?video|official\s*audio|lyric\s*video|lyrics|audio|hd|4k|hq|visualizer|full\s*song|full\s*video|video\s*song|explicit|clean)[^\)\]]*[\)\]]""",
    )
    private val pipeTailRegex = Regex("""\s*\|.*$""")

    fun cleanTitle(raw: String): String = raw
        .replace(noiseRegex, "")
        .replace(pipeTailRegex, "")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .ifBlank { raw.trim() }

    suspend fun match(track: Track): AppleMusicMatch? = withContext(Dispatchers.IO) {
        val cleanedTitle = cleanTitle(track.title)
        val primaryArtist = track.artist.split(",", "&", "feat.", "ft.", "x", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty()
        val key = "${cleanedTitle.lowercase()}|${primaryArtist.lowercase()}"
        cache.get(key)?.let { return@withContext it }

        val query = "$cleanedTitle $primaryArtist".trim()
        if (query.isBlank()) return@withContext null

        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=6"

        val body = runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "CadenceMusic/1.0")
            }
            conn.inputStream.bufferedReader().use { it.readText() }.also { conn.disconnect() }
        }.getOrNull() ?: return@withContext null

        val results = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull()
            ?: return@withContext null

        var bestMatch: AppleMusicMatch? = null
        var bestScore = 0

        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val tName = item.optString("trackName").trim()
            val aName = item.optString("artistName").trim()
            val albName = item.optString("collectionName").trim()
            val durMs = item.optLong("trackTimeMillis", 0L)
            if (tName.isBlank() || aName.isBlank()) continue

            var score = 0
            val tl = tName.lowercase()
            val cl = cleanedTitle.lowercase()
            if (tl == cl) score += 60
            else if (tl.contains(cl) || cl.contains(tl)) score += 38

            val al = aName.lowercase()
            val pl = primaryArtist.lowercase()
            if (pl.isNotBlank()) {
                if (al == pl) score += 45
                else if (al.contains(pl) || pl.contains(al)) score += 28
            }

            if (track.durationMs > 0L && durMs > 0L) {
                val diffSec = abs(track.durationMs - durMs) / 1000L
                when {
                    diffSec <= 4 -> score += 20
                    diffSec <= 10 -> score += 10
                    diffSec > 35 -> score -= 25
                }
            }

            if (score > bestScore) {
                bestScore = score
                val rawArt = item.optString("artworkUrl100").takeIf { it.isNotBlank() }
                val hiResArt = rawArt?.replace("100x100bb", "1200x1200bb")
                    ?.replace("100x100", "1200x1200")
                bestMatch = AppleMusicMatch(
                    title = tName,
                    artist = aName,
                    album = albName.ifBlank { track.album },
                    artworkUrl = hiResArt,
                    durationMs = if (durMs > 0L) durMs else track.durationMs,
                )
            }
        }

        if (bestScore >= 55 && bestMatch != null) {
            cache.put(key, bestMatch)
            bestMatch
        } else {
            null
        }
    }
}
