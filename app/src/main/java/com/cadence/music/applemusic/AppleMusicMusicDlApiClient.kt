package com.cadence.music.applemusic

import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.model.YtCollectionDetail
import com.cadence.music.model.YtShelf
import com.druware.musickit.MusicPlaylist
import com.druware.musickit.artworkUrl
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

data class AppleCatalogSearchResult(
    val artists: List<YtCollection> = emptyList(),
    val albums: List<YtCollection> = emptyList(),
    val playlists: List<YtCollection> = emptyList(),
    val songs: List<MusicSong> = emptyList(),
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

    suspend fun searchCatalogAll(
        userToken: String,
        storefront: String,
        query: String,
        limit: Int = 12,
    ): AppleCatalogSearchResult {
        require(query.isNotBlank())
        val body = getJson(
            "/v1/catalog/$storefront/search",
            userToken,
            mapOf(
                "term" to query,
                "types" to "artists,albums,playlists,songs",
                "limit" to limit.coerceIn(1, 25).toString(),
            ),
        )
        val results = body["results"]?.jsonObject ?: return AppleCatalogSearchResult()
        val artists = results["artists"]?.jsonObject?.get("data")?.jsonArray
            ?.mapNotNull { parseCatalogCollection(it, "ARTIST") }.orEmpty()
        val albums = results["albums"]?.jsonObject?.get("data")?.jsonArray
            ?.mapNotNull { parseCatalogCollection(it, "ALBUM") }.orEmpty()
        val playlists = results["playlists"]?.jsonObject?.get("data")?.jsonArray
            ?.mapNotNull { parseCatalogCollection(it, "PLAYLIST") }.orEmpty()
        val songs = results["songs"]?.jsonObject?.get("data")?.jsonArray
            ?.mapNotNull { parseSong(it, isLibrary = false) }.orEmpty()
        return AppleCatalogSearchResult(
            artists = artists,
            albums = albums,
            playlists = playlists,
            songs = songs,
        )
    }

    suspend fun getHomeShelves(
        userToken: String,
        storefront: String,
        toTrack: (MusicSong) -> Track,
    ): List<YtShelf> {
        val shelves = mutableListOf<YtShelf>()
        // 1. Personal Apple Music recommendation shelves (Top Picks, Made for You, Stations, Recently Played, etc.)
        runCatching {
            val recs = getJson("/v1/me/recommendations", userToken, mapOf("limit" to "12"))
            recs["data"]?.jsonArray?.forEach { groupElem ->
                val group = groupElem as? JsonObject ?: return@forEach
                val attrs = group["attributes"] as? JsonObject
                val title = (attrs?.get("title") as? JsonObject)
                    ?.get("stringForDisplay")?.jsonPrimitive?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?: attrs?.get("reason")?.let { (it as? JsonObject)?.get("stringForDisplay")?.jsonPrimitive?.contentOrNull }
                    ?: return@forEach
                val contents = group["relationships"]?.jsonObject
                    ?.get("contents")?.jsonObject
                    ?.get("data")?.jsonArray ?: return@forEach
                val cols = contents.mapNotNull { itemElem ->
                    val obj = itemElem as? JsonObject ?: return@mapNotNull null
                    val type = obj["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    when (type) {
                        "albums", "library-albums" -> parseCatalogCollection(obj, "ALBUM")
                        "playlists", "library-playlists" -> parseCatalogCollection(obj, "PLAYLIST")
                        "artists" -> parseCatalogCollection(obj, "ARTIST")
                        else -> null
                    }
                }
                if (cols.isNotEmpty()) {
                    shelves += YtShelf(title = title, collections = cols)
                }
            }
        }
        // 2. Apple Music Storefront Charts (Top Playlists, Top Albums, Top Songs)
        runCatching {
            val charts = getJson(
                "/v1/catalog/$storefront/charts",
                userToken,
                mapOf("types" to "playlists,albums,songs", "limit" to "12"),
            )
            val results = charts["results"]?.jsonObject
            val topPlaylists = results?.get("playlists")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("data")?.jsonArray?.mapNotNull { parseCatalogCollection(it, "PLAYLIST") }.orEmpty()
            if (topPlaylists.isNotEmpty()) {
                shelves += YtShelf(title = "Top Playlists", collections = topPlaylists)
            }
            val topAlbums = results?.get("albums")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("data")?.jsonArray?.mapNotNull { parseCatalogCollection(it, "ALBUM") }.orEmpty()
            if (topAlbums.isNotEmpty()) {
                shelves += YtShelf(title = "Top Albums", collections = topAlbums)
            }
            val topSongs = results?.get("songs")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("data")?.jsonArray?.mapNotNull { parseSong(it, isLibrary = false) }
                ?.map(toTrack).orEmpty()
            if (topSongs.isNotEmpty()) {
                shelves += YtShelf(title = "Top Songs", tracks = topSongs)
            }
        }
        // 3. New Music editorial playlists
        runCatching {
            val newJson = getJson(
                "/v1/catalog/$storefront/search",
                userToken,
                mapOf("term" to "New Music Daily", "types" to "playlists", "limit" to "10"),
            )
            val newPlaylists = newJson["results"]?.jsonObject?.get("playlists")?.jsonObject
                ?.get("data")?.jsonArray?.mapNotNull { parseCatalogCollection(it, "PLAYLIST") }.orEmpty()
            if (newPlaylists.isNotEmpty()) {
                shelves += YtShelf(title = "New", collections = newPlaylists)
            }
        }
        // 4. Apple Music Radio / curated stations playlists
        runCatching {
            val radioJson = getJson(
                "/v1/catalog/$storefront/search",
                userToken,
                mapOf("term" to "Apple Music Radio", "types" to "playlists", "limit" to "10"),
            )
            val radioPlaylists = radioJson["results"]?.jsonObject?.get("playlists")?.jsonObject
                ?.get("data")?.jsonArray?.mapNotNull { parseCatalogCollection(it, "PLAYLIST") }.orEmpty()
            if (radioPlaylists.isNotEmpty()) {
                shelves += YtShelf(title = "Radio", collections = radioPlaylists)
            }
        }
        return shelves
    }

    suspend fun getCatalogCollectionDetail(
        userToken: String,
        storefront: String,
        browseId: String,
        fallbackCard: YtCollection?,
        toTrack: (MusicSong) -> Track,
    ): YtCollectionDetail {
        val (kind, id) = when {
            browseId.startsWith("APPLE_CAT_ALB:") -> "ALBUM" to browseId.removePrefix("APPLE_CAT_ALB:")
            browseId.startsWith("APPLE_CAT_ART:") -> "ARTIST" to browseId.removePrefix("APPLE_CAT_ART:")
            else -> "PLAYLIST" to browseId.removePrefix("APPLE_CAT_PL:")
        }
        return when (kind) {
            "ALBUM" -> {
                val json = getJson(
                    "/v1/catalog/$storefront/albums/${encodePath(id)}",
                    userToken,
                    mapOf("include" to "tracks", "extend" to "editorialArtwork,editorialVideo"),
                )
                val item = json["data"]?.jsonArray?.firstOrNull() as? JsonObject
                val attrs = item?.get("attributes") as? JsonObject
                val title = attrs?.get("name")?.jsonPrimitive?.contentOrNull ?: fallbackCard?.title ?: "Album"
                val subtitle = attrs?.get("artistName")?.jsonPrimitive?.contentOrNull ?: fallbackCard?.subtitle ?: "Apple Music"
                val art = (attrs?.get("artwork") as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull
                    ?.replace("{w}", "900")?.replace("{h}", "900") ?: fallbackCard?.artUri
                val editorialHero = extractEditorialHeroArt(attrs)
                val motionUrl = extractMotionPosterUrl(attrs)
                val tracks = item?.get("relationships")?.jsonObject?.get("tracks")?.jsonObject
                    ?.get("data")?.jsonArray?.mapNotNull { parseSong(it, isLibrary = false) }
                    ?.map(toTrack).orEmpty()
                YtCollectionDetail(
                    browseId = browseId,
                    title = title,
                    subtitle = subtitle,
                    meta = "${tracks.size} songs · Apple Music",
                    artUri = art,
                    upgradedArtUri = editorialHero,
                    motionPosterUrl = motionUrl,
                    type = "ALBUM",
                    tracks = tracks,
                )
            }
            "ARTIST" -> {
                val json = getJson("/v1/catalog/$storefront/artists/${encodePath(id)}", userToken, mapOf("include" to "albums", "views" to "top-songs"))
                val item = json["data"]?.jsonArray?.firstOrNull() as? JsonObject
                val attrs = item?.get("attributes") as? JsonObject
                val title = attrs?.get("name")?.jsonPrimitive?.contentOrNull ?: fallbackCard?.title ?: "Artist"
                val art = (attrs?.get("artwork") as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull
                    ?.replace("{w}", "900")?.replace("{h}", "900") ?: fallbackCard?.artUri
                val topSongs = item?.get("views")?.jsonObject?.get("top-songs")?.jsonObject
                    ?.get("data")?.jsonArray?.mapNotNull { parseSong(it, isLibrary = false) }
                    ?.map(toTrack).orEmpty()
                val albums = item?.get("relationships")?.jsonObject?.get("albums")?.jsonObject
                    ?.get("data")?.jsonArray?.mapNotNull { parseCatalogCollection(it, "ALBUM") }.orEmpty()
                YtCollectionDetail(
                    browseId = browseId,
                    title = title,
                    subtitle = "Artist · Apple Music",
                    meta = "${topSongs.size} top songs",
                    artUri = art,
                    type = "ARTIST",
                    tracks = topSongs,
                    albums = albums,
                )
            }
            else -> {
                val json = getJson(
                    "/v1/catalog/$storefront/playlists/${encodePath(id)}",
                    userToken,
                    mapOf("include" to "tracks", "extend" to "editorialArtwork,editorialVideo"),
                )
                val item = json["data"]?.jsonArray?.firstOrNull() as? JsonObject
                val attrs = item?.get("attributes") as? JsonObject
                val title = attrs?.get("name")?.jsonPrimitive?.contentOrNull ?: fallbackCard?.title ?: "Playlist"
                val subtitle = attrs?.get("curatorName")?.jsonPrimitive?.contentOrNull ?: fallbackCard?.subtitle ?: "Apple Music"
                val art = (attrs?.get("artwork") as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull
                    ?.replace("{w}", "900")?.replace("{h}", "900") ?: fallbackCard?.artUri
                val editorialHero = extractEditorialHeroArt(attrs)
                val motionUrl = extractMotionPosterUrl(attrs)
                val tracks = item?.get("relationships")?.jsonObject?.get("tracks")?.jsonObject
                    ?.get("data")?.jsonArray?.mapNotNull { parseSong(it, isLibrary = false) }
                    ?.map(toTrack).orEmpty()
                YtCollectionDetail(
                    browseId = browseId,
                    title = title,
                    subtitle = subtitle,
                    meta = "${tracks.size} songs · Apple Music",
                    artUri = art,
                    upgradedArtUri = editorialHero,
                    motionPosterUrl = motionUrl,
                    type = "PLAYLIST",
                    tracks = tracks,
                )
            }
        }
    }

    private fun extractEditorialHeroArt(attrs: JsonObject?): String? {
        val editorial = attrs?.get("editorialArtwork") as? JsonObject ?: return null
        val keys = listOf(
            "staticDetailTall",
        )
        for (key in keys) {
            val obj = editorial[key] as? JsonObject ?: continue
            val raw = obj["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
            return raw
                .replace("{w}", "1080")
                .replace("{h}", "1440")
                .replace("{f}", "jpg")
        }
        return null
    }

    private fun extractMotionPosterUrl(attrs: JsonObject?): String? {
        val editorialVideo = attrs?.get("editorialVideo") as? JsonObject ?: return null
        val keys = listOf("motionDetailTall", "motionDetailSquare", "motionSquareVideo1x1")
        for (key in keys) {
            val obj = editorialVideo[key] as? JsonObject ?: continue
            val video = obj["video"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") }
            if (video != null) return video
        }
        return null
    }

    private fun parseCatalogCollection(element: JsonElement, kind: String): YtCollection? {
        val item = element as? JsonObject ?: return null
        val id = item["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val attrs = item["attributes"] as? JsonObject ?: JsonObject(emptyMap())
        val title = attrs["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val subtitle = when (kind) {
            "ARTIST" -> "Artist"
            "ALBUM" -> attrs["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "Album" }
            else -> attrs["curatorName"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "Apple Music" }
        }
        val art = (attrs["artwork"] as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull
            ?.replace("{w}", "600")?.replace("{h}", "600")
        val prefix = when (kind) {
            "ARTIST" -> "APPLE_CAT_ART:"
            "ALBUM" -> "APPLE_CAT_ALB:"
            else -> "APPLE_CAT_PL:"
        }
        return YtCollection(
            browseId = "$prefix$id",
            title = title,
            subtitle = subtitle,
            artUri = art,
            type = kind,
        )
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
        val artwork = (attrs["artwork"] as? JsonObject)?.get("url")?.jsonPrimitive?.contentOrNull
        return MusicPlaylist(
            id = id,
            name = attrs["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            trackCount = trackCount,
            isLibrary = true,
            artworkUrlTemplate = artwork,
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
