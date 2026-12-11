package com.cadence.music.download

import android.content.Context
import android.net.Uri
import com.cadence.music.model.Track
import com.enes.innertube.InnerTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class DownloadedTrackEntry(
    val id: Long,
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val artUri: String?,
    val filePath: String,
    val codecLabel: String,
) {
    fun toTrack(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        contentUri = Uri.fromFile(File(filePath)).toString(),
        artUri = com.cadence.music.catalog.AppleMusicMatcher.cachedArtworkUrl(title, artist, videoId) ?: artUri,
        paletteKey = "cobalt",
        codecLabel = "$codecLabel · Offline",
        isLossless = false,
        ytVideoId = videoId,
    )
}

object CadenceDownloadManager {
    private const val DIR_NAME = "downloads"
    private const val INDEX_FILE = "downloads_index.json"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun downloadsDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    private fun indexFile(context: Context): File =
        File(downloadsDir(context), INDEX_FILE)

    fun localFileFor(context: Context, videoId: String): File? {
        val dir = downloadsDir(context)
        val m4a = File(dir, "$videoId.m4a")
        if (m4a.exists() && m4a.length() > 4096L) return m4a
        val webm = File(dir, "$videoId.webm")
        if (webm.exists() && webm.length() > 4096L) return webm
        return null
    }

    fun loadDownloadedTracks(context: Context): List<Track> {
        val idx = indexFile(context)
        if (!idx.exists()) return emptyList()
        val entries = runCatching {
            json.decodeFromString<List<DownloadedTrackEntry>>(idx.readText())
        }.getOrDefault(emptyList())
        return entries
            .filter { File(it.filePath).let { f -> f.exists() && f.length() > 4096L } }
            .map { it.toTrack() }
    }

    private fun saveEntries(context: Context, entries: List<DownloadedTrackEntry>) {
        runCatching {
            indexFile(context).writeText(json.encodeToString(entries))
        }
    }

    suspend fun downloadTrack(
        context: Context,
        track: Track,
        onProgress: (Float) -> Unit,
    ): Track? = withContext(Dispatchers.IO) {
        val videoId = track.ytVideoId ?: return@withContext null
        localFileFor(context, videoId)?.let { existing ->
            onProgress(1f)
            return@withContext track.copy(
                contentUri = Uri.fromFile(existing).toString(),
                codecLabel = "Offline",
            )
        }

        val stream = runCatching { InnerTube.resolveStream(videoId) }.getOrNull()
            ?: return@withContext null

        val ext = if (stream.mimeType.contains("webm", ignoreCase = true)) "webm" else "m4a"
        val outFile = File(downloadsDir(context), "$videoId.$ext")
        val tmpFile = File(downloadsDir(context), "$videoId.$ext.part")

        val ok = runCatching {
            val conn = (URL(stream.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", stream.userAgent)
            }
            val total = conn.contentLengthLong.coerceAtLeast(1L)
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (conn.contentLengthLong > 0L) {
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.99f))
                        }
                    }
                    output.flush()
                }
            }
            if (tmpFile.exists() && tmpFile.length() > 4096L) {
                tmpFile.renameTo(outFile)
            } else {
                tmpFile.delete()
                false
            }
        }.getOrDefault(false)

        if (!ok || !outFile.exists()) {
            tmpFile.delete()
            return@withContext null
        }

        val kbps = (stream.bitrate / 1000).takeIf { it > 0 }?.let { "${it}kbps" } ?: "YT Audio"
        val entry = DownloadedTrackEntry(
            id = track.id,
            videoId = videoId,
            title = track.title,
            artist = track.artist,
            album = track.album,
            albumId = track.albumId,
            durationMs = track.durationMs,
            artUri = track.artUri,
            filePath = outFile.absolutePath,
            codecLabel = kbps,
        )

        val current = runCatching {
            val idx = indexFile(context)
            if (idx.exists()) json.decodeFromString<List<DownloadedTrackEntry>>(idx.readText())
            else emptyList()
        }.getOrDefault(emptyList())

        val updated = listOf(entry) + current.filterNot { it.videoId == videoId }
        saveEntries(context, updated)
        onProgress(1f)
        entry.toTrack()
    }

    fun deleteDownload(context: Context, videoId: String) {
        val dir = downloadsDir(context)
        File(dir, "$videoId.m4a").delete()
        File(dir, "$videoId.webm").delete()
        val idx = indexFile(context)
        if (idx.exists()) {
            val current = runCatching {
                json.decodeFromString<List<DownloadedTrackEntry>>(idx.readText())
            }.getOrDefault(emptyList())
            saveEntries(context, current.filterNot { it.videoId == videoId })
        }
    }
}
