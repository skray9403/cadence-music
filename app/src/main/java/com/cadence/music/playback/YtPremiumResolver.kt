package com.cadence.music.playback

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.util.Log
import android.webkit.WebView
import com.enes.innertube.InnerTube
import com.enes.innertube.models.StreamInfo
import com.enes.innertube.models.YouTubeClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Unlocks authenticated YouTube Music Premium streams (itag 774 ~293 kbps Opus,
 * itag 141 ~259 kbps AAC) from WEB_REMIX by caching YouTube's player base.js and
 * evaluating its signatureCipher & n-parameter transforms inside an off-screen
 * Chromium WebView. Falls back cleanly to null on any failure so anonymous
 * playback never breaks.
 */
object YtPremiumResolver {
    private const val TAG = "YtPremiumResolver"
    private const val MUSIC_ORIGIN = "https://music.youtube.com"
    private val UA = YouTubeClient.WEB_REMIX.userAgent

    private data class PlayerJsBundle(
        val sts: Int,
        val sigFuncName: String,
        val sigJs: String,
        val nFuncName: String?,
        val nJs: String?,
    )

    private val initLock = Mutex()
    private val jsEvalLock = Mutex()
    @Volatile private var cachedBundle: PlayerJsBundle? = null
    @Volatile private var webView: WebView? = null
    @Volatile private var retryAfterMs: Long = 0L

    /** Preserves WEB_REMIX loudnessDb even if playback falls back to VISIONOS. */
    val loudnessCache = ConcurrentHashMap<String, Float>()

    fun isBluetoothA2dpActive(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
        }
    }

    suspend fun resolve(
        context: Context,
        videoId: String,
        preferAacOnBluetooth: Boolean,
    ): StreamInfo? {
        if (!InnerTube.isLoggedIn) return null
        val now = System.currentTimeMillis()
        if (now < retryAfterMs) return null

        return try {
            val bundle = ensurePlayerJs(context) ?: run {
                retryAfterMs = now + 10 * 60_000L
                return null
            }
            val res = InnerTube.webMusicPlayer(videoId, bundle.sts)
            val status = (res["playabilityStatus"] as? JsonObject)?.str("status")
            if (status != "OK") {
                Log.w(TAG, "WEB_REMIX player status=$status for $videoId")
                return null
            }
            val streaming = res["streamingData"] as? JsonObject ?: return null
            val formats = (streaming["adaptiveFormats"] as? JsonArray).orEmpty()
                .mapNotNull { it as? JsonObject }
                .filter { it.str("mimeType")?.startsWith("audio/") == true }
            if (formats.isEmpty()) return null

            val loudnessDb = InnerTube.loudnessOf(res, formats.first())
            if (loudnessDb != null) loudnessCache[videoId] = loudnessDb

            val preferAac = preferAacOnBluetooth && isBluetoothA2dpActive(context)
            val candidates = pickPremiumCandidates(formats, preferAac)
            val expiresIn = streaming.str("expiresInSeconds")?.toLongOrNull() ?: 21_540L

            for (fmt in candidates) {
                val itag = fmt.str("itag") ?: continue
                val bitrate = fmt.str("bitrate")?.toIntOrNull() ?: 0
                val mime = fmt.str("mimeType") ?: "audio/mp4"
                val finalUrl = resolveFormatUrl(context, bundle, fmt) ?: continue

                val probeCode = withContext(Dispatchers.IO) { probeRange(finalUrl) }
                Log.i(TAG, "WEB_REMIX probe $videoId itag=$itag (${bitrate / 1000}kbps, $mime) http=$probeCode")
                if (probeCode == 206 || probeCode == 200) {
                    return StreamInfo(
                        url = finalUrl,
                        mimeType = mime,
                        bitrate = bitrate,
                        userAgent = UA,
                        clientName = "WEB_REMIX (Premium)",
                        expiresAtMs = System.currentTimeMillis() + (expiresIn - 120).coerceAtLeast(60) * 1000L,
                        loudnessDb = InnerTube.loudnessOf(res, fmt) ?: loudnessDb,
                    )
                }
            }
            null
        } catch (t: Throwable) {
            Log.w(TAG, "Premium resolve failed for $videoId: ${t.message}")
            null
        }
    }

    private fun pickPremiumCandidates(formats: List<JsonObject>, preferAac: Boolean): List<JsonObject> {
        val high = formats.filter { (it.str("bitrate")?.toIntOrNull() ?: 0) >= 200_000 }
        if (high.isEmpty()) return emptyList()
        return if (preferAac) {
            high.sortedWith(
                compareByDescending<JsonObject> { it.str("itag") == "141" || it.str("mimeType")?.contains("mp4") == true }
                    .thenByDescending { it.str("bitrate")?.toIntOrNull() ?: 0 }
            )
        } else {
            high.sortedWith(
                compareByDescending<JsonObject> { it.str("itag") == "774" }
                    .thenByDescending { it.str("bitrate")?.toIntOrNull() ?: 0 }
            )
        }
    }

    private suspend fun resolveFormatUrl(
        context: Context,
        bundle: PlayerJsBundle,
        fmt: JsonObject,
    ): String? {
        val directUrl = fmt.str("url")
        val baseUrl = if (!directUrl.isNullOrBlank()) {
            directUrl
        } else {
            val cipher = fmt.str("signatureCipher") ?: fmt.str("cipher") ?: return null
            val parts = parseQueryString(cipher)
            val rawUrl = parts["url"] ?: return null
            val s = parts["s"] ?: return null
            val sp = parts["sp"] ?: "sig"
            val sig = evalJsFunction(context, bundle.sigFuncName, s) ?: return null
            val sep = if (rawUrl.contains("?")) "&" else "?"
            "$rawUrl$sep$sp=${URLEncoder.encode(sig, "UTF-8")}"
        }

        // Transform n-parameter if present so YouTube doesn't throttle bandwidth
        val uri = Uri.parse(baseUrl)
        val nVal = uri.getQueryParameter("n")
        if (!nVal.isNullOrBlank() && bundle.nFuncName != null) {
            val newN = evalJsFunction(context, bundle.nFuncName, nVal)
            if (!newN.isNullOrBlank() && newN != nVal) {
                return replaceQueryParam(baseUrl, "n", newN)
            }
        }
        return baseUrl
    }

    private suspend fun ensurePlayerJs(context: Context): PlayerJsBundle? {
        cachedBundle?.let { return it }
        return initLock.withLock {
            cachedBundle?.let { return@withLock it }
            val bundle = withContext(Dispatchers.IO) { fetchAndParseBaseJs() } ?: return@withLock null
            val loaded = loadJsIntoWebView(context.applicationContext, bundle)
            if (!loaded) return@withLock null
            cachedBundle = bundle
            bundle
        }
    }

    private fun fetchAndParseBaseJs(): PlayerJsBundle? {
        val html = httpGet("$MUSIC_ORIGIN/") ?: return null
        val jsPath = Regex("""(/s/player/[A-Za-z0-9_-]+/player_[^"]+?/base\.js)""").find(html)?.groupValues?.get(1)
            ?: Regex("""(/s/player/[^"]+?/base\.js)""").find(html)?.groupValues?.get(1)
            ?: return null
        val js = httpGet("$MUSIC_ORIGIN$jsPath") ?: return null
        val sts = Regex("""signatureTimestamp:(\d+)""").find(js)?.groupValues?.get(1)?.toIntOrNull() ?: return null

        val sigExtracted = extractSigFunction(js) ?: run {
            Log.w(TAG, "Could not locate sig decipher function in $jsPath")
            return null
        }
        val nExtracted = extractNFunction(js)
        Log.i(TAG, "Loaded player JS sts=$sts sig=${sigExtracted.first} n=${nExtracted?.first ?: "none"}")
        return PlayerJsBundle(
            sts = sts,
            sigFuncName = sigExtracted.first,
            sigJs = sigExtracted.second,
            nFuncName = nExtracted?.first,
            nJs = nExtracted?.second,
        )
    }

    private fun extractSigFunction(js: String): Pair<String, String>? {
        val patterns = listOf(
            Regex("""\b[cs]\s*&&\s*[adf]\.set\([^,]+\s*,\s*encodeURIComponent\(([a-zA-Z0-9$]+)\("""),
            Regex("""\b[a-zA-Z0-9]+\s*&&\s*[a-zA-Z0-9]+\.set\([^,]+\s*,\s*encodeURIComponent\(([a-zA-Z0-9$]+)\("""),
            Regex("""\bm=([a-zA-Z0-9$]{2,})\(decodeURIComponent\(h\.s\)\)"""),
            Regex("""\bc&&\(c=([a-zA-Z0-9$]{2,})\(decodeURIComponent\(c\)\)"""),
            Regex("""(?:\b|[^a-zA-Z0-9$])([a-zA-Z0-9$]{2,})\s*=\s*function\(\s*a\s*\)\s*\{\s*a\s*=\s*a\.split\(\s*""\s*\)"""),
        )
        var fnName: String? = null
        for (p in patterns) {
            val m = p.find(js)
            if (m != null) {
                fnName = m.groupValues[1]
                break
            }
        }
        if (fnName == null) return null

        val escaped = Regex.escape(fnName)
        val fnDecl = Regex("""(?:var\s+|function\s+)?$escaped\s*=?\s*function\(([^)]*)\)\{([^}]*)\}""").find(js)
            ?: Regex("""function\s+$escaped\(([^)]*)\)\{([^}]*)\}""").find(js)
            ?: return null
        val params = fnDecl.groupValues[1]
        val body = fnDecl.groupValues[2]

        // Locate helper object referenced inside sig function body (e.g. Xy.ab(a,3))
        val helperName = Regex("""([a-zA-Z0-9$]{2,})\.[a-zA-Z0-9$]{2,}\(""").find(body)?.groupValues?.get(1)
        val helperDecl = if (helperName != null) {
            val hEsc = Regex.escape(helperName)
            Regex("""var\s+$hEsc\s*=\s*\{[\s\S]*?\};""").find(js)?.value.orEmpty()
        } else ""

        val script = "$helperDecl\nfunction __cadenceSig($params){$body}"
        return "__cadenceSig" to script
    }

    private fun extractNFunction(js: String): Pair<String, String>? {
        val m = Regex("""\.get\("n"\)\)&&\(b=([a-zA-Z0-9$]+)(?:\[(\d+)\])?\(b\)""").find(js) ?: return null
        var fnName = m.groupValues[1]
        val idxStr = m.groupValues[2]
        if (idxStr.isNotEmpty()) {
            val arrEsc = Regex.escape(fnName)
            val arrMatch = Regex("""var\s+$arrEsc\s*=\s*\[([^\]]+)\]""").find(js) ?: return null
            val elems = arrMatch.groupValues[1].split(",").map { it.trim() }
            fnName = elems.getOrNull(idxStr.toIntOrNull() ?: 0) ?: return null
        }
        val esc = Regex.escape(fnName)
        val startMatch = Regex("""(?:var\s+$esc\s*=\s*function\([^)]*\)\{|function\s+$esc\([^)]*\)\{)""").find(js)
            ?: return null
        val bodyStart = startMatch.range.last
        var depth = 1
        var i = bodyStart + 1
        while (i < js.length && depth > 0) {
            when (js[i]) {
                '{' -> depth++
                '}' -> depth--
            }
            i++
        }
        if (depth != 0) return null
        val fullDef = js.substring(startMatch.range.first, i)
        val script = "$fullDef\nfunction __cadenceN(a){return $fnName(a);}"
        return "__cadenceN" to script
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun loadJsIntoWebView(appContext: Context, bundle: PlayerJsBundle): Boolean =
        withContext(Dispatchers.Main) {
            try {
                val wv = webView ?: WebView(appContext).apply {
                    settings.javaScriptEnabled = true
                    webView = this
                }
                val combined = buildString {
                    append(bundle.sigJs)
                    if (!bundle.nJs.isNullOrBlank()) {
                        append("\n")
                        append(bundle.nJs)
                    }
                }
                withTimeoutOrNull(3_000L) {
                    suspendCancellableCoroutine { cont ->
                        wv.evaluateJavascript(combined) {
                            if (cont.isActive) cont.resume(true)
                        }
                    }
                } ?: false
            } catch (t: Throwable) {
                Log.w(TAG, "WebView JS load failed: ${t.message}")
                false
            }
        }

    private suspend fun evalJsFunction(context: Context, fnName: String, arg: String): String? =
        jsEvalLock.withLock {
            withContext(Dispatchers.Main) {
                val wv = webView ?: return@withContext null
                val escapedArg = arg
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                withTimeoutOrNull(2_500L) {
                    suspendCancellableCoroutine { cont ->
                        wv.evaluateJavascript("$fnName(\"$escapedArg\")") { raw ->
                            val decoded = raw
                                ?.takeIf { it != "null" && it != "undefined" && it.length >= 2 }
                                ?.removeSurrounding("\"")
                                ?.replace("\\\"", "\"")
                                ?.replace("\\\\", "\\")
                            if (cont.isActive) cont.resume(decoded)
                        }
                    }
                }
            }
        }

    private fun httpGet(url: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", UA)
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }

    private fun probeRange(url: String): Int {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 4_000
            readTimeout = 4_000
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Range", "bytes=1500000-1500001")
        }
        return try {
            conn.responseCode
        } catch (_: Throwable) {
            -1
        } finally {
            conn.disconnect()
        }
    }

    private fun parseQueryString(qs: String): Map<String, String> =
        qs.split("&").mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) null
            else URLDecoder.decode(part.substring(0, eq), "UTF-8") to
                URLDecoder.decode(part.substring(eq + 1), "UTF-8")
        }.toMap()

    private fun replaceQueryParam(url: String, key: String, newValue: String): String {
        val regex = Regex("([?&])$key=[^&]*")
        val encoded = URLEncoder.encode(newValue, "UTF-8")
        return if (regex.containsMatchIn(url)) {
            regex.replaceFirst(url, "$1$key=$encoded")
        } else {
            val sep = if (url.contains("?")) "&" else "?"
            "$url$sep$key=$encoded"
        }
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
