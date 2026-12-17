package com.cadence.music.catalog

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

@Immutable
data class SpotifySyncedPlaylist(
    val id: String,
    val name: String,
    val owner: String? = null,
    val imageUrl: String? = null,
)

@Immutable
data class SpotifySyncedTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Int = 0,
    val imageUrl: String? = null,
)

@Immutable
data class SpotifySyncUiState(
    val isConnected: Boolean = false,
    val isLoading: Boolean = false,
    val playlists: List<SpotifySyncedPlaylist> = emptyList(),
    val error: String? = null,
)

/**
 * Syncs a user's Spotify playlists and Liked Songs using the web-player `sp_dc` session
 * (ported from Laya's `SpotifyToken` + `AndroidSpotifyHarvest` + `SpotifyLibrary`).
 * Audio playback resolves each track through Cadence's active audio sources (Qobuz / Tidal / JioSaavn / YT Music).
 */
object SpotifySyncManager {
    const val LIKED_ID = "liked"
    private const val LIKED_COVER = "https://misc.scdn.co/liked-songs/liked-songs-640.png"
    private const val GQL_URL = "https://api-partner.spotify.com/pathfinder/v2/query"
    private const val BRIDGE_NAME = "CadenceSpotifyTokenBridge"
    private const val HARVEST_TIMEOUT_MS = 20_000L
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/122.0.0.0 Safari/537.36"
    private const val TAG = "SpotifySync"

    private const val HASH_LIBRARY = "83c39c86ce0bd2f045ba068154ef1bf7a75483951fa1c7f1bf28a77b9540f38c"
    private const val HASH_PLAYLIST = "9d10e82a075b6d371a5a8161fc8b1b802ca55971d52bb79d127a0251a432c57e"
    private const val HASH_LIKED = "087278b20b743578a6262c2b0b4bcd20d879c503cc359a2285baf083ef944240"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val harvestMutex = Mutex()
    private val clientTokenLock = Any()

    @Volatile private var appContext: Context? = null
    @Volatile private var spdcCookie: String = ""
    @Volatile private var cachedBearer: String? = null
    @Volatile private var bearerExpiresAtMs: Long = 0L
    @Volatile private var cachedClientId: String? = null
    @Volatile private var cachedClientToken: String? = null
    @Volatile private var clientTokenExpiresAtMs: Long = 0L

    private val _state = MutableStateFlow(SpotifySyncUiState())
    val state: StateFlow<SpotifySyncUiState> = _state.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun updateCookie(cookie: String) {
        val trimmed = cookie.trim()
        if (trimmed != spdcCookie) {
            spdcCookie = trimmed
            invalidateTokens()
        }
        if (trimmed.isBlank()) {
            _state.value = SpotifySyncUiState(isConnected = false)
        } else if (!_state.value.isConnected) {
            _state.value = _state.value.copy(isConnected = true, error = null)
        }
    }

    fun invalidateTokens() {
        cachedBearer = null
        bearerExpiresAtMs = 0L
        cachedClientId = null
        cachedClientToken = null
        clientTokenExpiresAtMs = 0L
    }

    suspend fun syncPlaylists(): List<SpotifySyncedPlaylist> {
        if (spdcCookie.isBlank()) {
            _state.value = SpotifySyncUiState(isConnected = false)
            return emptyList()
        }
        _state.value = _state.value.copy(isConnected = true, isLoading = true, error = null)
        return runCatching {
            withContext(Dispatchers.IO) {
                val headers = authHeaders()
                val collected = mutableListOf<SpotifySyncedPlaylist>()
                var offset = 0
                while (true) {
                    val vars = buildJsonObject {
                        putJsonArray("filters") { add("Playlists") }
                        put("order", null as String?)
                        put("textFilter", "")
                        putJsonArray("features") {
                            add("LIKED_SONGS")
                            add("YOUR_EPISODES_V2")
                            add("PRERELEASES")
                            add("PRERELEASES_V2")
                            add("EVENTS")
                        }
                        put("limit", 50)
                        put("offset", offset)
                        put("flatten", true)
                        put("folderUri", null as String?)
                        put("includeFoldersWhenFlattening", true)
                    }
                    val root = gql("libraryV3", HASH_LIBRARY, vars, headers)
                    val (items, total, rawCount) = parsePlaylistPage(root)
                    collected += items
                    offset += rawCount
                    if (rawCount == 0 || offset >= total) break
                }
                val withLiked = listOf(
                    SpotifySyncedPlaylist(
                        id = LIKED_ID,
                        name = "Liked Songs",
                        owner = "Spotify",
                        imageUrl = LIKED_COVER,
                    ),
                ) + collected
                _state.value = SpotifySyncUiState(
                    isConnected = true,
                    isLoading = false,
                    playlists = withLiked,
                    error = null,
                )
                withLiked
            }
        }.getOrElse { err ->
            Log.w(TAG, "Spotify playlist sync failed: ${err.message}")
            _state.value = _state.value.copy(
                isLoading = false,
                error = err.message ?: "Spotify sync failed",
            )
            _state.value.playlists
        }
    }

    suspend fun fetchPlaylistTracks(playlistId: String): List<SpotifySyncedTrack> = withContext(Dispatchers.IO) {
        val headers = authHeaders()
        val collected = mutableListOf<SpotifySyncedTrack>()
        var offset = 0
        while (true) {
            val (items, total, rawCount) = if (playlistId == LIKED_ID) {
                val vars = buildJsonObject {
                    put("offset", offset)
                    put("limit", 100)
                }
                parseLikedPage(gql("fetchLibraryTracks", HASH_LIKED, vars, headers))
            } else {
                val vars = buildJsonObject {
                    put("uri", "spotify:playlist:$playlistId")
                    put("offset", offset)
                    put("limit", 100)
                    put("enableWatchFeedEntrypoint", false)
                    put("includeEpisodeContentRatingsV2", false)
                }
                parseTrackPage(gql("fetchPlaylist", HASH_PLAYLIST, vars, headers))
            }
            collected += items
            offset += rawCount
            if (rawCount == 0 || offset >= total || collected.size >= 500) break
        }
        collected
    }

    private suspend fun authHeaders(): Map<String, String> {
        val bearer = getAccessToken() ?: throw IllegalStateException("Spotify session expired. Reconnect in Settings.")
        val clientTok = getClientToken()
        return buildMap {
            put("Authorization", "Bearer $bearer")
            put("Accept", "application/json")
            put("app-platform", "WebPlayer")
            put("Origin", "https://open.spotify.com")
            put("Referer", "https://open.spotify.com/")
            put("User-Agent", USER_AGENT)
            clientTok?.let { put("Client-Token", it) }
        }
    }

    private suspend fun getAccessToken(): String? {
        val cookie = spdcCookie
        if (cookie.isBlank()) return null
        val now = System.currentTimeMillis()
        cachedBearer?.let { if (now < bearerExpiresAtMs - 30_000L) return it }

        return harvestMutex.withLock {
            val stillNow = System.currentTimeMillis()
            cachedBearer?.let { if (stillNow < bearerExpiresAtMs - 30_000L) return@withLock it }
            val ctx = appContext ?: return@withLock null
            val harvested = withContext(Dispatchers.Main) { harvestViaWebView(ctx, cookie) } ?: return@withLock null
            cachedBearer = harvested.token
            bearerExpiresAtMs = harvested.expiresAtMs
            harvested.clientId?.let { cachedClientId = it }
            harvested.token
        }
    }

    private data class HarvestedToken(val token: String, val expiresAtMs: Long, val clientId: String?)

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun harvestViaWebView(context: Context, cookie: String): HarvestedToken? {
        val deferred = CompletableDeferred<HarvestedToken?>()
        val cm = CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setCookie("https://open.spotify.com/", "sp_dc=$cookie; Domain=.spotify.com; Path=/; Secure")
            setCookie("https://accounts.spotify.com/", "sp_dc=$cookie; Domain=.spotify.com; Path=/; Secure")
            flush()
        }
        runCatching { WebStorage.getInstance().deleteAllData() }

        var webView: WebView? = null
        return try {
            webView = WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.userAgentString = USER_AGENT
                cm.setAcceptThirdPartyCookies(this, true)
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onTokenPayload(payload: String?) {
                            if (deferred.isCompleted) return
                            parseHarvest(payload)?.let(deferred::complete)
                        }
                    },
                    BRIDGE_NAME,
                )
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        view.evaluateJavascript(HOOK_SCRIPT, null)
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        super.onPageFinished(view, url)
                        view.evaluateJavascript(HOOK_SCRIPT, null)
                    }
                }
                loadUrl("https://open.spotify.com/")
            }
            withTimeoutOrNull(HARVEST_TIMEOUT_MS) { deferred.await() }
        } catch (e: Exception) {
            Log.w(TAG, "WebView token harvest error: ${e.message}")
            null
        } finally {
            runCatching {
                webView?.removeJavascriptInterface(BRIDGE_NAME)
                webView?.stopLoading()
                webView?.destroy()
            }
        }
    }

    private fun parseHarvest(payload: String?): HarvestedToken? {
        if (payload.isNullOrBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(payload).jsonObject
            val token = root["accessToken"]?.jsonPrimitive?.contentOrNull
            val anonymous = root["isAnonymous"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
            if (token.isNullOrBlank() || anonymous) return null
            val exp = root["accessTokenExpirationTimestampMs"]?.jsonPrimitive?.contentOrNull
                ?.toLongOrNull()?.takeIf { it > System.currentTimeMillis() }
                ?: (System.currentTimeMillis() + 3_600_000L)
            HarvestedToken(token, exp, root["clientId"]?.jsonPrimitive?.contentOrNull)
        }.getOrNull()
    }

    private fun getClientToken(): String? = synchronized(clientTokenLock) {
        val now = System.currentTimeMillis()
        cachedClientToken?.let { if (now < clientTokenExpiresAtMs - 30_000L) return@synchronized it }
        val clientId = cachedClientId ?: return@synchronized null
        val payload = buildJsonObject {
            putJsonObject("client_data") {
                put("client_version", "1.2.52.442.g2b741664")
                put("client_id", clientId)
                putJsonObject("js_sdk_data") {
                    put("device_brand", "unknown")
                    put("device_model", "unknown")
                    put("os", "android")
                    put("os_version", Build.VERSION.RELEASE.orEmpty())
                    put("device_id", UUID.randomUUID().toString())
                    put("device_type", "smartphone")
                }
            }
        }
        val body = runCatching {
            val conn = (URL("https://clienttoken.spotify.com/v1/clienttoken").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else null
            } finally {
                conn.disconnect()
            }
        }.getOrNull() ?: return@synchronized null

        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return@synchronized null
        val granted = root["granted_token"]?.jsonObject ?: return@synchronized null
        val tok = granted["token"]?.jsonPrimitive?.contentOrNull ?: return@synchronized null
        val validSec = granted["expires_after_seconds"]?.jsonPrimitive?.intOrNull ?: 3600
        cachedClientToken = tok
        clientTokenExpiresAtMs = now + validSec * 1000L
        tok
    }

    private fun gql(operation: String, hash: String, variables: JsonObject, headers: Map<String, String>): JsonObject {
        val body = buildJsonObject {
            put("variables", variables)
            put("operationName", operation)
            putJsonObject("extensions") {
                putJsonObject("persistedQuery") {
                    put("version", 1)
                    put("sha256Hash", hash)
                }
            }
        }.toString()

        val conn = (URL(GQL_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        val text = try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                if (code == 401) invalidateTokens()
                throw IllegalStateException("Spotify $operation failed (HTTP $code)")
            }
            resp
        } finally {
            conn.disconnect()
        }
        val root = json.parseToJsonElement(text).jsonObject
        val errMsg = root.arr("errors")?.firstOrNull()?.jsonObject?.str("message")
        if (!errMsg.isNullOrBlank()) throw IllegalStateException(errMsg)
        return root
    }

    private fun parsePlaylistPage(root: JsonObject): Triple<List<SpotifySyncedPlaylist>, Int, Int> {
        val library = root.obj("data")?.obj("me")?.obj("libraryV3")
            ?: throw IllegalStateException("Spotify library response was empty")
        val rawItems = library.arr("items").orEmpty()
        val items = rawItems.mapNotNull { el ->
            val wrapper = el.jsonObject.obj("item") ?: return@mapNotNull null
            val data = wrapper.obj("data") ?: return@mapNotNull null
            val uri = (wrapper.str("_uri") ?: data.str("uri"))?.takeIf { it.startsWith("spotify:playlist:") }
                ?: return@mapNotNull null
            val name = data.str("name").orEmpty()
            if (name.isBlank()) return@mapNotNull null
            SpotifySyncedPlaylist(
                id = uri.substringAfterLast(":"),
                name = name,
                owner = data.obj("ownerV2")?.obj("data")?.str("name"),
                imageUrl = largestSource(data.obj("images")),
            )
        }
        return Triple(items, library.int("totalCount") ?: rawItems.size, rawItems.size)
    }

    private fun parseTrackPage(root: JsonObject): Triple<List<SpotifySyncedTrack>, Int, Int> {
        val content = root.obj("data")?.obj("playlistV2")?.obj("content")
            ?: throw IllegalStateException("Spotify playlist response was empty")
        val rawItems = content.arr("items").orEmpty()
        val items = rawItems.mapNotNull { el ->
            val data = el.jsonObject.obj("itemV2")?.obj("data") ?: return@mapNotNull null
            val title = data.str("name").orEmpty()
            if (title.isBlank()) return@mapNotNull null
            val uri = data.str("uri") ?: data.str("_uri") ?: return@mapNotNull null
            val artist = data.obj("artists")?.arr("items").orEmpty().mapNotNull { a ->
                a.jsonObject.obj("profile")?.str("name")?.takeIf { it.isNotBlank() }
            }.joinToString(", ")
            val album = data.obj("albumOfTrack")
            SpotifySyncedTrack(
                id = uri.substringAfterLast(":"),
                title = title,
                artist = artist,
                album = album?.str("name"),
                durationMs = data.obj("duration")?.int("totalMilliseconds") ?: 0,
                imageUrl = album?.obj("coverArt")?.arr("sources")?.lastUrl(),
            )
        }
        return Triple(items, content.int("totalCount") ?: rawItems.size, rawItems.size)
    }

    private fun parseLikedPage(root: JsonObject): Triple<List<SpotifySyncedTrack>, Int, Int> {
        val tracks = root.obj("data")?.obj("me")?.obj("library")?.obj("tracks")
            ?: throw IllegalStateException("Spotify liked songs response was empty")
        val rawItems = tracks.arr("items").orEmpty()
        val items = rawItems.mapNotNull { el ->
            val wrapper = el.jsonObject.obj("track") ?: return@mapNotNull null
            val data = wrapper.obj("data") ?: return@mapNotNull null
            val title = data.str("name").orEmpty()
            if (title.isBlank()) return@mapNotNull null
            val uri = wrapper.str("_uri") ?: data.str("uri") ?: return@mapNotNull null
            val album = data.obj("albumOfTrack")
            SpotifySyncedTrack(
                id = uri.substringAfterLast(":"),
                title = title,
                artist = data.obj("artists")?.arr("items").orEmpty().mapNotNull { a ->
                    a.jsonObject.obj("profile")?.str("name")?.takeIf { it.isNotBlank() }
                }.joinToString(", "),
                album = album?.str("name"),
                durationMs = (data.obj("trackDuration") ?: data.obj("duration"))?.int("totalMilliseconds") ?: 0,
                imageUrl = album?.obj("coverArt")?.arr("sources")?.lastUrl(),
            )
        }
        return Triple(items, tracks.int("totalCount") ?: rawItems.size, rawItems.size)
    }

    private fun largestSource(images: JsonObject?): String? {
        val sources = images?.arr("items")?.firstOrNull()?.jsonObject?.arr("sources") ?: return null
        return sources.mapNotNull { it as? JsonObject }
            .maxByOrNull { it.int("width") ?: 0 }
            ?.str("url")
            ?: sources.lastUrl()
    }

    private fun JsonArray.lastUrl(): String? =
        mapNotNull { (it as? JsonObject)?.str("url")?.takeIf(String::isNotBlank) }.lastOrNull()

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

    private val HOOK_SCRIPT = """
        (function () {
          if (window.__cadenceSpTokenHook) return;
          window.__cadenceSpTokenHook = true;
          var report = function (body) {
            try { $BRIDGE_NAME.onTokenPayload(body); } catch (e) {}
          };
          var isToken = function (u) {
            try { return String(u).indexOf('/api/token') !== -1; } catch (e) { return false; }
          };
          var origFetch = window.fetch;
          if (origFetch) {
            window.fetch = function () {
              var input = arguments[0];
              var url = (input && input.url) ? input.url : input;
              var result = origFetch.apply(this, arguments);
              if (isToken(url)) {
                try {
                  result.then(function (res) {
                    res.clone().text().then(report).catch(function () {});
                  }).catch(function () {});
                } catch (e) {}
              }
              return result;
            };
          }
          var origOpen = XMLHttpRequest.prototype.open;
          XMLHttpRequest.prototype.open = function (method, url) {
            this.__cadenceSpUrl = url;
            return origOpen.apply(this, arguments);
          };
          var origSend = XMLHttpRequest.prototype.send;
          XMLHttpRequest.prototype.send = function () {
            var xhr = this;
            try {
              xhr.addEventListener('load', function () {
                if (isToken(xhr.__cadenceSpUrl)) {
                  try { report(xhr.responseText); } catch (e) {}
                }
              });
            } catch (e) {}
            return origSend.apply(this, arguments);
          };
        })();
    """.trimIndent()
}
