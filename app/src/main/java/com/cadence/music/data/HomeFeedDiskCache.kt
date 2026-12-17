package com.cadence.music.data

import android.content.Context
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.model.YtShelf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Lightweight stale-while-revalidate disk cache for Home & Albums feeds so
 * cold launches render immediately (<100ms) instead of a blank screen.
 */
object HomeFeedDiskCache {
    private const val FILE_NAME = "cadence_home_feed_cache_v1.json"

    data class Snapshot(
        val shelves: List<YtShelf>,
        val tracks: List<Track>,
        val collections: List<YtCollection>,
    )

    fun load(context: Context): Snapshot? = runCatching {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        if (!file.exists() || file.length() <= 2L) return null
        val root = JSONObject(file.readText())
        val shelvesArr = root.optJSONArray("shelves") ?: JSONArray()
        val tracksArr = root.optJSONArray("tracks") ?: JSONArray()
        val colsArr = root.optJSONArray("collections") ?: JSONArray()

        val shelves = buildList {
            for (i in 0 until shelvesArr.length()) {
                val obj = shelvesArr.optJSONObject(i) ?: continue
                val tArr = obj.optJSONArray("tracks") ?: JSONArray()
                val cArr = obj.optJSONArray("collections") ?: JSONArray()
                add(
                    YtShelf(
                        title = obj.optString("title", "Recommended"),
                        tracks = decodeTracks(tArr),
                        collections = decodeCollections(cArr),
                    )
                )
            }
        }
        val tracks = decodeTracks(tracksArr)
        val collections = decodeCollections(colsArr)
        if (shelves.isEmpty() && tracks.isEmpty() && collections.isEmpty()) null
        else Snapshot(shelves = shelves, tracks = tracks, collections = collections)
    }.getOrNull()

    fun save(
        context: Context,
        shelves: List<YtShelf>,
        tracks: List<Track>,
        collections: List<YtCollection>,
    ) {
        if (shelves.isEmpty() && tracks.isEmpty() && collections.isEmpty()) return
        runCatching {
            val root = JSONObject().apply {
                put("savedAt", System.currentTimeMillis())
                put(
                    "shelves",
                    JSONArray().apply {
                        shelves.take(10).forEach { sh ->
                            put(
                                JSONObject().apply {
                                    put("title", sh.title)
                                    put("tracks", encodeTracks(sh.tracks.take(18)))
                                    put("collections", encodeCollections(sh.collections.take(14)))
                                }
                            )
                        }
                    }
                )
                put("tracks", encodeTracks(tracks.take(36)))
                put("collections", encodeCollections(collections.take(40)))
            }
            val tmp = File(context.applicationContext.filesDir, "$FILE_NAME.tmp")
            val dest = File(context.applicationContext.filesDir, FILE_NAME)
            tmp.writeText(root.toString())
            tmp.renameTo(dest)
        }
    }

    private fun encodeTracks(list: List<Track>): JSONArray = JSONArray().apply {
        list.forEach { t ->
            put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("albumId", t.albumId)
                    put("durationMs", t.durationMs)
                    put("contentUri", t.contentUri ?: "")
                    put("artUri", t.artUri ?: "")
                    put("paletteKey", t.paletteKey)
                    put("ytVideoId", t.ytVideoId ?: "")
                    put("codecLabel", t.codecLabel)
                }
            )
        }
    }

    private fun decodeTracks(arr: JSONArray): List<Track> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optLong("id", 0L)
            val title = o.optString("title", "")
            if (title.isBlank()) continue
            add(
                Track(
                    id = id,
                    title = title,
                    artist = o.optString("artist", ""),
                    album = o.optString("album", ""),
                    albumId = o.optLong("albumId", 0L),
                    durationMs = o.optLong("durationMs", 0L),
                    contentUri = o.optString("contentUri", "").takeIf { it.isNotBlank() },
                    artUri = o.optString("artUri", "").takeIf { it.isNotBlank() },
                    paletteKey = o.optString("paletteKey", "slate"),
                    ytVideoId = o.optString("ytVideoId", "").takeIf { it.isNotBlank() },
                    codecLabel = o.optString("codecLabel", ""),
                )
            )
        }
    }

    private fun encodeCollections(list: List<YtCollection>): JSONArray = JSONArray().apply {
        list.forEach { c ->
            put(
                JSONObject().apply {
                    put("browseId", c.browseId)
                    put("title", c.title)
                    put("subtitle", c.subtitle)
                    put("artUri", c.artUri ?: "")
                    put("type", c.type)
                }
            )
        }
    }

    private fun decodeCollections(arr: JSONArray): List<YtCollection> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val browseId = o.optString("browseId", "")
            val title = o.optString("title", "")
            if (browseId.isBlank() || title.isBlank()) continue
            add(
                YtCollection(
                    browseId = browseId,
                    title = title,
                    subtitle = o.optString("subtitle", ""),
                    artUri = o.optString("artUri", "").takeIf { it.isNotBlank() },
                    type = o.optString("type", "Playlist"),
                )
            )
        }
    }
}
