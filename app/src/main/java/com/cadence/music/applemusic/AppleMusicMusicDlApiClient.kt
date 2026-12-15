package com.cadence.music.applemusic

import com.druware.musickit.MusicPlaylist
import com.druware.musickit.MusicSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.time.Duration.Companion.milliseconds
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

data class AppleMusicCookieAccount(
    val storefront: String,
    val subscriptionActive: Boolean?,
)

/**
 * Native Apple Music API client using the same two credentials as musicdl:
 * Apple's current web-bundle Bearer token plus the user's media-user-token
 * cookie. It does not ask for a developer key and does not run a server.
 */
class AppleMusicMusicDlApiClient(
    private val webTokenProvider: AppleMusicWebTokenProvider,
) {
    suspend fun getAccount(userToken: String): AppleMusicCookieAccount {
        val body = getJson(
            "/v1/me/account",
            userToken,
            mapOf("meta" to "subscription"),
        )
        val subscription = body["meta"]?.jsonObject?.get("subscription")?.jsonObject
        val storefront = subscription?.get("storefront")?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() } ?: "us"
        val active = subscription?.get("active")?.jsonPrimitive?.booleanOrNull
        return AppleMusicCookieAccount(storefront, active)
    }

    suspend fun searchCatalogSongs(
        userToken: String,
        storefront: String,
        query: String,
        limit: Int,
    ): List<MusicSong> {
        require(query.isNotBlank())
        val body = getJson(
            "/v1/catalog/$storefront/search",
            userToken,
            mapOf("term" to query, "types" to "songs", "limit" to limit.coerceIn(1, 25).toString()),
        )
        val data = body["results"]?.jsonObject
            ?.get("songs")?.jsonObject?.get("data")?.jsonArray
        return data?.mapNotNull { parseSong(it, isLibrary = false) }.orEmpty()
    }

    suspend fun searchLibrarySongs(
        userToken: String,
        query: String,
        limit: Int,
    ): List<MusicSong> {
        require(query.isNotBlank())
        val body = getJson(
            "/v1/me/library/search",
            userToken,
            mapOf("term" to query, "types" to "library-songs", "limit" to limit.coerceIn(1, 25).toString()),
        )
        val results = body["results"]?.jsonObject
        val data = results?.get("library-songs")?.jsonObject?.get("data")?.jsonArray
            ?: results?.get("songs")?.jsonObject?.get("data")?.jsonArray
        return data?.mapNotNull { parseSong(it, isLibrary = true) }.orEmpty()
    }

    suspend fun getLibraryPlaylists(userToken: String): List<MusicPlaylist> =
        getPaged(userToken, "/v1/me/library/playlists", "load your library playlists") { page ->
            page["data"]?.jsonArray?.mapNotNull(::parsePlaylist).orEmpty()
        }.flatten()

    suspend fun getLibraryPlaylistTracks(userToken: String, playlistId: String): List<MusicSong> {
        require(playlistId.isNotBlank())
        val path = "/v1/me/library/playlists/${encodePath(playlistId)}/tracks"
        return getPaged(userToken, path, "load that playlist's tracks") { page ->
            page["data"]?.jsonArray?.mapNotNull { parseSong(it, isLibrary = true) }.orEmpty()
        }.flatten()
    }

    suspend fun getRecommendedSongs(userToken: String, limit: Int = 20): List<MusicSong> {
        val out = mutableListOf<MusicSong>()
        val seen = HashSet<String>()
        fun addSong(song: MusicSong?) {
            if (song == null || song.title.isBlank()) return
            val key = "${song.title.lowercase().trim()}|${song.artistName.lowercase().trim()}"
            if (seen.add(key)) out += song
        }
        runCatching {
            val recent = getJson("/v1/me/recent/played/tracks", userToken, mapOf("limit" to limit.coerceIn(1, 30).toString()))
            recent["data"]?.jsonArray?.forEach { elem -> addSong(parseSong(elem, isLibrary = false)) }
        }
        if (out.size < limit) {
            runCatching {
                val recs = getJson("/v1/me/recommendations", userToken, mapOf("limit" to "10"))
                recs["data"]?.jsonArray?.forEach { group ->
                    val contents = group.jsonObject["relationships"]?.jsonObject
                        ?.get("contents")?.jsonObject
                        ?.get("data")?.jsonArray ?: return@forEach
                    contents.forEach { item ->
                        if (out.size >= limit) return@forEach
                        val obj = item as? JsonObject ?: return@forEach
                        val type = obj["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        if (type == "songs" || type == "library-songs") {
                            addSong(parseSong(obj, isLibrary = type.startsWith("library-")))
                        } else if (type == "albums" || type == "playlists") {
                            val href = obj["href"]?.jsonPrimitive?.contentOrNull
                            if (!href.isNullOrBlank() && out.size < limit) {
                                runCatching {
                                    val detail = getJson("$href/tracks", userToken, mapOf("limit" to "4"))
                                    detail["data"]?.jsonArray?.forEach { t ->
                                        if (out.size < limit) addSong(parseSong(t, isLibrary = false))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return out.take(limit)
    }

    private suspend fun <T> getPaged(
        userToken: String,
        initialPath: String,
        operation: String,
        parsePage: (JsonObject) -> List<T>,
    ): List<List<T>> {
        val pages = mutableListOf<List<T>>()
        var path = initialPath
        var parameters: Map<String, String>? = mapOf("limit" to "100")
        repeat(MAX_PAGES) {
            val page = getJson(path, userToken, parameters)
            pages += parsePage(page)
            val next = page["next"]?.jsonPrimitive?.contentOrNull
            if (next.isNullOrBlank()) return pages
            path = normalizeNext(next)
            parameters = null
        }
        throw IllegalStateException("Apple Music returned too many pages while trying to $operation.")
    }

    private suspend fun getJson(
        path: String,
        userToken: String,
        parameters: Map<String, String>? = null,
    ): JsonObject = withContext(Dispatchers.IO) {
        val developerToken = webTokenProvider.getToken().token
        val url = buildUrl(path, parameters)
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "*/*")
            connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            connection.setRequestProperty("Authorization", "Bearer $developerToken")
            connection.setRequestProperty("Cookie", "media-user-token=$userToken")
            connection.setRequestProperty("Origin", MUSIC_HOME)
            connection.setRequestProperty("Referer", "$MUSIC_HOME/")
            connection.setRequestProperty("User-Agent", USER_AGENT)

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            check(status in 200..299) {
                val reason = runCatching {
                    val error = Json.parseToJsonElement(text).jsonObject["errors"]?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("detail")?.jsonPrimitive?.contentOrNull
                    error?.take(180) ?: "HTTP $status"
                }.getOrDefault("HTTP $status")
                "Apple Music request failed: $reason"
            }
            Json.parseToJsonElement(text).jsonObject
        } finally {
            connection.disconnect()
        }
    }

    private fun buildUrl(path: String, parameters: Map<String, String>?): String {
        val base = if (path.startsWith("https://")) {
            val uri = URI(path)
            require(uri.host == API_HOST) { "Apple Music pagination pointed outside its API host." }
            path
        } else {
            "$API_BASE$path"
        }
        if (parameters.isNullOrEmpty()) return base
        val query = parameters.entries.joinToString("&") { (key, value) ->
            "${encodeQuery(key)}=${encodeQuery(value)}"
        }
        return base + (if (base.contains("?")) "&" else "?") + query
    }

    private fun normalizeNext(next: String): String {
        if (next.startsWith("https://")) {
            val uri = URI(next)
            require(uri.host == API_HOST) { "Apple Music pagination pointed outside its API host." }
            return next
        }
        return if (next.startsWith("/")) next else "/$next"
    }

    private fun parseSong(element: JsonElement, isLibrary: Boolean): MusicSong? {
        val item = element as? JsonObject ?: return null
        val attrs = item["attributes"] as? JsonObject ?: JsonObject(emptyMap())
        val params = (attrs["playParams"] ?: item["playParams"]) as? JsonObject ?: JsonObject(emptyMap())
        val id = item["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val itemIsLibrary = isLibrary || params["isLibrary"]?.jsonPrimitive?.booleanOrNull == true ||
            item["type"]?.jsonPrimitive?.contentOrNull?.startsWith("library-") == true ||
            id.startsWith("i.")
        val catalogId = params["catalogId"]?.jsonPrimitive?.contentOrNull
            ?: if (itemIsLibrary) null else id
        val libraryId = if (itemIsLibrary) id else params["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("i.") }
        val artwork = (attrs["artwork"] as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull
        val durationMs = attrs["durationInMillis"]?.jsonPrimitive?.longOrNull
        return MusicSong(
            id = id,
            title = attrs["name"]?.jsonPrimitive?.contentOrNull
                ?: attrs["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            artistName = attrs["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            albumName = attrs["albumName"]?.jsonPrimitive?.contentOrNull,
            duration = durationMs?.milliseconds,
            catalogId = catalogId,
            libraryId = libraryId,
            artworkUrlTemplate = artwork,
        )
    }

    private fun parsePlaylist(element: JsonElement): MusicPlaylist? {
        val item = element as? JsonObject ?: return null
        val attrs = item["attributes"] as? JsonObject ?: JsonObject(emptyMap())
        val id = item["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val trackCount = attrs["trackCount"]?.jsonPrimitive?.intOrNull
        return MusicPlaylist(
            id = id,
            name = attrs["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            trackCount = trackCount,
            isLibrary = true,
        )
    }

    private fun encodeQuery(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun encodePath(value: String): String = encodeQuery(value)

    private companion object {
        const val MUSIC_HOME = "https://music.apple.com"
        const val API_BASE = "https://amp-api.music.apple.com"
        const val API_HOST = "amp-api.music.apple.com"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 25_000
        const val MAX_PAGES = 100
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36"
    }
}
