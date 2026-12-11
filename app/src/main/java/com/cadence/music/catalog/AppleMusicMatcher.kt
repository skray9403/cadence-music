package com.cadence.music.catalog

import android.content.Context
import android.util.LruCache
import com.cadence.music.model.Track
import java.io.File
import java.util.concurrent.ConcurrentHashMap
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
    val albumUrl: String? = null,
    val motionPosterUrl: String? = null,
)

data class AppleCollectionMatch(
    val artworkUrl: String?,
    val motionPosterUrl: String?,
    val genre: String? = null,
    val releaseYear: String? = null,
)

object AppleMusicMatcher {
    private val collectionCache = LruCache<String, AppleCollectionMatch>(128)
    private val cache = LruCache<String, AppleMusicMatch>(256)
    private val motionCache = LruCache<String, String>(128)
    private const val NO_MOTION = "__NONE__"
    private val diskArtCache = ConcurrentHashMap<String, String>()
    private val missedArtKeys = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var diskCacheFile: File? = null
    private val diskWriteLock = Any()

    fun init(context: Context) {
        val file = File(context.applicationContext.filesDir, "apple_art_cache.json")
        diskCacheFile = file
        if (!file.exists()) return
        runCatching {
            val obj = JSONObject(file.readText())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k)
                if (v.isNotBlank()) diskArtCache[k] = v
            }
        }
    }

    private fun cacheKey(title: String, artist: String): String {
        val cleanedTitle = cleanTitle(title)
        val primaryArtist = artist.split(",", "&", "feat.", "ft.", "x", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty()
        return "${cleanedTitle.lowercase()}|${primaryArtist.lowercase()}"
    }

    fun cachedArtworkUrl(title: String, artist: String, ytVideoId: String? = null): String? {
        if (!ytVideoId.isNullOrBlank()) {
            diskArtCache["yt:$ytVideoId"]?.let { return it }
        }
        val key = cacheKey(title, artist)
        cache.get(key)?.artworkUrl?.takeIf { it.isNotBlank() }?.let { return it }
        return diskArtCache[key]
    }

    private fun saveArtworkToDisk(key: String, ytVideoId: String?, artUrl: String?) {
        if (artUrl.isNullOrBlank()) return
        var changed = false
        if (diskArtCache.put(key, artUrl) != artUrl) changed = true
        if (!ytVideoId.isNullOrBlank() && diskArtCache.put("yt:$ytVideoId", artUrl) != artUrl) changed = true
        if (!changed) return
        val file = diskCacheFile ?: return
        synchronized(diskWriteLock) {
            runCatching {
                val obj = JSONObject()
                for ((k, v) in diskArtCache) {
                    obj.put(k, v)
                }
                val tmp = File(file.parentFile, "apple_art_cache.json.tmp")
                tmp.writeText(obj.toString())
                tmp.renameTo(file)
            }
        }
    }

    suspend fun resolveArtworkOnly(track: Track): String? = withContext(Dispatchers.IO) {
        cachedArtworkUrl(track.title, track.artist, track.ytVideoId)?.let { return@withContext it }
        val key = cacheKey(track.title, track.artist)
        if (key in missedArtKeys) return@withContext null

        val cleanedTitle = cleanTitle(track.title)
        val primaryArtist = track.artist.split(",", "&", "feat.", "ft.", "x", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty()
        val query = "$cleanedTitle $primaryArtist".trim()
        if (query.isBlank()) return@withContext null

        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=5"
        val body = httpGet(url) ?: return@withContext null
        val results = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull()
            ?: return@withContext null

        var bestArt: String? = null
        var bestScore = 0
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val tName = item.optString("trackName").trim()
            val aName = item.optString("artistName").trim()
            if (tName.isBlank() || aName.isBlank()) continue
            var score = 0
            val tl = tName.lowercase()
            val cl = cleanedTitle.lowercase()
            if (tl == cl) score += 60 else if (tl.contains(cl) || cl.contains(tl)) score += 38
            val al = aName.lowercase()
            val pl = primaryArtist.lowercase()
            if (pl.isNotBlank()) {
                if (al == pl) score += 45 else if (al.contains(pl) || pl.contains(al)) score += 28
            }
            if (score > bestScore) {
                bestScore = score
                bestArt = item.optString("artworkUrl100").takeIf { it.isNotBlank() }
                    ?.replace("100x100bb", "1200x1200bb")
                    ?.replace("100x100", "1200x1200")
            }
        }
        if (bestScore >= 55 && !bestArt.isNullOrBlank()) {
            saveArtworkToDisk(key, track.ytVideoId, bestArt)
            bestArt
        } else {
            missedArtKeys.add(key)
            null
        }
    }

    private val noiseRegex = Regex(
        """(?i)\s*[\(\[](official\s*(music\s*)?video|official\s*audio|lyric\s*video|lyrics|audio|hd|4k|hq|visualizer|full\s*song|full\s*video|video\s*song|explicit|clean)[^\)\]]*[\)\]]""",
    )
    private val pipeTailRegex = Regex("""\s*\|.*$""")
    private val dashTailRegex = Regex("""\s+-\s+(coke\s+studio|t-series|sony\s+music|zee\s+music|vevo|official).*$""", RegexOption.IGNORE_CASE)

    // Matches Apple Music HLS animated artwork URLs inside music.apple.com album pages
    private val tallM3u8Regex = Regex("""https://mvod\.itunes\.apple\.com/[^"'\s\\]+?\.m3u8""")
    private val editorialTallRegex = Regex(""""motionDetailTall"\s*:\s*\{[^}]*?"video"\s*:\s*"([^"]+\.m3u8)"""")
    private val ogImageRegex = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""")
    private val artistHeroImgRegex = Regex("""https://is\d-ssl\.mzstatic\.com/image/thumb/[^"'\s\\]+?(?:\.jpg|\.png|\.webp)""")
    private val editorialSquareRegex = Regex(""""motion(?:DetailSquare|SquareVideo1x1)"\s*:\s*\{[^}]*?"video"\s*:\s*"([^"]+\.m3u8)"""")

    fun cleanTitle(raw: String): String = raw
        .replace(noiseRegex, "")
        .replace(pipeTailRegex, "")
        .replace(dashTailRegex, "")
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

        val body = httpGet(url) ?: return@withContext null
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

            // Prefer standard studio album over Deluxe/Special/Expanded/Live/Remix editions unless queried
            val albLower = albName.lowercase()
            val rawLower = track.title.lowercase()
            val editionTags = listOf("deluxe", "expanded", "anniversary", "special edition", "super deluxe", "bonus", "tour edition", "live", "remix")
            for (tag in editionTags) {
                if ((albLower.contains(tag) || tl.contains(tag)) && !rawLower.contains(tag)) {
                    score -= 18
                    break
                }
            }

            if (score > bestScore) {
                bestScore = score
                val rawArt = item.optString("artworkUrl100").takeIf { it.isNotBlank() }
                val hiResArt = rawArt?.replace("100x100bb", "1200x1200bb")
                    ?.replace("100x100", "1200x1200")
                val albumUrl = item.optString("collectionViewUrl").takeIf { it.isNotBlank() }
                bestMatch = AppleMusicMatch(
                    title = tName,
                    artist = aName,
                    album = albName.ifBlank { track.album },
                    artworkUrl = hiResArt,
                    durationMs = if (durMs > 0L) durMs else track.durationMs,
                    albumUrl = albumUrl,
                )
            }
        }

        if (bestScore >= 55 && bestMatch != null) {
            val motionUrl = bestMatch.albumUrl?.let { fetchMotionPosterM3u8(it) }
            val enriched = bestMatch.copy(motionPosterUrl = motionUrl)
            cache.put(key, enriched)
            saveArtworkToDisk(key, track.ytVideoId, enriched.artworkUrl)
            enriched
        } else {
            null
        }
    }


    private fun collectionCacheKey(title: String, subtitle: String, isArtist: Boolean): String {
        val cleanName = cleanTitle(title)
        return "col|${if (isArtist) "artist" else "album"}|${cleanName.lowercase()}|${subtitle.lowercase()}"
    }

    fun cachedCollectionArtworkUrl(
        title: String,
        subtitle: String = "",
        isArtist: Boolean = false,
    ): String? {
        val cleanName = cleanTitle(title)
        if (cleanName.isBlank()) return null
        val cKey = collectionCacheKey(title, subtitle, isArtist)
        return diskArtCache[cKey]
    }

    suspend fun resolveCollectionArtworkOnly(
        title: String,
        subtitle: String = "",
        isArtist: Boolean = false,
    ): String? = withContext(Dispatchers.IO) {
        val cleanName = cleanTitle(title)
        if (cleanName.isBlank()) return@withContext null
        val lowerTitle = cleanName.lowercase()
        val lowerSub = subtitle.lowercase()
        if (lowerTitle == "liked music" || lowerSub.contains("auto playlist") || lowerSub.contains("youtube music")) {
            return@withContext null
        }
        val cKey = collectionCacheKey(title, subtitle, isArtist)
        diskArtCache[cKey]?.let { return@withContext it }
        if (cKey in missedArtKeys) return@withContext null

        val entity = if (isArtist) "musicArtist" else "album"
        val cleanSub = subtitle.substringBefore("·").substringBefore("•").trim()
        val query = if (isArtist) cleanName else "$cleanName $cleanSub".trim()
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=$entity&limit=5"
        val body = httpGet(url) ?: return@withContext null
        val results = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull()
            ?: return@withContext null
        if (results.length() == 0) {
            missedArtKeys.add(cKey)
            return@withContext null
        }

        var bestArt: String? = null
        var bestScore = 0
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val candidateName = (if (isArtist) item.optString("artistName") else item.optString("collectionName")).trim()
            if (candidateName.isBlank()) continue
            var score = 0
            val cl = candidateName.lowercase()
            if (cl == lowerTitle) score += 60 else if (cl.contains(lowerTitle) || lowerTitle.contains(cl)) score += 38
            if (!isArtist && cleanSub.isNotBlank()) {
                val aName = item.optString("artistName").lowercase()
                val sl = cleanSub.lowercase()
                if (aName == sl) score += 35 else if (aName.contains(sl) || sl.contains(aName)) score += 20
            }
            val rawArt = item.optString("artworkUrl100").takeIf { it.isNotBlank() }
                ?.replace("100x100bb", "1200x1200bb")
                ?.replace("100x100", "1200x1200")
            if (score > bestScore && !rawArt.isNullOrBlank()) {
                bestScore = score
                bestArt = rawArt
            }
        }
        if (bestScore >= 38 && !bestArt.isNullOrBlank()) {
            saveArtworkToDisk(cKey, null, bestArt)
            bestArt
        } else {
            missedArtKeys.add(cKey)
            null
        }
    }

    suspend fun matchCollection(
        title: String,
        subtitle: String = "",
        isArtist: Boolean = false,
    ): AppleCollectionMatch? = withContext(Dispatchers.IO) {
        val cleanName = cleanTitle(title)
        if (cleanName.isBlank()) return@withContext null
        val key = "${if (isArtist) "artist" else "album"}|${cleanName.lowercase()}|${subtitle.lowercase()}"
        collectionCache.get(key)?.let { return@withContext it }

        val entity = if (isArtist) "musicArtist" else "album"
        val cleanSub = subtitle.substringBefore("·").substringBefore("•").trim()
        val query = if (isArtist) cleanName else "$cleanName $cleanSub".trim()
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=$entity&limit=6"
        val body = httpGet(url) ?: return@withContext null
        val results = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull() ?: return@withContext null
        if (results.length() == 0) return@withContext null

        var bestItem: JSONObject? = null
        var bestScore = 0
        val targetLow = cleanName.lowercase()
        val subLow = cleanSub.lowercase()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val itemName = if (isArtist) item.optString("artistName") else item.optString("collectionName")
            val itemArtist = item.optString("artistName").lowercase()
            val low = itemName.lowercase()
            var score = when {
                low == targetLow -> 65
                low.startsWith(targetLow) || targetLow.startsWith(low) -> 45
                low.contains(targetLow) || targetLow.contains(low) -> 28
                else -> 0
            }
            if (!isArtist && subLow.isNotBlank() && !subLow.contains("album") && !subLow.contains("single") && !subLow.contains("ep")) {
                if (itemArtist == subLow) score += 35
                else if (itemArtist.contains(subLow) || subLow.contains(itemArtist)) score += 20
                else score -= 35
            }
            if (!isArtist && (low.contains("deluxe") || low.contains("expanded")) && !targetLow.contains("deluxe")) {
                score -= 10
            }
            if (score > bestScore) {
                bestScore = score
                bestItem = item
            }
        }
        // Require a strong confident match so unrelated albums never replace real covers!
        val minScore = if (isArtist) 55 else 60
        val item = bestItem?.takeIf { bestScore >= minScore } ?: return@withContext null
        val pageUrl = if (isArtist) {
            item.optString("artistLinkUrl").takeIf { it.isNotBlank() }
        } else {
            item.optString("collectionViewUrl").takeIf { it.isNotBlank() }
        }
        val rawArt = item.optString("artworkUrl100").takeIf { it.isNotBlank() }
        var hiResArt = rawArt?.replace("100x100bb", "1200x1200bb")?.replace("100x100", "1200x1200")
        val genre = item.optString("primaryGenreName").takeIf { it.isNotBlank() }
        val year = item.optString("releaseDate").take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }

        var motionUrl: String? = null
        if (!pageUrl.isNullOrBlank()) {
            val cleanPageUrl = pageUrl.substringBefore("?")
            val html = httpGet(cleanPageUrl, acceptHtml = true)
            if (html != null) {
                val foundMotion = editorialTallRegex.find(html)?.groupValues?.getOrNull(1)
                    ?: editorialSquareRegex.find(html)?.groupValues?.getOrNull(1)
                    ?: tallM3u8Regex.findAll(html).map { it.value }
                        .firstOrNull { it.contains("3x4", ignoreCase = true) || it.contains("tall", ignoreCase = true) }
                    ?: tallM3u8Regex.find(html)?.value
                motionUrl = foundMotion?.replace("\\/", "/")?.replace("\\u002F", "/")

                // For Artists, iTunes Search API omits artworkUrl100; scrape Apple Music's curated editorial portrait!
                if (isArtist && hiResArt.isNullOrBlank()) {
                    val ogImg = ogImageRegex.find(html)?.groupValues?.getOrNull(1)
                        ?.takeIf { it.contains("mzstatic.com") }
                        ?: artistHeroImgRegex.findAll(html).map { it.value }
                            .firstOrNull { it.contains("Features", ignoreCase = true) || it.contains("AMCArtist", ignoreCase = true) || it.contains("Music", ignoreCase = true) }
                    hiResArt = ogImg?.replace(Regex("""/\d+x\d+[a-z]*\.(jpg|png|webp)"""), "/1200x1200cc.$1")
                }
            }
        }

        val result = AppleCollectionMatch(
            artworkUrl = hiResArt,
            motionPosterUrl = motionUrl,
            genre = genre,
            releaseYear = year,
        )
        collectionCache.put(key, result)
        result
    }

    private fun fetchMotionPosterM3u8(albumUrl: String): String? {
        motionCache.get(albumUrl)?.let { cached ->
            return if (cached == NO_MOTION) null else cached
        }
        val cleanUrl = albumUrl.substringBefore("?")
        val html = httpGet(cleanUrl, acceptHtml = true) ?: return null

        val found = editorialTallRegex.find(html)?.groupValues?.getOrNull(1)
            ?: editorialSquareRegex.find(html)?.groupValues?.getOrNull(1)
            ?: tallM3u8Regex.findAll(html)
                .map { it.value }
                .firstOrNull { it.contains("3x4", ignoreCase = true) || it.contains("tall", ignoreCase = true) }
            ?: tallM3u8Regex.find(html)?.value

        val unescaped = found?.replace("\\/", "/")?.replace("\\u002F", "/")
        motionCache.put(albumUrl, unescaped ?: NO_MOTION)
        return unescaped
    }

    private fun httpGet(url: String, acceptHtml: Boolean = false): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty(
                "User-Agent",
                if (acceptHtml) {
                    "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Safari/605.1.15"
                } else {
                    "CadenceMusic/1.0"
                },
            )
            if (acceptHtml) {
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }
        }
        conn.inputStream.bufferedReader().use { it.readText() }.also { conn.disconnect() }
    }.getOrNull()
}
