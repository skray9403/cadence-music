package com.cadence.music.catalog

import android.content.Context
import android.util.LruCache
import com.cadence.music.model.Track
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.cadence.music.model.YtCollection
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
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
    private const val SQUARE_MOTION_SUFFIX = "#cadence_square"
    private val diskArtCache = ConcurrentHashMap<String, String>()

    fun stripMotionTag(url: String): String = url.substringBefore(SQUARE_MOTION_SUFFIX)

    fun isTallMotionPoster(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (url.endsWith(SQUARE_MOTION_SUFFIX)) return false
        val lower = url.lowercase()
        if (lower.contains("1x1") || lower.contains("square")) return false
        return true
    }
    private val missedArtKeys = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var diskCacheFile: File? = null
    private val diskWriteLock = Any()

    fun init(context: Context) {
        val file = File(context.applicationContext.filesDir, "apple_art_cache_v2.json")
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

    fun cachedMotionPosterUrl(title: String, artist: String, ytVideoId: String? = null): String? {
        if (!ytVideoId.isNullOrBlank()) {
            diskArtCache["motion:yt:$ytVideoId"]?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val key = cacheKey(title, artist)
        cache.get(key)?.motionPosterUrl?.takeIf { it.isNotBlank() }?.let { return it }
        return diskArtCache["motion:$key"]?.takeIf { it.isNotBlank() }
    }

    private fun saveArtworkToDisk(
        key: String,
        ytVideoId: String?,
        artUrl: String?,
        motionUrl: String? = null,
    ) {
        var changed = false
        if (!artUrl.isNullOrBlank()) {
            if (diskArtCache.put(key, artUrl) != artUrl) changed = true
            if (!ytVideoId.isNullOrBlank() && diskArtCache.put("yt:$ytVideoId", artUrl) != artUrl) changed = true
        }
        if (!motionUrl.isNullOrBlank()) {
            if (diskArtCache.put("motion:$key", motionUrl) != motionUrl) changed = true
            if (!ytVideoId.isNullOrBlank() && diskArtCache.put("motion:yt:$ytVideoId", motionUrl) != motionUrl) changed = true
        }
        if (!changed) return
        val file = diskCacheFile ?: return
        synchronized(diskWriteLock) {
            runCatching {
                val obj = JSONObject()
                for ((k, v) in diskArtCache) {
                    obj.put(k, v)
                }
                val tmp = File(file.parentFile, "apple_art_cache_v2.json.tmp")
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
        val canonTitle = canonicalTitle(track.title)
        val primaryArtist = track.artist.split(",", "&", "feat.", "ft.", "x", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty()
        val primaryQuery = "$canonTitle $primaryArtist".trim()
        if (primaryQuery.isBlank()) return@withContext null

        val items = mutableListOf<JSONObject>()
        val seenIds = HashSet<Long>()
        fun collectResults(q: String, limit: Int) {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=$limit"
            val body = httpGet(url) ?: return
            val arr = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull() ?: return
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tid = obj.optLong("trackId", i.toLong())
                if (seenIds.add(tid)) items.add(obj)
            }
        }
        collectResults(primaryQuery, 6)
        if (items.isEmpty() && cleanedTitle != canonTitle) {
            collectResults("$cleanedTitle $primaryArtist".trim(), 5)
        }
        if (items.isEmpty()) {
            missedArtKeys.add(key)
            return@withContext null
        }

        var bestArt: String? = null
        var bestScore = 0
        val cl = canonTitle.lowercase()
        val pl = primaryArtist.lowercase()
        val editionPenalties = listOf(
            "super deluxe", "deluxe", "expanded", "anniversary", "special edition",
            "bonus", "tour edition", "2019 mix", "2018 mix", "2020 mix", "2021 mix",
            "2022 mix", "2023 mix", "remix", "live", "karaoke", "tribute", "instrumental",
        )
        for (item in items) {
            val tName = item.optString("trackName").trim()
            val aName = item.optString("artistName").trim()
            val albName = item.optString("collectionName").trim()
            if (tName.isBlank() || aName.isBlank()) continue
            var score = 0
            val tl = tName.lowercase()
            val tCanon = canonicalTitle(tName).lowercase()
            if (tl == cl || tCanon == cl) score += 62
            else if (tl.contains(cl) || cl.contains(tl)) score += 40
            val al = aName.lowercase()
            if (pl.isNotBlank()) {
                if (al == pl) score += 45 else if (al.contains(pl) || pl.contains(al)) score += 28
            }
            val albLower = albName.lowercase()
            for (tag in editionPenalties) {
                if (albLower.contains(tag) || tl.contains(tag)) {
                    score -= 16
                    break
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestArt = item.optString("artworkUrl100").takeIf { it.isNotBlank() }
                    ?.replace("100x100bb", "1200x1200bb")
                    ?.replace("100x100", "1200x1200")
            }
        }
        if (bestScore >= 50 && !bestArt.isNullOrBlank()) {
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
    private val editionSuffixRegex = Regex(
        """(?i)\s*(?:[\(\[]\s*(?:\d{4}\s+)?(?:re)?mix(?:ed)?(?:\s*&\s*remaster(?:ed)?)?|[\(\[]\s*(?:\d{4}\s+)?remaster(?:ed)?(?:\s+\d{4})?|[\(\[]\s*(?:super\s+)?deluxe(?:\s+edition)?|[\(\[]\s*expanded(?:\s+edition)?|[\(\[]\s*anniversary(?:\s+edition)?|[\(\[]\s*from\s+"[^"]+")[^\)\]]*[\)\]]""",
    )
    private val dashEditionRegex = Regex(
        """(?i)\s+-\s+(?:\d{4}\s+)?(?:remaster(?:ed)?|mix|deluxe|anniversary|mono|stereo).*$""",
    )
    private val pipeTailRegex = Regex("""\s*\|.*$""")
    private val dashTailRegex = Regex("""\s+-\s+(coke\s+studio|t-series|sony\s+music|zee\s+music|vevo|official).*$""", RegexOption.IGNORE_CASE)

    // Matches Apple Music HLS animated artwork URLs inside music.apple.com album pages (crosses nested previewFrame braces!)
    private val tallM3u8Regex = Regex("""https://mvod\.itunes\.apple\.com/[^"'\s\\]+?\.m3u8""")
    private val editorialTallRegex = Regex(""""motionDetailTall"\s*:\s*\{[\s\S]{0,1400}?"video"\s*:\s*"([^"]+\.m3u8)"""")
    private val ogImageRegex = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""")
    private val artistHeroImgRegex = Regex("""https://is\d-ssl\.mzstatic\.com/image/thumb/[^"'\s\\]+?(?:\.jpg|\.png|\.webp)""")
    private val editorialSquareRegex = Regex(""""motion(?:DetailSquare|SquareVideo1x1)"\s*:\s*\{[\s\S]{0,1400}?"video"\s*:\s*"([^"]+\.m3u8)"""")

    fun cleanTitle(raw: String): String = raw
        .replace(noiseRegex, "")
        .replace(pipeTailRegex, "")
        .replace(dashTailRegex, "")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .ifBlank { raw.trim() }

    fun canonicalTitle(raw: String): String = cleanTitle(raw)
        .replace(editionSuffixRegex, "")
        .replace(dashEditionRegex, "")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .ifBlank { cleanTitle(raw) }

    private data class ScoredCandidate(
        val score: Int,
        val match: AppleMusicMatch,
        val isCanonicalStudio: Boolean,
    )

    suspend fun match(track: Track): AppleMusicMatch? = withContext(Dispatchers.IO) {
        val cleanedTitle = cleanTitle(track.title)
        val canonTitle = canonicalTitle(track.title)
        val primaryArtist = track.artist.split(",", "&", "feat.", "ft.", "x", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty()
        val key = "${cleanedTitle.lowercase()}|${primaryArtist.lowercase()}"
        cache.get(key)?.let { return@withContext it }

        val query = "$cleanedTitle $primaryArtist".trim()
        if (query.isBlank()) return@withContext null

        val rawItems = mutableListOf<JSONObject>()
        val seenTrackIds = HashSet<Long>()
        fun fetchCandidates(q: String, limit: Int) {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=$limit"
            val body = httpGet(url) ?: return
            val arr = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull() ?: return
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tid = obj.optLong("trackId", -1L)
                if (tid == -1L || seenTrackIds.add(tid)) rawItems.add(obj)
            }
        }

        // Query canonical studio title first so remix/2019-mix editions don't crowd out the canonical album with motion art
        val canonQuery = "$canonTitle $primaryArtist".trim()
        fetchCandidates(canonQuery, 8)
        if (!canonQuery.equals(query, ignoreCase = true)) {
            fetchCandidates(query, 6)
        }
        if (rawItems.isEmpty()) return@withContext null

        val editionTags = listOf(
            "super deluxe", "deluxe", "expanded", "anniversary", "special edition",
            "bonus", "tour edition", "2019 mix", "2018 mix", "2020 mix", "2021 mix",
            "2022 mix", "2023 mix", "live", "remix", "karaoke", "tribute",
        )
        val cl = canonTitle.lowercase()
        val pl = primaryArtist.lowercase()
        val scored = mutableListOf<ScoredCandidate>()

        for (item in rawItems) {
            val tName = item.optString("trackName").trim()
            val aName = item.optString("artistName").trim()
            val albName = item.optString("collectionName").trim()
            val durMs = item.optLong("trackTimeMillis", 0L)
            if (tName.isBlank() || aName.isBlank()) continue

            var score = 0
            val tl = tName.lowercase()
            val tCanon = canonicalTitle(tName).lowercase()
            if (tl == cl || tCanon == cl) score += 62
            else if (tl.contains(cl) || cl.contains(tl)) score += 38

            val al = aName.lowercase()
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

            // Strongly prefer canonical studio albums over Deluxe/Super Deluxe/2019 Mix/Live/Remix editions
            val albLower = albName.lowercase()
            var hasEditionTag = false
            for (tag in editionTags) {
                if (albLower.contains(tag) || tl.contains(tag)) {
                    score -= 20
                    hasEditionTag = true
                    break
                }
            }

            if (score >= 50) {
                val rawArt = item.optString("artworkUrl100").takeIf { it.isNotBlank() }
                val hiResArt = rawArt?.replace("100x100bb", "1200x1200bb")
                    ?.replace("100x100", "1200x1200")
                val albumUrl = item.optString("collectionViewUrl").takeIf { it.isNotBlank() }
                scored.add(
                    ScoredCandidate(
                        score = score,
                        isCanonicalStudio = !hasEditionTag,
                        match = AppleMusicMatch(
                            title = tName,
                            artist = aName,
                            album = albName.ifBlank { track.album },
                            artworkUrl = hiResArt,
                            durationMs = if (durMs > 0L) durMs else track.durationMs,
                            albumUrl = albumUrl,
                        ),
                    ),
                )
            }
        }

        if (scored.isEmpty()) return@withContext null
        scored.sortWith(compareByDescending<ScoredCandidate> { it.score }.thenByDescending { it.isCanonicalStudio })

        val topCandidate = scored.first()
        var chosenMatch = topCandidate.match
        var foundMotionUrl: String? = null

        // Probe up to 3 distinct candidate album URLs until a motionDetailTall/Square .m3u8 is found
        val probedUrls = HashSet<String>()
        for (cand in scored) {
            if (probedUrls.size >= 3) break
            if (topCandidate.score - cand.score > 30) break
            val url = cand.match.albumUrl?.substringBefore("?") ?: continue
            if (!probedUrls.add(url)) continue
            val mUrl = fetchMotionPosterM3u8(url)
            if (!mUrl.isNullOrBlank()) {
                foundMotionUrl = mUrl
                // Promote this candidate's clean canonical artwork + motion poster
                chosenMatch = cand.match
                break
            }
        }

        val enriched = chosenMatch.copy(motionPosterUrl = foundMotionUrl)
        cache.put(key, enriched)
        saveArtworkToDisk(key, track.ytVideoId, enriched.artworkUrl, enriched.motionPosterUrl)
        enriched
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

    private fun appleCatalogGet(url: String): String? = runCatching {
        val devToken = fetchWebDeveloperToken() ?: return null
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("Authorization", "Bearer $devToken")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Origin", "https://music.apple.com")
            setRequestProperty("Referer", "https://music.apple.com/")
            setRequestProperty("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Safari/605.1.15")
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            if (code == 401 || code == 403) cachedWebDevToken = null
            conn.disconnect()
            return null
        }
        conn.inputStream.bufferedReader().use { it.readText() }.also { conn.disconnect() }
    }.getOrNull()

    private val motionPreviewFrames = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun getPreviewFrameUrl(motionUrl: String?): String? {
        if (motionUrl.isNullOrBlank()) return null
        return motionPreviewFrames[stripMotionTag(motionUrl)]
    }

    private fun formatPreviewFrameUrl(rawUrl: String?, w: Int, h: Int): String? {
        val raw = rawUrl?.takeIf { it.startsWith("http") } ?: return null
        return raw
            .replace("{w}", w.toString())
            .replace("{h}", h.toString())
            .replace("{f}", "jpg")
            .replace("{c}", "sr")
    }

    private fun extractEditorialVideoUrl(ev: JSONObject?): String? {
        if (ev == null) return null
        for (k in listOf("motionDetailTall", "motionTallVideo3x4")) {
            val obj = ev.optJSONObject(k) ?: continue
            val video = obj.optString("video").takeIf { it.startsWith("http") } ?: continue
            formatPreviewFrameUrl(obj.optJSONObject("previewFrame")?.optString("url"), 1080, 1440)?.let {
                motionPreviewFrames[video] = it
            }
            return video
        }
        for (k in listOf("motionDetailSquare", "motionSquareVideo1x1")) {
            val obj = ev.optJSONObject(k) ?: continue
            val video = obj.optString("video").takeIf { it.startsWith("http") } ?: continue
            formatPreviewFrameUrl(obj.optJSONObject("previewFrame")?.optString("url"), 1080, 1080)?.let {
                motionPreviewFrames[video] = it
            }
            return "$video$SQUARE_MOTION_SUFFIX"
        }
        return null
    }

    private fun fetchMotionPosterM3u8(albumUrl: String): String? {
        motionCache.get(albumUrl)?.let { cached ->
            return if (cached == NO_MOTION) null else cached
        }
        val cleanUrl = albumUrl.substringBefore("?")
        var verifiedHttpSuccess = false
        // Primary: official Apple Music Web API editorialVideo (fast, reliable HLS .m3u8)
        val albumId = Regex("""/(\d{6,})(?:$|[/?])""").find(cleanUrl)?.groupValues?.getOrNull(1)
        if (!albumId.isNullOrBlank()) {
            val apiJson = appleCatalogGet("https://amp-api.music.apple.com/v1/catalog/$activeStorefront/albums/$albumId?extend=editorialVideo")
            if (!apiJson.isNullOrBlank()) {
                verifiedHttpSuccess = true
                val videoUrl = runCatching {
                    val ev = JSONObject(apiJson)
                        .optJSONArray("data")
                        ?.optJSONObject(0)
                        ?.optJSONObject("attributes")
                        ?.optJSONObject("editorialVideo")
                    extractEditorialVideoUrl(ev)
                }.getOrNull()
                if (!videoUrl.isNullOrBlank()) {
                    motionCache.put(albumUrl, videoUrl)
                    return videoUrl
                }
            }
        }
        val html = httpGet(cleanUrl, acceptHtml = true)
        if (html == null) {
            if (verifiedHttpSuccess) motionCache.put(albumUrl, NO_MOTION)
            return null
        }

        val tallFound = editorialTallRegex.find(html)?.groupValues?.getOrNull(1)
            ?: tallM3u8Regex.findAll(html)
                .map { it.value }
                .firstOrNull { it.contains("3x4", ignoreCase = true) || it.contains("tall", ignoreCase = true) }
        val squareFound = if (tallFound == null) {
            editorialSquareRegex.find(html)?.groupValues?.getOrNull(1)
                ?: tallM3u8Regex.find(html)?.value
        } else null

        val unescaped = when {
            tallFound != null -> tallFound.replace("\\/", "/").replace("\\u002F", "/")
            squareFound != null -> squareFound.replace("\\/", "/").replace("\\u002F", "/") + SQUARE_MOTION_SUFFIX
            else -> null
        }
        motionCache.put(albumUrl, unescaped ?: NO_MOTION)
        return unescaped
    }



    suspend fun fetchCuratedHomeCharts(): Pair<List<YtCollection>, List<YtCollection>> = withContext(Dispatchers.IO) {
        val body = appleCatalogGet("https://amp-api.music.apple.com/v1/catalog/$activeStorefront/charts?types=albums,playlists&limit=14")
            ?: return@withContext emptyList<YtCollection>() to emptyList()
        runCatching {
            val results = JSONObject(body).optJSONObject("results") ?: return@withContext emptyList<YtCollection>() to emptyList()
            fun parseList(key: String, prefix: String, type: String, fallbackSub: String): List<YtCollection> {
                val chartArr = results.optJSONArray(key) ?: return emptyList()
                val seen = HashSet<String>()
                return buildList {
                    for (c in 0 until chartArr.length()) {
                        val data = chartArr.optJSONObject(c)?.optJSONArray("data") ?: continue
                        for (i in 0 until data.length()) {
                            val item = data.optJSONObject(i) ?: continue
                            val id = item.optString("id").takeIf { it.isNotBlank() && seen.add(it) } ?: continue
                            val attrs = item.optJSONObject("attributes") ?: continue
                            val name = attrs.optString("name").takeIf { it.isNotBlank() } ?: continue
                            val sub = attrs.optString("artistName").takeIf { it.isNotBlank() }
                                ?: attrs.optString("curatorName").takeIf { it.isNotBlank() }
                                ?: fallbackSub
                            val artUrl = attrs.optJSONObject("artwork")?.optString("url")
                                ?.replace("{w}", "600")
                                ?.replace("{h}", "600")
                                ?.replace("{f}", "jpg")
                                ?.takeIf { it.startsWith("http") }
                            add(
                                YtCollection(
                                    browseId = "$prefix$id",
                                    title = name,
                                    subtitle = sub,
                                    artUri = artUrl,
                                    type = type,
                                )
                            )
                        }
                    }
                }.take(16)
            }
            val albums = parseList("albums", "APPLE_AL:", "ALBUM", "Apple Music Album")
            val playlists = parseList("playlists", "APPLE_PL:", "PLAYLIST", "Apple Music")
            albums to playlists
        }.getOrDefault(emptyList<YtCollection>() to emptyList())
    }

    suspend fun searchCatalogAlbums(query: String): List<YtCollection> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(q, "UTF-8")
        val body = appleCatalogGet("https://amp-api.music.apple.com/v1/catalog/$activeStorefront/search?term=$encoded&types=albums&limit=10")
            ?: return@withContext emptyList()
        runCatching {
            val data = JSONObject(body)
                .optJSONObject("results")
                ?.optJSONObject("albums")
                ?.optJSONArray("data")
                ?: return@withContext emptyList()
            val seenIds = HashSet<String>()
            buildList {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val id = item.optString("id").takeIf { it.isNotBlank() && seenIds.add(it) } ?: continue
                    val attrs = item.optJSONObject("attributes") ?: continue
                    val name = attrs.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val artist = attrs.optString("artistName").takeIf { it.isNotBlank() } ?: "Album"
                    val artUrl = attrs.optJSONObject("artwork")?.optString("url")
                        ?.replace("{w}", "600")
                        ?.replace("{h}", "600")
                        ?.replace("{f}", "jpg")
                        ?.takeIf { it.startsWith("http") }
                    add(
                        YtCollection(
                            browseId = "APPLE_AL:$id",
                            title = name,
                            subtitle = artist,
                            artUri = artUrl,
                            type = "ALBUM",
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchCatalogAlbumDetails(albumId: String): Pair<List<String>, String?> = withContext(Dispatchers.IO) {
        val cleanId = albumId.removePrefix("APPLE_AL:").trim()
        if (cleanId.isBlank()) return@withContext emptyList<String>() to null
        val body = appleCatalogGet("https://amp-api.music.apple.com/v1/catalog/$activeStorefront/albums/$cleanId?include=tracks&extend=editorialVideo")
            ?: return@withContext emptyList<String>() to null
        runCatching {
            val albumObj = JSONObject(body).optJSONArray("data")?.optJSONObject(0) ?: return@withContext emptyList<String>() to null
            val ev = albumObj.optJSONObject("attributes")?.optJSONObject("editorialVideo")
            val motionUrl = extractEditorialVideoUrl(ev)
            val tracksArr = albumObj.optJSONObject("relationships")?.optJSONObject("tracks")?.optJSONArray("data")
            val queries = buildList {
                if (tracksArr != null) {
                    for (i in 0 until tracksArr.length()) {
                        val attrs = tracksArr.optJSONObject(i)?.optJSONObject("attributes") ?: continue
                        val name = attrs.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val artist = attrs.optString("artistName").takeIf { it.isNotBlank() }.orEmpty()
                        add("$name $artist".trim())
                    }
                }
            }
            queries to motionUrl
        }.getOrDefault(emptyList<String>() to null)
    }

    suspend fun searchEditorialPlaylists(query: String): List<YtCollection> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(q, "UTF-8")
        val body = appleCatalogGet("https://amp-api.music.apple.com/v1/catalog/$activeStorefront/search?term=$encoded&types=playlists&limit=12")
            ?: return@withContext emptyList()
        runCatching {
            val data = JSONObject(body)
                .optJSONObject("results")
                ?.optJSONObject("playlists")
                ?.optJSONArray("data")
                ?: return@withContext emptyList()
            val seenIds = HashSet<String>()
            buildList {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val id = item.optString("id").takeIf { it.isNotBlank() && seenIds.add(it) } ?: continue
                    val attrs = item.optJSONObject("attributes") ?: continue
                    val name = attrs.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val curator = attrs.optString("curatorName").takeIf { it.isNotBlank() } ?: "Editorial Playlist"
                    val artUrl = attrs.optJSONObject("artwork")?.optString("url")
                        ?.replace("{w}", "600")
                        ?.replace("{h}", "600")
                        ?.replace("{f}", "jpg")
                        ?.takeIf { it.startsWith("http") }
                    add(
                        YtCollection(
                            browseId = "APPLE_PL:$id",
                            title = name,
                            subtitle = curator,
                            artUri = artUrl,
                            type = "PLAYLIST",
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchCatalogPlaylistMotionVideo(playlistIdOrUrl: String): String? = withContext(Dispatchers.IO) {
        val plId = Regex("""(pl\.[A-Za-z0-9._-]+)""").find(playlistIdOrUrl)?.groupValues?.getOrNull(1)
            ?: playlistIdOrUrl.trim().takeIf { it.isNotBlank() }
            ?: return@withContext null
        val cacheKey = "pl_motion:$plId"
        motionCache.get(cacheKey)?.let { cached ->
            return@withContext if (cached == NO_MOTION) null else cached
        }
        val body = appleCatalogGet("https://amp-api.music.apple.com/v1/catalog/$activeStorefront/playlists/$plId?extend=editorialVideo")
            ?: return@withContext null
        val videoUrl = runCatching {
            val ev = JSONObject(body)
                .optJSONArray("data")
                ?.optJSONObject(0)
                ?.optJSONObject("attributes")
                ?.optJSONObject("editorialVideo")
            extractEditorialVideoUrl(ev)
        }.getOrNull()
        motionCache.put(cacheKey, videoUrl ?: NO_MOTION)
        videoUrl
    }

    suspend fun fetchCatalogPlaylistTracks(playlistIdOrUrl: String): List<String> = withContext(Dispatchers.IO) {
        val plId = Regex("""(pl\.[A-Za-z0-9._-]+)""").find(playlistIdOrUrl)?.groupValues?.getOrNull(1)
            ?: playlistIdOrUrl.trim().takeIf { it.isNotBlank() }
            ?: return@withContext emptyList()
        val body = appleCatalogGet("https://amp-api.music.apple.com/v1/catalog/$activeStorefront/playlists/$plId/tracks?limit=100")
            ?: return@withContext emptyList()
        runCatching {
            val data = JSONObject(body).optJSONArray("data") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until data.length()) {
                    val attrs = data.optJSONObject(i)?.optJSONObject("attributes") ?: continue
                    val title = attrs.optString("name").trim()
                    val artist = attrs.optString("artistName").trim()
                    if (title.isNotBlank()) add(if (artist.isNotBlank()) "$title $artist" else title)
                }
            }
        }.getOrDefault(emptyList())
    }

    @Volatile private var cachedWebDevToken: String? = null
    @Volatile private var activeStorefront: String = "in"
    @Volatile var lastAppleLibraryError: String? = null
        private set

    private fun detectUserStorefront(userToken: String): String {
        val body = appleAmpGet("https://amp-api.music.apple.com/v1/me/storefront", userToken)
            ?: return activeStorefront
        val sf = runCatching {
            JSONObject(body).optJSONArray("data")?.optJSONObject(0)?.optString("id")
        }.getOrNull()?.trim()?.lowercase()?.takeIf { it.length in 2..3 }
        if (sf != null) activeStorefront = sf
        return activeStorefront
    }

    private fun normalizeUserToken(raw: String): String {
        val trimmed = raw.trim().trim('"').trim('\'')
        return if (trimmed.contains("%2B", ignoreCase = true) ||
            trimmed.contains("%2F", ignoreCase = true) ||
            trimmed.contains("%3D", ignoreCase = true)
        ) {
            runCatching { URLDecoder.decode(trimmed, "UTF-8") }.getOrDefault(trimmed)
        } else {
            trimmed
        }
    }

    private fun fetchWebDeveloperToken(): String? {
        cachedWebDevToken?.let { return it }
        val html = httpGet("https://music.apple.com/in/browse", acceptHtml = true) ?: run {
            lastAppleLibraryError = "Could not reach music.apple.com"
            return null
        }
        val jsPath = Regex("""/assets/index[^"'\s]+\.js""").find(html)?.value ?: run {
            lastAppleLibraryError = "Apple Music web bundle not found"
            return null
        }
        val js = httpGet("https://music.apple.com$jsPath", acceptHtml = false) ?: run {
            lastAppleLibraryError = "Could not load Apple Music web bundle"
            return null
        }
        val jwtMatches = Regex("""eyJ[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]{20,}""")
            .findAll(js)
            .map { it.value }
            .toList()
        val jwt = jwtMatches.firstOrNull { it.startsWith("eyJ0eXAiOiJKV1QiLCJhbGciOiJFUzI1NiIsImtpZCI6IldlYl") }
            ?: jwtMatches.firstOrNull()
            ?: run {
                lastAppleLibraryError = "Apple Music web token not found"
                return null
            }
        cachedWebDevToken = jwt
        return jwt
    }

    private fun appleAmpGet(url: String, userToken: String): String? = runCatching {
        val devToken = fetchWebDeveloperToken() ?: return null
        val cleanToken = normalizeUserToken(userToken)
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("Authorization", "Bearer $devToken")
            setRequestProperty("Media-User-Token", cleanToken)
            setRequestProperty("Music-User-Token", cleanToken)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Origin", "https://music.apple.com")
            setRequestProperty("Referer", "https://music.apple.com/")
            setRequestProperty("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Safari/605.1.15")
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            if (code == 401 || code == 403) {
                cachedWebDevToken = null
                lastAppleLibraryError = "Apple Music rejected token (HTTP $code)"
            } else {
                lastAppleLibraryError = "Apple Music API error (HTTP $code)"
            }
            conn.disconnect()
            return null
        }
        lastAppleLibraryError = null
        conn.inputStream.bufferedReader().use { it.readText() }.also { conn.disconnect() }
    }.onFailure {
        lastAppleLibraryError = it.message ?: "Network error"
    }.getOrNull()

    suspend fun fetchLibraryPlaylists(userToken: String): List<YtCollection> = withContext(Dispatchers.IO) {
        if (userToken.isBlank()) return@withContext emptyList()
        detectUserStorefront(userToken)
        val out = mutableListOf<YtCollection>()
        val seenIds = HashSet<String>()

        var nextUrl: String? = "https://amp-api.music.apple.com/v1/me/library/playlists?limit=100&include=catalog"
        var page = 0
        while (nextUrl != null && page < 3) {
            page++
            val plBody = appleAmpGet(nextUrl, userToken) ?: break
            nextUrl = runCatching {
                val root = JSONObject(plBody)
                val data = root.optJSONArray("data")
                if (data != null) {
                    for (i in 0 until data.length()) {
                        val item = data.optJSONObject(i) ?: continue
                        val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val attrs = item.optJSONObject("attributes") ?: continue
                        val name = attrs.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val catalogObj = item.optJSONObject("relationships")
                            ?.optJSONObject("catalog")
                            ?.optJSONArray("data")
                            ?.optJSONObject(0)
                        val globalId = catalogObj?.optString("id")?.takeIf { it.startsWith("pl.") }
                            ?: attrs.optJSONObject("playParams")?.optString("globalId")?.takeIf { it.startsWith("pl.") }
                        val catAttrs = catalogObj?.optJSONObject("attributes")
                        val rawArt = catAttrs?.optJSONObject("artwork")?.optString("url")
                            ?.takeIf { it.startsWith("http") }
                            ?: attrs.optJSONObject("artwork")?.optString("url")
                                ?.takeIf { it.startsWith("http") }
                        val artUrl = rawArt
                            ?.replace("{w}", "600")
                            ?.replace("{h}", "600")
                            ?.replace("{f}", "jpg")
                        val browseId = if (globalId != null) "APPLE_PL:$globalId" else "APPLE_LIB_PL:$id"
                        if (!seenIds.add(browseId)) continue
                        val subtitle = catAttrs?.optString("curatorName")?.takeIf { it.isNotBlank() }
                            ?: if (globalId != null) "Apple Music Playlist" else "Library Playlist"
                        out += YtCollection(
                            browseId = browseId,
                            title = name,
                            subtitle = subtitle,
                            artUri = artUrl,
                            type = "PLAYLIST",
                        )
                    }
                }
                root.optString("next").takeIf { it.isNotBlank() }?.let { rel ->
                    if (rel.startsWith("http")) rel else "https://amp-api.music.apple.com$rel&include=catalog"
                }
            }.getOrNull()
        }

        val albBody = appleAmpGet("https://amp-api.music.apple.com/v1/me/library/albums?limit=50", userToken)
        if (albBody != null) {
            runCatching {
                val data = JSONObject(albBody).optJSONArray("data")
                if (data != null) {
                    for (i in 0 until data.length()) {
                        val item = data.optJSONObject(i) ?: continue
                        val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val attrs = item.optJSONObject("attributes") ?: continue
                        val name = attrs.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val artist = attrs.optString("artistName").takeIf { it.isNotBlank() } ?: "Album"
                        val artUrl = attrs.optJSONObject("artwork")?.optString("url")
                            ?.replace("{w}", "600")?.replace("{h}", "600")
                            ?.takeIf { it.startsWith("http") }
                        out += YtCollection(
                            browseId = "APPLE_LIB_ALB:$id",
                            title = name,
                            subtitle = artist,
                            artUri = artUrl,
                            type = "ALBUM",
                        )
                    }
                }
            }
        }
        out
    }

    suspend fun fetchLibraryPlaylistTracks(userToken: String, playlistId: String, isAlbum: Boolean = false): List<String> = withContext(Dispatchers.IO) {
        if (userToken.isBlank() || playlistId.isBlank()) return@withContext emptyList()
        detectUserStorefront(userToken)
        val endpoint = if (isAlbum) {
            "https://amp-api.music.apple.com/v1/me/library/albums/$playlistId/tracks?limit=100"
        } else {
            "https://amp-api.music.apple.com/v1/me/library/playlists/$playlistId/tracks?limit=100"
        }
        val body = appleAmpGet(endpoint, userToken)
        val directTracks = if (body != null) {
            runCatching {
                val data = JSONObject(body).optJSONArray("data") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until data.length()) {
                        val attrs = data.optJSONObject(i)?.optJSONObject("attributes") ?: continue
                        val title = attrs.optString("name").trim()
                        val artist = attrs.optString("artistName").trim()
                        if (title.isNotBlank()) add(if (artist.isNotBlank()) "$title $artist" else title)
                    }
                }
            }.getOrDefault(emptyList())
        } else emptyList()
        if (directTracks.isNotEmpty() || isAlbum) return@withContext directTracks

        // Curated Apple Music playlists saved in library often require resolving their catalog pl.xxxx ID
        val metaBody = appleAmpGet(
            "https://amp-api.music.apple.com/v1/me/library/playlists/$playlistId?include=catalog",
            userToken,
        ) ?: return@withContext emptyList()
        val catalogPlId = runCatching {
            val item = JSONObject(metaBody).optJSONArray("data")?.optJSONObject(0)
            item?.optJSONObject("relationships")
                ?.optJSONObject("catalog")
                ?.optJSONArray("data")
                ?.optJSONObject(0)
                ?.optString("id")
                ?.takeIf { it.startsWith("pl.") }
                ?: item?.optJSONObject("attributes")
                    ?.optJSONObject("playParams")
                    ?.optString("globalId")
                    ?.takeIf { it.startsWith("pl.") }
        }.getOrNull() ?: return@withContext emptyList()
        fetchCatalogPlaylistTracks(catalogPlId)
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
