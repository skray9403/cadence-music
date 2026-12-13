package com.cadence.music.data

import android.content.Context
import com.cadence.music.model.ListeningStatsSnapshot
import com.cadence.music.model.StatRankItem
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.concurrent.TimeUnit

object CadenceExtrasStore {
    private val lock = Any()
    private const val MAX_PINS = 6
    private const val MAX_STAT_EVENTS = 1200

    private fun pinsFile(context: Context): File = File(context.applicationContext.filesDir, "cadence_pins.json")
    private fun statsFile(context: Context): File = File(context.applicationContext.filesDir, "cadence_stats.json")

    fun loadPins(context: Context): List<YtCollection> = synchronized(lock) {
        val file = pinsFile(context)
        if (!file.exists()) return emptyList()
        runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("browseId").takeIf { it.isNotBlank() } ?: continue
                    add(
                        YtCollection(
                            browseId = id,
                            title = o.optString("title"),
                            subtitle = o.optString("subtitle"),
                            artUri = o.optString("artUri").takeIf { it.isNotBlank() },
                            type = o.optString("type", "ALBUM"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun togglePin(context: Context, collection: YtCollection): List<YtCollection> = synchronized(lock) {
        val current = loadPins(context).toMutableList()
        val existingIdx = current.indexOfFirst { it.browseId == collection.browseId }
        if (existingIdx >= 0) {
            current.removeAt(existingIdx)
        } else {
            current.add(0, collection)
            while (current.size > MAX_PINS) current.removeAt(current.lastIndex)
        }
        val arr = JSONArray()
        for (c in current) {
            arr.put(
                JSONObject().apply {
                    put("browseId", c.browseId)
                    put("title", c.title)
                    put("subtitle", c.subtitle)
                    put("artUri", c.artUri.orEmpty())
                    put("type", c.type)
                },
            )
        }
        runCatching {
            val f = pinsFile(context)
            val tmp = File(f.parentFile, "cadence_pins.json.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(f)
        }
        current
    }

    fun recordPlay(context: Context, track: Track): ListeningStatsSnapshot = synchronized(lock) {
        val file = statsFile(context)
        val arr = runCatching {
            if (file.exists()) JSONArray(file.readText()) else JSONArray()
        }.getOrDefault(JSONArray())
        val durMs = track.durationMs.takeIf { it > 15_000L } ?: 180_000L
        arr.put(
            JSONObject().apply {
                put("title", track.title)
                put("artist", track.artist)
                put("album", track.album)
                put("artUri", track.artUri.orEmpty())
                put("durationMs", durMs)
                put("ts", System.currentTimeMillis())
            },
        )
        val trimmed = JSONArray()
        val start = (arr.length() - MAX_STAT_EVENTS).coerceAtLeast(0)
        for (i in start until arr.length()) {
            trimmed.put(arr.get(i))
        }
        runCatching {
            val tmp = File(file.parentFile, "cadence_stats.json.tmp")
            tmp.writeText(trimmed.toString())
            tmp.renameTo(file)
        }
        computeStats(trimmed)
    }

    fun loadStats(context: Context): ListeningStatsSnapshot = synchronized(lock) {
        val file = statsFile(context)
        if (!file.exists()) return ListeningStatsSnapshot()
        val arr = runCatching { JSONArray(file.readText()) }.getOrDefault(JSONArray())
        computeStats(arr)
    }

    private fun computeStats(arr: JSONArray): ListeningStatsSnapshot {
        if (arr.length() == 0) return ListeningStatsSnapshot()
        var totalMs = 0L
        val artistCounts = LinkedHashMap<String, Triple<Int, Long, String?>>()
        val albumCounts = LinkedHashMap<String, Quad>()
        val activeDays = HashSet<Long>()
        val cal = Calendar.getInstance()

        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val artist = o.optString("artist").trim().ifBlank { "Unknown Artist" }
            val rawAlbum = o.optString("album").trim()
            val album = if (rawAlbum.isBlank() || rawAlbum.equals("YouTube Music", ignoreCase = true) || rawAlbum.equals("Unknown Album", ignoreCase = true)) {
                "Single"
            } else rawAlbum
            val artUri = o.optString("artUri").takeIf { it.isNotBlank() }
            val dur = o.optLong("durationMs", 180_000L).coerceAtLeast(10_000L)
            val ts = o.optLong("ts", 0L)
            totalMs += dur
            if (ts > 0L) {
                cal.timeInMillis = ts
                val dayKey = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
                activeDays.add(dayKey)
            }
            val prevA = artistCounts[artist]
            artistCounts[artist] = Triple(
                (prevA?.first ?: 0) + 1,
                (prevA?.second ?: 0L) + dur,
                artUri ?: prevA?.third,
            )
            val albumKey = "$album|$artist"
            val prevAlb = albumCounts[albumKey]
            albumCounts[albumKey] = Quad(
                album = album,
                artist = artist,
                count = (prevAlb?.count ?: 0) + 1,
                totalMs = (prevAlb?.totalMs ?: 0L) + dur,
                artUri = artUri ?: prevAlb?.artUri,
            )
        }

        // Compute consecutive day streak ending today or yesterday
        var streak = 0
        val cursor = Calendar.getInstance()
        for (offset in 0..365) {
            val dayKey = cursor.get(Calendar.YEAR) * 1000L + cursor.get(Calendar.DAY_OF_YEAR)
            if (dayKey in activeDays) {
                streak++
                cursor.add(Calendar.DAY_OF_YEAR, -1)
            } else if (offset == 0) {
                cursor.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }

        val topArtists = artistCounts.entries
            .sortedByDescending { it.value.first }
            .take(5)
            .map { (name, info) ->
                StatRankItem(
                    name = name,
                    subtitle = "${info.first} plays · ${(info.second / 60_000L).coerceAtLeast(1)} min",
                    artUri = info.third,
                    playCount = info.first,
                    totalMs = info.second,
                )
            }

        val topAlbums = albumCounts.values
            .sortedByDescending { it.count }
            .take(5)
            .map { q ->
                StatRankItem(
                    name = q.album,
                    subtitle = "${q.artist} · ${q.count} plays",
                    artUri = q.artUri,
                    playCount = q.count,
                    totalMs = q.totalMs,
                )
            }

        return ListeningStatsSnapshot(
            totalPlays = arr.length(),
            totalMinutes = TimeUnit.MILLISECONDS.toMinutes(totalMs).toInt(),
            streakDays = streak,
            topArtists = topArtists,
            topAlbums = topAlbums,
        )
    }

    private data class Quad(
        val album: String,
        val artist: String,
        val count: Int,
        val totalMs: Long,
        val artUri: String?,
    )
}

object CleanStudioGuard {
    private val junkTokens = listOf(
        "lyric video", "lyrics video", "official video", "reaction",
        "1 hour", "10 hours", "slowed", "reverb", "nightcore", "karaoke",
        "cover by", "full album", "fan made", "jukebox",
    )

    fun isCleanStudioTrack(track: Track): Boolean {
        val lower = "${track.title} ${track.artist}".lowercase()
        if (track.durationMs > 9 * 60_000L) return false
        return junkTokens.none { lower.contains(it) }
    }

    fun filterIfEnabled(tracks: List<Track>, enabled: Boolean): List<Track> {
        if (!enabled) return tracks
        val filtered = tracks.filter(::isCleanStudioTrack)
        return filtered.ifEmpty { tracks }
    }
}

object PlaylistImporter {
    private val titleTagRegex = Regex("""<meta\s+(?:property="og:title"|name="twitter:title")\s+content="([^"]+)"""")
    private val spotifyTrackRegex = Regex("""<meta\s+name="music:song"\s+content="[^"]+"\s*/?>""")
    private val jsonNameArtistRegex = Regex(""""name"\s*:\s*"([^"]{2,90})"[^\}]{0,180}?"byArtist"\s*:\s*\[?\s*\{\s*[^\}]{0,80}?"name"\s*:\s*"([^"]{2,70})"""")
    private val appleTrackRegex = Regex(""""trackName"\s*:\s*"([^"]{2,90})"[^\}]{0,200}?"artistName"\s*:\s*"([^"]{2,70})"""")
    private val ytListRegex = Regex("""[?&]list=([A-Za-z0-9_-]+)""")

    private val imageTagRegex = Regex("""<meta\s+(?:property="og:image"|name="twitter:image")\s+content="([^"]+)"""")

    data class ParsedPlaylist(
        val playlistName: String,
        val ytBrowseId: String? = null,
        val ytVideoId: String? = null,
        val artUri: String? = null,
        val trackQueries: List<String> = emptyList(),
    )

    suspend fun parseUrl(rawUrl: String): ParsedPlaylist? = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        val url = if (trimmed.startsWith("http://")) "https://" + trimmed.removePrefix("http://") else trimmed
        if (!url.startsWith("https://")) return@withContext null

        // Direct YouTube / YouTube Music playlist ID shortcut
        ytListRegex.find(url)?.groupValues?.getOrNull(1)?.let { listId ->
            val browseId = if (listId.startsWith("VL")) listId else "VL$listId"
            return@withContext ParsedPlaylist(playlistName = "YouTube Playlist", ytBrowseId = browseId)
        }

        // Direct YouTube / YouTube Music single video shortcut
        val ytVidRegex = Regex("""(?:[?&]v=|youtu\.be/|/shorts/)([A-Za-z0-9_-]{11})""")
        ytVidRegex.find(url)?.groupValues?.getOrNull(1)?.let { vid ->
            return@withContext ParsedPlaylist(playlistName = "YouTube Track", ytVideoId = vid)
        }

        val html = runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/605.1.15 Safari/605.1.15")
            }
            conn.inputStream.bufferedReader().use { it.readText() }.also { conn.disconnect() }
        }.getOrNull() ?: return@withContext null

        val name = titleTagRegex.find(html)?.groupValues?.getOrNull(1)
            ?.replace("&amp;", "&")
            ?.replace("&#39;", "'")
            ?.replace("&quot;", "\"")
            ?.substringBefore(" - playlist")
            ?.substringBefore(" on Apple Music")
            ?.trim()
            ?: "Imported Playlist"

        val queries = LinkedHashSet<String>()
        val appleSerializedPair = Regex(""""title"\s*:\s*"([^"]{1,110})"[^\]]{0,320}?"artistName"\s*:\s*"([^"]{1,80})"""")
        val appleSubtitlePair = Regex(""""title"\s*:\s*"([^"]{1,110})"[^\]]{0,260}?"subtitleLinks"\s*:\s*\[\s*\{\s*"title"\s*:\s*"([^"]{1,80})"""")
        for (regex in listOf(appleSerializedPair, appleSubtitlePair, jsonNameArtistRegex, appleTrackRegex)) {
            for (m in regex.findAll(html)) {
                val t = m.groupValues[1].replace("\\u0026", "&").replace("\\\"", "\"").trim()
                val a = m.groupValues[2].replace("\\u0026", "&").replace("\\\"", "\"").trim()
                if (t.isNotBlank() && a.isNotBlank() && !t.equals(name, ignoreCase = true)) {
                    queries.add("$t $a")
                }
                if (queries.size >= 150) break
            }
            if (queries.size >= 15) break
        }
        val artUri = imageTagRegex.find(html)?.groupValues?.getOrNull(1)
            ?.replace("{w}", "1200")?.replace("{h}", "1200")?.replace("{f}", "jpg")
        val finalQueries = if (queries.isNotEmpty()) {
            queries.toList()
        } else if (name.isNotBlank() && !name.equals("Imported Playlist", ignoreCase = true)) {
            listOf(name)
        } else emptyList()
        ParsedPlaylist(playlistName = name, artUri = artUri, trackQueries = finalQueries)
    }
}
