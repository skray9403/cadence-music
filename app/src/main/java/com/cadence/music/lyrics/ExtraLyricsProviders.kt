package com.cadence.music.lyrics

import android.util.Base64
import com.cadence.music.catalog.AppleMusicMatcher
import com.cadence.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs
import kotlin.math.min

/**
 * Extra lyrics providers ported from Laya:
 *  - Musixmatch (word-level richsync + subtitle fallback)
 *  - PaxSenix (keyless Apple Music timed proxy)
 *  - KuGou (line-synced mobile API with credit/instrumental stripping)
 *  - Unison (community TTML / Enhanced LRC / LRC)
 *  - Megalobiz (community synced LRC)
 *  - Genius (last-resort unsynced fallback)
 */
object ExtraLyricsProviders {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private const val BROWSER_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val mxmMutex = Mutex()
    @Volatile private var mxmSecret: String? = null
    @Volatile private var mxmToken: String? = null
    private val mxmGuid = UUID.randomUUID().toString()
    private const val MXM_FALLBACK_SECRET = "f09016176ba43a1cfd1031fbd6b3d26c"

    // -------------------------------------------------------------------------
    // 1. Musixmatch (word-level RichSync + line-synced subtitle fallback)
    // -------------------------------------------------------------------------
    suspend fun fetchMusixmatch(track: Track): LyricsDocument? = withContext(Dispatchers.IO) {
        val cleanTitle = AppleMusicMatcher.cleanTitle(track.title)
        val artist = primaryArtist(track.artist)
        val durSec = (track.durationMs / 1000L).toInt()

        val searchResp = mxmSignedGet("track.search", mapOf(
            "q_track" to cleanTitle,
            "q_artist" to artist,
            "f_has_lyrics" to "1",
            "s_track_rating" to "desc",
            "quorum_factor" to "1",
            "page_size" to "8",
            "page" to "1",
        )) ?: return@withContext null

        val trackList = runCatching {
            json.parseToJsonElement(searchResp).jsonObject["message"]?.jsonObject
                ?.get("body")?.jsonObject?.get("track_list")?.jsonArray
        }.getOrNull() ?: return@withContext null

        val best = trackList.mapNotNull { it.jsonObject["track"] as? JsonObject }.maxByOrNull { tr ->
            var score = 0.0
            val tn = tr.str("track_name").lowercase()
            val an = tr.str("artist_name").lowercase()
            val qt = cleanTitle.lowercase()
            val qa = artist.lowercase()
            score += when {
                tn == qt -> 80.0
                tn.contains(qt) || qt.contains(tn) -> 40.0
                else -> 0.0
            }
            if (an.contains(qa) || qa.contains(an)) score += 40.0
            val len = tr["track_length"]?.jsonPrimitive?.intOrNull
            if (len != null && durSec > 0) {
                val diff = abs(len - durSec)
                score += when {
                    diff <= 2 -> 30.0
                    diff <= 5 -> 15.0
                    diff <= 10 -> 5.0
                    else -> -20.0
                }
            }
            score
        } ?: return@withContext null

        val trackId = best["track_id"]?.jsonPrimitive?.longOrNull ?: return@withContext null
        val hasRich = best["has_richsync"]?.jsonPrimitive?.intOrNull ?: 0
        if (hasRich != 0) {
            val richResp = mxmSignedGet("track.richsync.get", mapOf("track_id" to trackId.toString()))
            val richBody = richResp?.let {
                runCatching {
                    json.parseToJsonElement(it).jsonObject["message"]?.jsonObject
                        ?.get("body")?.jsonObject?.get("richsync")?.jsonObject
                        ?.str("richsync_body")
                }.getOrNull()
            }
            if (!richBody.isNullOrBlank()) {
                parseMxmRichSync(richBody)?.let { return@withContext it }
            }
        }

        val hasSub = best["has_subtitles"]?.jsonPrimitive?.intOrNull ?: 0
        if (hasSub != 0) {
            val subResp = mxmSignedGet("track.subtitle.get", mapOf(
                "track_id" to trackId.toString(),
                "subtitle_format" to "mxm",
            ))
            val subBody = subResp?.let {
                runCatching {
                    json.parseToJsonElement(it).jsonObject["message"]?.jsonObject
                        ?.get("body")?.jsonObject?.get("subtitle")?.jsonObject
                        ?.str("subtitle_body")
                }.getOrNull()
            }
            if (!subBody.isNullOrBlank()) {
                parseMxmSubtitle(subBody)?.let { return@withContext it }
            }
        }
        null
    }

    private fun parseMxmRichSync(body: String): LyricsDocument? {
        val entries = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull() ?: return null
        val lines = entries.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val startSec = obj["ts"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val endSec = obj["te"]?.jsonPrimitive?.doubleOrNull ?: (startSec + 3.0)
            val lineStart = (startSec * 1000.0).toLong()
            val lineEnd = maxOf(lineStart + 300L, (endSec * 1000.0).toLong())
            val frags = obj["l"] as? JsonArray
            val words = mutableListOf<WordTiming>()
            if (frags != null) {
                var prev = lineStart
                for (i in frags.indices) {
                    val f = frags[i] as? JsonObject ?: continue
                    val txt = f.str("c")
                    if (txt.isEmpty()) continue
                    val off = f["o"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                    val ws = maxOf(lineStart, prev, ((startSec + off) * 1000.0).toLong())
                    val nextOff = (frags.getOrNull(i + 1) as? JsonObject)?.get("o")?.jsonPrimitive?.doubleOrNull
                    val we = if (nextOff != null) {
                        maxOf(ws + 40L, minOf(lineEnd, ((startSec + nextOff) * 1000.0).toLong()))
                    } else {
                        maxOf(ws + 40L, lineEnd)
                    }
                    prev = ws
                    words += WordTiming(text = txt, startMs = ws, endMs = we)
                }
            }
            val text = obj.str("x").trim().ifBlank { words.joinToString("") { it.text }.trim() }
            if (text.isBlank()) return@mapNotNull null
            SyncedLyricLine(
                startMs = lineStart,
                endMs = lineEnd,
                text = text,
                words = words,
                romanization = LyricsRomanizer.romanizeIfNonLatin(text),
            )
        }.sortedBy { it.startMs }
        if (lines.isEmpty()) return null
        return LyricsDocument(
            lines = lines,
            source = "Musixmatch",
            isWordSynced = lines.any { it.words.isNotEmpty() },
            isSynced = true,
        )
    }

    private fun parseMxmSubtitle(body: String): LyricsDocument? {
        val arr = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull() ?: return null
        val rawLines = arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val txt = obj.str("text").trim()
            val total = (obj["time"] as? JsonObject)?.get("total")?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            if (txt.isBlank()) return@mapNotNull null
            (total * 1000.0).toLong() to txt
        }
        if (rawLines.isEmpty()) return null
        val lines = rawLines.mapIndexed { idx, (start, txt) ->
            val next = rawLines.getOrNull(idx + 1)?.first ?: (start + 4500L)
            SyncedLyricLine(
                startMs = start,
                endMs = maxOf(start + 500L, next),
                text = txt,
                romanization = LyricsRomanizer.romanizeIfNonLatin(txt),
            )
        }
        return LyricsDocument(lines = lines, source = "Musixmatch", isSynced = true)
    }

    private suspend fun mxmSignedGet(endpoint: String, params: Map<String, String>): String? {
        val secret = mxmSecret ?: MXM_FALLBACK_SECRET.also { mxmSecret = it }
        val token = getMxmToken(secret) ?: return null
        val base = buildString {
            append("https://apic.musixmatch.com/ws/1.1/").append(endpoint)
            append("?app_id=mobile-app-v1.0&format=json")
            params.forEach { (k, v) ->
                append('&').append(k).append('=').append(URLEncoder.encode(v, "UTF-8"))
            }
            append("&usertoken=").append(URLEncoder.encode(token, "UTF-8"))
        }
        val first = httpGet(signMxm(base, secret))
        if (first != null && !mxmUnauthorized(first)) return first
        mxmToken = null
        val freshToken = getMxmToken(secret) ?: return null
        val retry = base.substringBefore("&usertoken=") + "&usertoken=" + URLEncoder.encode(freshToken, "UTF-8")
        return httpGet(signMxm(retry, secret))
    }

    private suspend fun getMxmToken(secret: String): String? = mxmToken ?: mxmMutex.withLock {
        mxmToken ?: run {
            val url = "https://apic.musixmatch.com/ws/1.1/token.get?app_id=mobile-app-v1.0&guid=$mxmGuid&format=json"
            val body = httpGet(signMxm(url, secret)) ?: return@run null
            runCatching {
                json.parseToJsonElement(body).jsonObject["message"]?.jsonObject
                    ?.get("body")?.jsonObject?.str("user_token")?.takeIf { it.isNotBlank() }
            }.getOrNull()?.also { mxmToken = it }
        }
    }

    private fun mxmUnauthorized(body: String): Boolean {
        val code = runCatching {
            json.parseToJsonElement(body).jsonObject["message"]?.jsonObject
                ?.get("header")?.jsonObject?.get("status_code")?.jsonPrimitive?.intOrNull
        }.getOrNull()
        return code == 401 || code == 402
    }

    private fun signMxm(url: String, secret: String): String {
        val normalized = url.replace("%20", "+").replace(" ", "+")
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val utcDate = fmt.format(Date())
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val sig = Base64.encodeToString(mac.doFinal("$normalized$utcDate".toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$normalized&signature=${URLEncoder.encode(sig, "UTF-8")}&signature_protocol=sha256"
    }

    // -------------------------------------------------------------------------
    // 2. PaxSenix (keyless Apple Music word-timed proxy)
    // -------------------------------------------------------------------------
    suspend fun fetchPaxSenix(track: Track): LyricsDocument? = withContext(Dispatchers.IO) {
        val appleId = track.appleMusicCatalogId
            ?: runCatching { AppleMusicMatcher.match(track)?.adamId }.getOrNull()
            ?: return@withContext null
        val url = "https://lyrics.paxsenix.org/apple-music/lyrics?id=${URLEncoder.encode(appleId, "UTF-8")}&ttml=true"
        val raw = httpGet(url) ?: return@withContext null
        parsePaxSenixTimed(raw)
    }

    private fun parsePaxSenixTimed(raw: String): LyricsDocument? {
        val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return null
        val content = root["content"] as? JsonArray ?: return null
        val rows = content.mapNotNull { it as? JsonObject }
        val lines = rows.mapIndexedNotNull { idx, row ->
            val start = row["timestamp"]?.jsonPrimitive?.longOrNull ?: return@mapIndexedNotNull null
            val nextStart = rows.getOrNull(idx + 1)?.get("timestamp")?.jsonPrimitive?.longOrNull
            val wordArr = row["text"] as? JsonArray ?: return@mapIndexedNotNull null
            val words = mutableListOf<WordTiming>()
            val sb = StringBuilder()
            for (wi in wordArr.indices) {
                val wObj = wordArr[wi] as? JsonObject ?: continue
                val wText = wObj.str("text").trim()
                if (wText.isEmpty()) continue
                val wStart = wObj["timestamp"]?.jsonPrimitive?.longOrNull ?: start
                val wEnd = wObj["endtime"]?.jsonPrimitive?.longOrNull
                    ?: (wordArr.getOrNull(wi + 1) as? JsonObject)?.get("timestamp")?.jsonPrimitive?.longOrNull
                    ?: nextStart
                    ?: (wStart + 700L)
                val joinsNext = (wObj["part"] as? JsonPrimitive)?.booleanOrNull == true
                val rendered = if (joinsNext) wText else "$wText "
                sb.append(rendered)
                words += WordTiming(text = rendered, startMs = wStart, endMs = maxOf(wStart + 40L, wEnd))
            }
            val text = sb.toString().trim()
            if (text.isBlank()) return@mapIndexedNotNull null
            val end = maxOf(start + 500L, nextStart ?: words.lastOrNull()?.endMs ?: (start + 4000L))
            SyncedLyricLine(
                startMs = start,
                endMs = end,
                text = text,
                words = words,
                romanization = LyricsRomanizer.romanizeIfNonLatin(text),
            )
        }
        if (lines.isEmpty()) return null
        return LyricsDocument(
            lines = lines,
            source = "PaxSenix",
            isWordSynced = lines.any { it.words.isNotEmpty() },
            isSynced = true,
        )
    }

    // -------------------------------------------------------------------------
    // 3. KuGou (line-synced mobile API with credit & instrumental stripping)
    // -------------------------------------------------------------------------
    private val KUGOU_STAMPED = Regex("""\[\d{2}:\d{2}\.\d{2,3}].*""")
    private val KUGOU_CREDIT = Regex(""".+][^\[]+[:：].+""")
    private val KUGOU_INSTRUMENTAL = Regex("""纯音乐.*欣赏""")

    suspend fun fetchKuGou(track: Track): LyricsDocument? = withContext(Dispatchers.IO) {
        val cleanTitle = AppleMusicMatcher.cleanTitle(track.title)
        val artist = primaryArtist(track.artist)
        val keyword = "$cleanTitle - $artist".trim()
        val seconds = (track.durationMs / 1000L).toInt()

        val searchUrl = "https://mobileservice.kugou.com/api/v3/search/song?version=9108&plat=0&pagesize=8&showtype=0&keyword=" +
            URLEncoder.encode(keyword, "UTF-8")
        val hashes = httpGet(searchUrl)?.let { body ->
            runCatching {
                json.parseToJsonElement(body).jsonObject["data"]?.jsonObject?.get("info")?.jsonArray
                    .orEmpty()
                    .mapNotNull { el ->
                        val o = el.jsonObject
                        val h = o.str("hash").ifBlank { return@mapNotNull null }
                        val d = o["duration"]?.jsonPrimitive?.intOrNull ?: -1
                        if (seconds > 0 && d > 0 && abs(d - seconds) > 8) null else h to abs(d - seconds)
                    }
                    .sortedBy { it.second }
                    .map { it.first }
            }.getOrNull()
        }.orEmpty()

        var candId: String? = null
        var candKey: String? = null
        for (h in hashes.take(3)) {
            val lrcSearch = httpGet("https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&hash=$h") ?: continue
            val first = runCatching {
                json.parseToJsonElement(lrcSearch).jsonObject["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            }.getOrNull()
            if (first != null) {
                candId = first.str("id").ifBlank { null }
                candKey = first.str("accesskey").ifBlank { null }
                if (candId != null && candKey != null) break
            }
        }
        if (candId == null || candKey == null) {
            val durParam = if (seconds > 0) "&duration=${seconds * 1000}" else ""
            val lrcSearch = httpGet(
                "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=${URLEncoder.encode(keyword, "UTF-8")}$durParam",
            ) ?: return@withContext null
            val first = runCatching {
                json.parseToJsonElement(lrcSearch).jsonObject["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            }.getOrNull() ?: return@withContext null
            candId = first.str("id").ifBlank { return@withContext null }
            candKey = first.str("accesskey").ifBlank { return@withContext null }
        }

        val dlBody = httpGet(
            "https://lyrics.kugou.com/download?fmt=lrc&charset=utf8&client=pc&ver=1&id=$candId&accesskey=$candKey",
        ) ?: return@withContext null
        val contentB64 = runCatching {
            json.parseToJsonElement(dlBody).jsonObject.str("content")
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@withContext null

        val decoded = runCatching { String(Base64.decode(contentB64, Base64.DEFAULT), Charsets.UTF_8) }.getOrNull()
            ?: return@withContext null
        val lines = decoded.lineSequence().filter { KUGOU_STAMPED.matches(it) }.toList()
        if (lines.isEmpty()) return@withContext null
        val headLimit = min(20, lines.lastIndex)
        val headCut = (headLimit downTo 0).firstOrNull { KUGOU_CREDIT.matches(lines[it]) }?.let { it + 1 } ?: 0
        val trimmed = lines.drop(headCut)
        if (trimmed.isEmpty() || trimmed.all { KUGOU_INSTRUMENTAL.containsMatchIn(it) }) return@withContext null

        LrcParser.parse(trimmed.joinToString("\n"), source = "KuGou", defaultDurationMs = track.durationMs)
    }

    // -------------------------------------------------------------------------
    // 4. Unison (community TTML / Enhanced LRC / LRC)
    // -------------------------------------------------------------------------
    suspend fun fetchUnison(track: Track): LyricsDocument? = withContext(Dispatchers.IO) {
        val cleanTitle = AppleMusicMatcher.cleanTitle(track.title)
        val artist = primaryArtist(track.artist)
        val url = buildString {
            append("https://unison.boidu.dev/lyrics?song=").append(URLEncoder.encode(cleanTitle, "UTF-8"))
            append("&artist=").append(URLEncoder.encode(artist, "UTF-8"))
            if (track.album.isNotBlank()) append("&album=").append(URLEncoder.encode(track.album, "UTF-8"))
            val sec = track.durationMs / 1000L
            if (sec > 0L) append("&duration=").append(sec)
        }
        val body = httpGet(url) ?: return@withContext null
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return@withContext null
        if (root["success"]?.jsonPrimitive?.booleanOrNull != true) return@withContext null
        val data = root["data"] as? JsonObject ?: return@withContext null
        val raw = data.str("lyrics").takeIf { it.isNotBlank() } ?: return@withContext null
        if (data.str("format").equals("ttml", ignoreCase = true)) {
            return@withContext null // TTML is already handled by Apple/LyricsPlus; LRC/plain parsed below
        }
        LrcParser.parse(raw, source = "Unison", defaultDurationMs = track.durationMs)
    }

    // -------------------------------------------------------------------------
    // 5. Megalobiz (community synced LRC)
    // -------------------------------------------------------------------------
    private val MEGA_LINK = Regex("""href=["'](/lrc/maker/download/[^"']+)["']""", RegexOption.IGNORE_CASE)
    private val MEGA_BODY = Regex(
        """id=["']lrc_[^"']*_details["'][^>]*>(.*?)</span>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    suspend fun fetchMegalobiz(track: Track): LyricsDocument? = withContext(Dispatchers.IO) {
        val query = "${primaryArtist(track.artist)} ${AppleMusicMatcher.cleanTitle(track.title)}".trim()
        val searchHtml = httpGet("https://www.megalobiz.com/searchall?qry=" + URLEncoder.encode(query, "UTF-8"))
            ?: return@withContext null
        val path = MEGA_LINK.find(searchHtml)?.groupValues?.getOrNull(1)?.replace("&amp;", "&")
            ?: return@withContext null
        val pageHtml = httpGet("https://www.megalobiz.com$path") ?: return@withContext null
        val raw = MEGA_BODY.find(pageHtml)?.groupValues?.getOrNull(1) ?: return@withContext null
        val lrc = raw
            .replace(Regex("""(?i)<br\s*/?>"""), "\n")
            .replace(Regex("""<[^>]+>"""), "")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
        LrcParser.parse(lrc, source = "Megalobiz", defaultDurationMs = track.durationMs)
    }

    // -------------------------------------------------------------------------
    // 6. Genius (last-resort unsynced fallback, lightweight HTML parser)
    // -------------------------------------------------------------------------
    private val GENIUS_CONTAINER = Regex(
        """<div[^>]*data-lyrics-container=["']true["'][^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    suspend fun fetchGenius(track: Track): LyricsDocument? = withContext(Dispatchers.IO) {
        val cleanTitle = AppleMusicMatcher.cleanTitle(track.title)
        val artist = primaryArtist(track.artist)
        val query = "$artist $cleanTitle".trim()
        val searchUrl = "https://genius.com/api/search/multi?q=" + URLEncoder.encode(query, "UTF-8")
        val body = httpGet(searchUrl, ua = "Cadence") ?: return@withContext null
        val songUrl = runCatching {
            val sections = json.parseToJsonElement(body).jsonObject["response"]?.jsonObject
                ?.get("sections")?.jsonArray ?: return@runCatching null
            val songSec = sections.firstOrNull {
                (it as? JsonObject)?.str("type") == "song"
            }?.jsonObject ?: return@runCatching null
            val hits = songSec["hits"]?.jsonArray.orEmpty()
            val normT = cleanTitle.lowercase()
            val normA = artist.lowercase()
            hits.mapNotNull { (it as? JsonObject)?.get("result") as? JsonObject }.maxByOrNull { res ->
                val t = res.str("title").lowercase()
                val a = res.str("artist_names").lowercase()
                var s = 0
                if (t == normT) s += 50 else if (t.contains(normT) || normT.contains(t)) s += 25
                if (a == normA) s += 40 else if (a.contains(normA) || normA.contains(a)) s += 20
                val p = res.str("path").lowercase()
                if ("translation" in p || "tracklist" in p) s -= 40
                s
            }?.str("url")?.takeIf { it.startsWith("https://") }
        }.getOrNull() ?: return@withContext null

        val html = httpGet(songUrl, ua = "Cadence") ?: return@withContext null
        val chunks = GENIUS_CONTAINER.findAll(html).map { m ->
            m.groupValues[1]
                .replace(Regex("""(?is)<script[^>]*>.*?</script>"""), "")
                .replace(Regex("""(?is)<style[^>]*>.*?</style>"""), "")
                .replace(Regex("""(?i)<br\s*/?>"""), "\n")
                .replace(Regex("""<[^>]+>"""), "")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#x27;", "'")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace(Regex("""\d*You might also like""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\d*Embed\s*$""", RegexOption.IGNORE_CASE), "")
                .trim()
        }.filter { it.isNotBlank() }.toList()
        if (chunks.isEmpty()) return@withContext null
        val text = chunks.joinToString("\n")
        LrcParser.parse(text, source = "Genius", defaultDurationMs = track.durationMs)?.copy(isSynced = false)
    }

    private fun primaryArtist(artist: String): String =
        artist.split(",", "&", "feat.", "ft.", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty().ifBlank { artist }

    private fun httpGet(url: String, ua: String = BROWSER_UA): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 7_000
            setRequestProperty("User-Agent", ua)
            setRequestProperty("Accept", "application/json, text/html, */*")
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
        }
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
}
