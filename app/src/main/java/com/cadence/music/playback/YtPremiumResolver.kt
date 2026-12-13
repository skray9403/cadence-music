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
    @Volatile private var hasWarmedUp: Boolean = false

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
        val cookie = InnerTube.cookie?.takeIf { it.isNotBlank() } ?: run {
            Log.d(TAG, "Skipping Premium resolve for $videoId: no cookie")
            return null
        }
        if (!InnerTube.isLoggedIn) {
            Log.d(TAG, "Skipping Premium resolve for $videoId: not logged in")
            return null
        }

        return resolveLock.withLock {
            try {
                coroutineScope {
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
                        774 -> 293_000
                        141 -> 259_000
                        251 -> 160_000
                        140 -> 131_000
                        else -> 160_000
                    }
                    val mime = matchedFmt?.str("mimeType") ?: captured.mime
                    val isPremiumItag = captured.itag == 774 || captured.itag == 141 || bitrate >= 200_000
                    val clientLabel = if (isPremiumItag) "WEB_REMIX (Premium)" else "WEB_REMIX"
                    val expiresIn = (meta?.get("streamingData") as? JsonObject)
                        ?.str("expiresInSeconds")?.toLongOrNull() ?: 21_540L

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

        val timeoutMs = if (hasWarmedUp) 7_000L else 12_000L
        Log.i(TAG, "Starting WebView capture for $videoId (timeout=${timeoutMs}ms, preferAac=$preferAac)")

        withContext(Dispatchers.Main) {
            syncCookies(cookie)
            val wv = webView ?: createWebView(appContext).also { webView = it }
            wv.onResume()
            wv.resumeTimers()
            wv.loadUrl("$MUSIC_ORIGIN/watch?v=$videoId")
        }

        val result = withTimeoutOrNull(timeoutMs) { deferred.await() }
        if (result != null) hasWarmedUp = true

        withContext(Dispatchers.Main) {
            activeCapture = null
            runCatching {
                webView?.evaluateJavascript(
                    "document.querySelectorAll('video,audio').forEach(function(e){e.muted=true;e.pause();e.removeAttribute('src');e.load();});",
                    null,
                )
                webView?.stopLoading()
                webView?.loadUrl("about:blank")
                webView?.onPause()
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

    private fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(appContext: Context): WebView {
        return WebView(appContext).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadsImagesAutomatically = false
            settings.blockNetworkImage = true
            settings.userAgentString = UA
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    val host = uri.host.orEmpty()
                    val path = uri.path.orEmpty()

                    if (host.endsWith("googlevideo.com") && path.contains("videoplayback")) {
                        val mime = uri.getQueryParameter("mime").orEmpty()
                        val itag = uri.getQueryParameter("itag")?.toIntOrNull() ?: -1
                        val isAudio = mime.startsWith("audio/") || itag in setOf(774, 141, 251, 140, 250, 249, 139)
                        Log.d(TAG, "WebView videoplayback: itag=$itag mime=$mime")
                        if (isAudio) {
                            val target = activeCapture
                            if (target != null && !target.isCompleted) {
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
                            return emptyResponse()
                        }
                        // Block video streams inside hidden WebView too
                        return emptyResponse()
                    }

                    // Block heavy visual/telemetry assets so player boots in ~1.5s
                    if (host.contains("ytimg.com") ||
                        host.contains("ggpht.com") ||
                        host.contains("googleusercontent.com") ||
                        host.contains("doubleclick.net") ||
                        host.contains("googlesyndication.com") ||
                        path.contains("log_event") ||
                        path.contains("qoe") ||
                        path.contains("ptracking") ||
                        path.endsWith(".css") ||
                        path.endsWith(".woff2") ||
                        path.endsWith(".png") ||
                        path.endsWith(".jpg") ||
                        path.endsWith(".webp") ||
                        path.endsWith(".svg")
                    ) {
                        return emptyResponse()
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
