package com.cadence.music.playback

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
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
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

object YtPremiumResolver {
    private const val TAG = "YtPremiumResolver"
    private const val MUSIC_ORIGIN = "https://music.youtube.com"
    private val UA = YouTubeClient.WEB_REMIX.userAgent
    private val NONCE_REGEX = Regex("""nonce="([^"]+)"""")

    private data class CapturedStream(
        val url: String,
        val itag: Int,
        val mime: String,
    )

    private data class HookMeta(
        val videoId: String,
        val itag: Int,
        val bitrate: Int,
        val mime: String,
        val loudnessDb: Float?,
        val expiresInSec: Long,
    )

    private val resolveLock = Mutex()
    @Volatile private var webView: WebView? = null
    @Volatile private var activeCapture: CompletableDeferred<CapturedStream?>? = null
    @Volatile private var fallbackCapture: CapturedStream? = null
    private data class NoPremiumHint(val videoId: String, val title: String, val author: String)
    @Volatile private var lastNoPremiumHint: NoPremiumHint? = null
    private val atvCounterpartCache = ConcurrentHashMap<String, String>()
    @Volatile private var activePreferAac: Boolean = false
    @Volatile private var activeTargetVideoId: String? = null
    @Volatile private var activeCookie: String = ""
    @Volatile private var cookiesSyncedHash: Int = 0
    @Volatile private var hasWarmedUp: Boolean = false
    @Volatile private var spaBooted: Boolean = false
    @Volatile private var lastHookMeta: HookMeta? = null
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val idleReleaseRunnable = Runnable { release() }
    private const val IDLE_DESTROY_MS = 5 * 60_000L

    val loudnessCache = ConcurrentHashMap<String, Float>()
    private val resolvedCache = ConcurrentHashMap<String, StreamInfo>()

    suspend fun warmUp(context: Context) {
        val cookie = InnerTube.cookie?.takeIf { it.isNotBlank() } ?: return
        if (!InnerTube.isLoggedIn || webView != null) return
        resolveLock.withLock {
            if (webView != null) return@withLock
            withContext(Dispatchers.Main) {
                runCatching {
                    syncCookies(cookie)
                    webView = createWebView(context.applicationContext)
                    Log.i(TAG, "Pre-warmed WebView for instant Premium capture")
                }
            }
        }
    }

    suspend fun prefetch(
        context: Context,
        videoId: String,
        preferAacOnBluetooth: Boolean,
    ) {
        if (!InnerTube.isLoggedIn || InnerTube.cookie.isNullOrBlank()) return
        val preferAac = preferAacOnBluetooth && isBluetoothA2dpActive(context)
        val cacheKey = "$videoId:$preferAac"
        if (resolvedCache[cacheKey]?.let { it.expiresAtMs > System.currentTimeMillis() } == true) return
        resolve(context, videoId, preferAacOnBluetooth)
    }

    fun release() {
        mainHandler.removeCallbacks(idleReleaseRunnable)
        mainHandler.post {
            activeCapture = null
            fallbackCapture = null
            hasWarmedUp = false
            spaBooted = false
            runCatching {
                webView?.stopLoading()
                webView?.loadUrl("about:blank")
                webView?.onPause()
                webView?.pauseTimers()
                webView?.destroy()
            }
            webView = null
            Log.i(TAG, "Released idle WebView renderer")
        }
    }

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

        val preferAac = preferAacOnBluetooth && isBluetoothA2dpActive(context)
        val cacheKey = "$videoId:$preferAac"
        val now = System.currentTimeMillis()
        resolvedCache[cacheKey]?.takeIf { it.expiresAtMs > now }?.let { return it }

        return resolveLock.withLock {
            resolvedCache[cacheKey]?.takeIf { it.expiresAtMs > System.currentTimeMillis() }?.let { return@withLock it }
            try {
                coroutineScope {
                    val mappedAtv = atvCounterpartCache[videoId]
                    var targetId = mappedAtv ?: videoId
                    lastHookMeta = null
                    lastNoPremiumHint = null
                    var captured = captureViaWebView(context.applicationContext, targetId, cookie, preferAac)
                    var hookMeta = lastHookMeta

                    // If the original video is UGC/OMV without itag 774/141, auto-upgrade to Official Audio (ATV)
                    val noPremium = lastNoPremiumHint
                    val gotPremium = captured != null && (captured.itag == 774 || captured.itag == 141)
                    if (!gotPremium && noPremium != null && targetId == videoId && noPremium.title.isNotBlank()) {
                        val atvId = InnerTube.findOfficialAudioVideoId(noPremium.title, noPremium.author, videoId)
                        if (atvId != null) {
                            atvCounterpartCache[videoId] = atvId
                            targetId = atvId
                            Log.i(TAG, "Upgrading non-Premium $videoId -> Official Audio ATV $atvId (\"${noPremium.title}\")")
                            lastHookMeta = null
                            lastNoPremiumHint = null
                            val upgraded = captureViaWebView(context.applicationContext, atvId, cookie, preferAac)
                            if (upgraded != null) {
                                captured = upgraded
                                hookMeta = lastHookMeta
                            }
                        }
                    }

                    if (captured == null) {
                        Log.w(TAG, "WebView capture returned no Premium stream for $videoId; falling back")
                        return@coroutineScope null
                    }

                    val loudnessDb = hookMeta?.loudnessDb
                    if (loudnessDb != null) loudnessCache[videoId] = loudnessDb

                    val bitrate = hookMeta?.takeIf { it.itag == captured.itag && it.bitrate > 0 }?.bitrate ?: when (captured.itag) {
                        774 -> 293_000
                        141 -> 259_000
                        251 -> 160_000
                        140 -> 131_000
                        else -> 160_000
                    }
                    val mime = hookMeta?.takeIf { it.itag == captured.itag && it.mime.isNotBlank() }?.mime ?: captured.mime
                    val isPremiumItag = captured.itag == 774 || captured.itag == 141 || bitrate >= 200_000
                    val clientLabel = if (isPremiumItag) "WEB_REMIX (Premium)" else "WEB_REMIX"
                    val expiresIn = hookMeta?.expiresInSec?.takeIf { it > 120L } ?: 21_540L

                    val cleanUrl = stripQueryParams(captured.url, setOf("range", "ump", "srfvp", "rbuf", "rn"))
                    val hasSignedUmp = Uri.parse(cleanUrl).getQueryParameter("ump") != null
                    if (hasSignedUmp && !probeValidAudioStream(cleanUrl)) {
                        Log.w(TAG, "Captured URL for $videoId has signed UMP and failed header check; falling back")
                        return@coroutineScope null
                    }
                    Log.i(TAG, "Captured $videoId itag=${captured.itag} (${bitrate / 1000}kbps, $mime, loudness=$loudnessDb)")
                    StreamInfo(
                        url = cleanUrl,
                        mimeType = mime,
                        bitrate = bitrate,
                        userAgent = UA,
                        clientName = clientLabel,
                        expiresAtMs = System.currentTimeMillis() + (expiresIn - 120).coerceAtLeast(60) * 1000L,
                        loudnessDb = loudnessDb,
                    ).also { info ->
                        if (resolvedCache.size > 64) {
                            val cutoff = System.currentTimeMillis()
                            resolvedCache.entries.removeIf { it.value.expiresAtMs <= cutoff }
                            if (resolvedCache.size > 64) resolvedCache.clear()
                        }
                        resolvedCache[cacheKey] = info
                        if (targetId != videoId) resolvedCache["$targetId:$preferAac"] = info
                    }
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
        activeTargetVideoId = videoId
        lastHookMeta = null
        lastNoPremiumHint = null
        activeCapture = deferred
        fallbackCapture = null
        activePreferAac = preferAac
        activeCookie = cookie

        val timeoutMs = if (hasWarmedUp) 8_000L else 12_000L
        Log.i(TAG, "Starting WebView capture for $videoId (spaBooted=$spaBooted, timeout=${timeoutMs}ms, preferAac=$preferAac)")

        mainHandler.removeCallbacks(idleReleaseRunnable)
        val fastPathSignal = CompletableDeferred<Boolean>()
        withContext(Dispatchers.Main) {
            syncCookies(cookie)
            val wv = webView ?: createWebView(appContext).also { webView = it }
            wv.onResume()
            wv.resumeTimers()
            if (spaBooted) {
                val js = """
                    (function(){
                      window.__cadencePreferAac = ${if (preferAac) "true" else "false"};
                      var p = document.getElementById('movie_player');
                      if (!p) {
                        var ym = document.querySelector('ytmusic-player');
                        p = ym && (ym.playerApi_ || ym.playerApi && ym.playerApi());
                      }
                      if (p && typeof p.loadVideoById === 'function') {
                        p.loadVideoById('$videoId');
                        return 'OK';
                      }
                      return 'NO_PLAYER';
                    })();
                """.trimIndent()
                wv.evaluateJavascript(js) { res ->
                    val ok = res?.contains("OK") == true
                    if (!ok) {
                        wv.loadUrl("$MUSIC_ORIGIN/watch?v=$videoId")
                    }
                    fastPathSignal.complete(ok)
                }
            } else {
                wv.loadUrl("$MUSIC_ORIGIN/watch?v=$videoId")
                fastPathSignal.complete(false)
            }
        }

        val usedLoadVideo = withTimeoutOrNull(500L) { fastPathSignal.await() } == true
        val result = if (usedLoadVideo) {
            withTimeoutOrNull(2_500L) { deferred.await() } ?: run {
                if (lastNoPremiumHint != null) {
                    null
                } else {
                    Log.d(TAG, "loadVideoById fallback to full watch load for $videoId")
                    withContext(Dispatchers.Main) {
                        webView?.loadUrl("$MUSIC_ORIGIN/watch?v=$videoId")
                    }
                    withTimeoutOrNull(timeoutMs) { deferred.await() }
                }
            }
        } else {
            withTimeoutOrNull(timeoutMs) { deferred.await() }
        } ?: if (lastNoPremiumHint != null) null else fallbackCapture

        if (result != null || lastNoPremiumHint != null) {
            hasWarmedUp = true
            spaBooted = true
        }

        withContext(Dispatchers.Main) {
            activeCapture = null
            activeTargetVideoId = null
            fallbackCapture = null
            runCatching {
                webView?.evaluateJavascript(
                    "(function(){var p=document.getElementById('movie_player');if(p&&p.stopVideo)p.stopVideo();document.querySelectorAll('video,audio').forEach(function(e){e.muted=true;e.pause();});})();",
                    null,
                )
                // Freeze WebView timers & rendering immediately (0% idle CPU) while keeping base.js warm in V8
                webView?.onPause()
                webView?.pauseTimers()
            }
            mainHandler.postDelayed(idleReleaseRunnable, IDLE_DESTROY_MS)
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

    private fun buildPlayerHookScript(preferAac: Boolean, nonce: String?): String {
        val nonceAttr = if (!nonce.isNullOrBlank()) """ nonce="$nonce"""" else ""
        val js = """
            (function(){
              window.__cadencePreferAac = ${if (preferAac) "true" else "false"};
              function filterPlayerJson(text) {
                try {
                  var d = JSON.parse(text);
                  var fmts = d && d.streamingData && d.streamingData.adaptiveFormats;
                  if (!Array.isArray(fmts)) return text;
                  var audios = fmts.filter(function(f){ return f && f.mimeType && f.mimeType.indexOf('audio/') === 0; });
                  var want = window.__cadencePreferAac ? [141, 774] : [774, 141];
                  var best = null;
                  for (var i = 0; i < want.length; i++) {
                    for (var j = 0; j < audios.length; j++) {
                      if (Number(audios[j].itag) === want[i]) { best = audios[j]; break; }
                    }
                    if (best) break;
                  }
                  if (best) {
                    var videos = fmts.filter(function(f){ return !(f && f.mimeType && f.mimeType.indexOf('audio/') === 0); });
                    d.streamingData.adaptiveFormats = videos.concat([best]);
                    if (d.streamingData.serverAbrStreamingUrl) delete d.streamingData.serverAbrStreamingUrl;
                    var loud = (d.playerConfig && d.playerConfig.audioConfig && typeof d.playerConfig.audioConfig.loudnessDb === 'number') ? d.playerConfig.audioConfig.loudnessDb : NaN;
                    var exp = Number(d.streamingData.expiresInSeconds || 21540);
                    var vdId = (d.videoDetails && d.videoDetails.videoId) ? String(d.videoDetails.videoId) : '';
                    if (window.CadenceNative && window.CadenceNative.onMeta) {
                      window.CadenceNative.onMeta(vdId, Number(best.itag || 0), Number(best.bitrate || 0), String(best.mimeType || ''), isNaN(loud) ? -999.0 : loud, exp);
                    }
                    console.log('[CadenceHook] forced itag=' + best.itag + ' bitrate=' + best.bitrate + ' mime=' + best.mimeType);
                    return JSON.stringify(d);
                  } else {
                    var itags = audios.map(function(a){ return a.itag; }).join(',');
                    var vd = d.videoDetails || {};
                    console.log('[CadenceHook] no 774/141 in adaptiveFormats: [' + itags + '] title=' + (vd.title || ''));
                    if (window.CadenceNative && window.CadenceNative.onNoPremium) {
                      window.CadenceNative.onNoPremium(String(vd.videoId || ''), String(vd.title || ''), String(vd.author || ''));
                    }
                  }
                } catch(e) {
                  console.log('[CadenceHook] parse err: ' + e);
                }
                return text;
              }
              var origFetch = window.fetch;
              if (origFetch) {
                window.fetch = function(input, init) {
                  var u = typeof input === 'string' ? input : (input && input.url ? input.url : '');
                  return origFetch.apply(this, arguments).then(function(resp) {
                    if (u.indexOf('/youtubei/v1/player') !== -1) {
                      return resp.clone().text().then(function(txt) {
                        var patched = filterPlayerJson(txt);
                        return new Response(patched, { status: resp.status, statusText: resp.statusText, headers: resp.headers });
                      }).catch(function(){ return resp; });
                    }
                    return resp;
                  });
                };
              }
              var origOpen = XMLHttpRequest.prototype.open;
              XMLHttpRequest.prototype.open = function(method, url) {
                this.__cadenceUrl = String(url || '');
                return origOpen.apply(this, arguments);
              };
              var descText = Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, 'responseText');
              if (descText && descText.get) {
                Object.defineProperty(XMLHttpRequest.prototype, 'responseText', {
                  configurable: true,
                  get: function() {
                    var raw = descText.get.call(this);
                    if (this.__cadenceUrl && this.__cadenceUrl.indexOf('/youtubei/v1/player') !== -1 && typeof raw === 'string') {
                      if (!this.__cadencePatched) this.__cadencePatched = filterPlayerJson(raw);
                      return this.__cadencePatched;
                    }
                    return raw;
                  }
                });
              }
              var descResp = Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, 'response');
              if (descResp && descResp.get) {
                Object.defineProperty(XMLHttpRequest.prototype, 'response', {
                  configurable: true,
                  get: function() {
                    var raw = descResp.get.call(this);
                    if (this.__cadenceUrl && this.__cadenceUrl.indexOf('/youtubei/v1/player') !== -1 && typeof raw === 'string') {
                      if (!this.__cadencePatched) this.__cadencePatched = filterPlayerJson(raw);
                      return this.__cadencePatched;
                    }
                    return raw;
                  }
                });
              }
            })();
        """.trimIndent()
        return "<script$nonceAttr>$js</script>"
    }

    private fun fetchPatchedWatchHtml(url: String): WebResourceResponse? {
        return runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                if (activeCookie.isNotBlank()) setRequestProperty("Cookie", activeCookie)
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return null
            }
            val html = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val nonce = NONCE_REGEX.find(html)?.groupValues?.getOrNull(1)
            val hook = buildPlayerHookScript(activePreferAac, nonce)
            val patched = if (html.contains("<head>")) {
                html.replaceFirst("<head>", "<head>$hook")
            } else {
                "$hook$html"
            }
            Log.d(TAG, "Injected Premium player hook into watch HTML (preferAac=$activePreferAac, len=${patched.length})")
            WebResourceResponse(
                "text/html",
                "UTF-8",
                200,
                "OK",
                mapOf("Cache-Control" to "no-store"),
                ByteArrayInputStream(patched.toByteArray(Charsets.UTF_8)),
            )
        }.onFailure {
            Log.w(TAG, "Watch HTML hook injection failed: ${it.message}")
        }.getOrNull()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(appContext: Context): WebView {
        return WebView(appContext).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadsImagesAutomatically = false
            settings.blockNetworkImage = true
            settings.userAgentString = UA
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            addJavascriptInterface(object {
                @JavascriptInterface
                fun onMeta(videoId: String, itag: Int, bitrate: Int, mime: String, loudnessDb: Double, expiresInSec: Long) {
                    val expected = activeTargetVideoId
                    if (expected != null && videoId.isNotBlank() && videoId != expected) return
                    lastHookMeta = HookMeta(
                        videoId = videoId.ifBlank { expected.orEmpty() },
                        itag = itag,
                        bitrate = bitrate,
                        mime = mime,
                        loudnessDb = if (loudnessDb > -900.0) loudnessDb.toFloat() else null,
                        expiresInSec = expiresInSec,
                    )
                }

                @JavascriptInterface
                fun onNoPremium(videoId: String, title: String, author: String) {
                    val expected = activeTargetVideoId
                    if (expected != null && videoId.isNotBlank() && videoId != expected) return
                    lastNoPremiumHint = NoPremiumHint(videoId, title, author)
                    activeCapture?.takeIf { !it.isCompleted }?.complete(null)
                }
            }, "CadenceNative")
            measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, 1080, 1920)
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    val msg = consoleMessage?.message().orEmpty()
                    if (msg.contains("[CadenceHook]")) {
                        Log.i(TAG, msg)
                    }
                    return true
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    val host = uri.host.orEmpty()
                    val path = uri.path.orEmpty()

                    if (request.isForMainFrame && host == "music.youtube.com" && path == "/watch") {
                        fetchPatchedWatchHtml(uri.toString())?.let { return it }
                    }

                    if (host.endsWith("googlevideo.com") && path.contains("videoplayback")) {
                        val mime = uri.getQueryParameter("mime").orEmpty()
                        val itag = uri.getQueryParameter("itag")?.toIntOrNull() ?: -1
                        val isAudio = mime.startsWith("audio/") || itag in setOf(774, 141, 251, 140, 250, 249, 139)
                        Log.d(TAG, "WebView videoplayback: itag=$itag mime=$mime")
                        if (isAudio) {
                            val captured = CapturedStream(
                                url = uri.toString(),
                                itag = itag,
                                mime = mime.ifBlank { if (itag == 141 || itag == 140) "audio/mp4" else "audio/webm" },
                            )
                            val target = activeCapture
                            val expectedId = activeTargetVideoId
                            val metaMatches = expectedId == null || lastHookMeta?.videoId == expectedId
                            if (target != null && !target.isCompleted && metaMatches) {
                                if (itag == 774 || itag == 141) {
                                    target.complete(captured)
                                } else if (itag == 251 || itag == 140) {
                                    if (fallbackCapture == null) fallbackCapture = captured
                                }
                            }
                            return emptyResponse()
                        }
                        return emptyResponse()
                    }

                    // Block heavy visual/telemetry assets so player boots quickly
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

    private fun stripQueryParams(url: String, keys: Set<String>): String {
        val uri = Uri.parse(url)
        val signedParams = uri.getQueryParameter("sparams")
            ?.split(",")
            ?.map { it.trim() }
            ?.toSet()
            .orEmpty()
        val removable = keys - signedParams
        if (removable.none { uri.getQueryParameter(it) != null }) return url
        val builder = uri.buildUpon().clearQuery()
        for (name in uri.queryParameterNames) {
            if (name !in removable) {
                uri.getQueryParameters(name).forEach { v ->
                    builder.appendQueryParameter(name, v)
                }
            }
        }
        return builder.build().toString()
    }

    private fun probeValidAudioStream(url: String): Boolean = runCatching {
        val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 3_000
            readTimeout = 3_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Range", "bytes=0-15")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) return@runCatching false
            val hdr = ByteArray(16)
            val n = conn.inputStream.use { it.read(hdr) }
            if (n < 8) return@runCatching false
            val isWebm = hdr[0] == 0x1A.toByte() && hdr[1] == 0x45.toByte() &&
                hdr[2] == 0xDF.toByte() && hdr[3] == 0xA3.toByte()
            val isMp4 = hdr[4] == 'f'.code.toByte() && hdr[5] == 't'.code.toByte() &&
                hdr[6] == 'y'.code.toByte() && hdr[7] == 'p'.code.toByte()
            isWebm || isMp4
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(false)

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
