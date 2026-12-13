package com.cadence.music.playback

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.enes.innertube.InnerTube
import com.enes.innertube.models.StreamInfo
import com.enes.innertube.models.YouTubeClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Unlocks authenticated YouTube Music Premium streams (itag 774 ~293 kbps Opus,
 * itag 141 ~259 kbps AAC) using an off-screen WebView loaded with the user's
 * music.youtube.com session cookies. YouTube Music's own player handles
 * signatureCipher, n-parameter, and BotGuard PO tokens natively; we intercept
 * the resulting googlevideo.com/videoplayback audio request and hand the exact
 * signed URL to ExoPlayer. Falls back cleanly to null on any timeout or error.
 */
object YtPremiumResolver {
    private const val TAG = "YtPremiumResolver"
    private const val MUSIC_ORIGIN = "https://music.youtube.com"
    private val UA = YouTubeClient.WEB_REMIX.userAgent

    private data class CapturedStream(
        val url: String,
        val itag: Int,
        val mime: String,
    )

    private val resolveLock = Mutex()
    @Volatile private var webView: WebView? = null
    @Volatile private var activeCapture: CompletableDeferred<CapturedStream?>? = null
    @Volatile private var activePreferAac: Boolean = false
    @Volatile private var cookiesSyncedHash: Int = 0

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
        val cookie = InnerTube.cookie?.takeIf { it.isNotBlank() } ?: return null
        if (!InnerTube.isLoggedIn) return null

        return resolveLock.withLock {
            try {
                coroutineScope {
                    // Fetch WEB_REMIX player metadata in parallel for exact bitrate & loudnessDb
                    val metaJob = async(Dispatchers.IO) {
                        runCatching { InnerTube.webMusicPlayer(videoId, null) }.getOrNull()
                    }
                    val preferAac = preferAacOnBluetooth && isBluetoothA2dpActive(context)
                    val captured = captureViaWebView(context.applicationContext, videoId, cookie, preferAac)
                    val meta = metaJob.await()

                    val formats = (meta?.get("streamingData") as? JsonObject)
                        ?.get("adaptiveFormats")
                        ?.let { it as? JsonArray }
                        .orEmpty()
                        .mapNotNull { it as? JsonObject }
                        .filter { it.str("mimeType")?.startsWith("audio/") == true }

                    val loudnessDb = meta?.let { m ->
                        formats.firstOrNull()?.let { f -> InnerTube.loudnessOf(m, f) }
                    }
                    if (loudnessDb != null) loudnessCache[videoId] = loudnessDb

                    if (captured == null) {
                        Log.w(TAG, "WebView capture timed out for $videoId; falling back")
                        return@coroutineScope null
                    }

                    val matchedFmt = formats.firstOrNull { it.str("itag")?.toIntOrNull() == captured.itag }
                    val bitrate = matchedFmt?.str("bitrate")?.toIntOrNull() ?: when (captured.itag) {
                        774 -> 256_000
                        141 -> 256_000
                        251 -> 160_000
                        140 -> 128_000
                        else -> 160_000
                    }
                    val mime = matchedFmt?.str("mimeType") ?: captured.mime
                    val isPremiumItag = captured.itag == 774 || captured.itag == 141 || bitrate >= 200_000
                    val clientLabel = if (isPremiumItag) "WEB_REMIX (Premium)" else "WEB_REMIX"
                    val expiresIn = (meta?.get("streamingData") as? JsonObject)
                        ?.str("expiresInSeconds")?.toLongOrNull() ?: 21_540L

                    // Strip range= parameter so ExoPlayer controls byte-range seeking cleanly
                    val cleanUrl = stripQueryParam(captured.url, "range")
                    Log.i(TAG, "Captured $videoId itag=${captured.itag} (${bitrate / 1000}kbps, $mime, loudness=$loudnessDb)")
                    StreamInfo(
                        url = cleanUrl,
                        mimeType = mime,
                        bitrate = bitrate,
                        userAgent = UA,
                        clientName = clientLabel,
                        expiresAtMs = System.currentTimeMillis() + (expiresIn - 120).coerceAtLeast(60) * 1000L,
                        loudnessDb = loudnessDb,
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Premium WebView resolve failed for $videoId: ${t.message}")
                null
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun captureViaWebView(
        appContext: Context,
        videoId: String,
        cookie: String,
        preferAac: Boolean,
    ): CapturedStream? {
        val deferred = CompletableDeferred<CapturedStream?>()
        activeCapture = deferred
        activePreferAac = preferAac

        withContext(Dispatchers.Main) {
            syncCookies(cookie)
            val wv = webView ?: createWebView(appContext).also { webView = it }
            wv.loadUrl("$MUSIC_ORIGIN/watch?v=$videoId")
        }

        val result = withTimeoutOrNull(7_500L) { deferred.await() }

        withContext(Dispatchers.Main) {
            activeCapture = null
            runCatching {
                webView?.stopLoading()
                webView?.loadUrl("about:blank")
            }
        }
        return result
    }

    private fun syncCookies(cookieHeader: String) {
        val hash = cookieHeader.hashCode()
        if (hash == cookiesSyncedHash) return
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cookieHeader.split(";").forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.contains("=")) {
                cm.setCookie(MUSIC_ORIGIN, "$trimmed; Domain=.youtube.com; Path=/; Secure")
                cm.setCookie("https://www.youtube.com", "$trimmed; Domain=.youtube.com; Path=/; Secure")
            }
        }
        cm.flush()
        cookiesSyncedHash = hash
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(appContext: Context): WebView {
        return WebView(appContext).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.userAgentString = UA
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    val host = uri.host ?: return null
                    if (host.endsWith("googlevideo.com") && uri.path == "/videoplayback") {
                        val mime = uri.getQueryParameter("mime").orEmpty()
                        val itag = uri.getQueryParameter("itag")?.toIntOrNull() ?: -1
                        val isAudio = mime.startsWith("audio/") || itag in setOf(774, 141, 251, 140, 250, 249)
                        if (isAudio) {
                            val target = activeCapture
                            if (target != null && !target.isCompleted) {
                                // Prefer Premium itags (774 / 141), or accept 251/140 if that's what player picked
                                val isPreferred = itag == 774 || itag == 141 || itag == 251 || itag == 140
                                if (isPreferred) {
                                    target.complete(
                                        CapturedStream(
                                            url = uri.toString(),
                                            itag = itag,
                                            mime = mime.ifBlank { if (itag == 141 || itag == 140) "audio/mp4" else "audio/webm" },
                                        )
                                    )
                                }
                            }
                            // Cancel media download inside WebView so ExoPlayer handles streaming
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }
                    }
                    // Block heavy images/videos inside hidden WebView to speed up player boot
                    val path = uri.path.orEmpty()
                    if (host.contains("ytimg.com") || host.contains("ggpht.com") || host.contains("googleusercontent.com") ||
                        path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".webp")
                    ) {
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                    return null
                }
            }
        }
    }

    private fun stripQueryParam(url: String, key: String): String {
        val uri = Uri.parse(url)
        if (uri.getQueryParameter(key) == null) return url
        val builder = uri.buildUpon().clearQuery()
        for (name in uri.queryParameterNames) {
            if (name != key) {
                uri.getQueryParameters(name).forEach { v ->
                    builder.appendQueryParameter(name, v)
                }
            }
        }
        return builder.build().toString()
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
