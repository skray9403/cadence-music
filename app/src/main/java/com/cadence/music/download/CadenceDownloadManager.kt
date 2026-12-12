package com.cadence.music.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.cadence.music.catalog.AppleMusicMatcher
import com.cadence.music.lyrics.LrcParser
import com.cadence.music.lyrics.LyricsRepository
import com.cadence.music.model.DownloadQueueItem
import com.cadence.music.model.DownloadStatus
import com.cadence.music.model.Track
import com.enes.innertube.InnerTube
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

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
    val exportedToMusic: Boolean = false,
) {
    fun toTrack(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        contentUri = Uri.fromFile(File(filePath)).toString(),
        artUri = AppleMusicMatcher.cachedArtworkUrl(title, artist, videoId) ?: artUri,
        paletteKey = "cobalt",
        codecLabel = "$codecLabel · Offline",
        isLossless = false,
        ytVideoId = videoId,
    )
}

object CadenceDownloadManager {
    private const val DIR_NAME = "downloads"
    private const val INDEX_FILE = "downloads_index.json"
    private const val PUBLIC_MUSIC_SUBDIR = "Cadence"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadSemaphore = Semaphore(3)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val trackByVideoId = ConcurrentHashMap<String, Track>()

    private val mutableQueue = MutableStateFlow<List<DownloadQueueItem>>(emptyList())
    val queueFlow: StateFlow<List<DownloadQueueItem>> = mutableQueue.asStateFlow()

    @Volatile
    var onLibraryChanged: (() -> Unit)? = null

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

    fun isQueuedOrDownloading(videoId: String): Boolean =
        mutableQueue.value.any {
            it.videoId == videoId &&
                (it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING)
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

    @Synchronized
    private fun saveEntries(context: Context, entries: List<DownloadedTrackEntry>) {
        runCatching {
            indexFile(context).writeText(json.encodeToString(entries))
        }
    }

    /**
     * musicdl-style parallel queue: enqueues one or more tracks for background
     * download, Apple artwork enrichment, synced .lrc export, and public
     * Music/Cadence/ MediaStore export.
     */
    fun enqueueTracks(
        context: Context,
        tracks: List<Track>,
        exportToMusicFolder: Boolean = true,
    ) {
        val appCtx = context.applicationContext
        for (track in tracks) {
            val videoId = track.ytVideoId ?: continue
            if (localFileFor(appCtx, videoId) != null) continue
            if (isQueuedOrDownloading(videoId)) continue

            trackByVideoId[videoId] = track
            val item = DownloadQueueItem(
                videoId = videoId,
                title = track.title,
                artist = track.artist,
                album = track.album,
                artUri = track.artUri,
                status = DownloadStatus.QUEUED,
                progress = 0f,
                exportedToMusic = exportToMusicFolder,
            )
            mutableQueue.update { cur ->
                listOf(item) + cur.filterNot { it.videoId == videoId }
            }

            val job = scope.launch {
                downloadSemaphore.withPermit {
                    updateQueueItem(videoId) {
                        it.copy(status = DownloadStatus.DOWNLOADING, progress = 0.03f, error = null)
                    }
                    val downloaded = downloadTrack(
                        context = appCtx,
                        track = track,
                        exportToMusicFolder = exportToMusicFolder,
                    ) { pct ->
                        updateQueueItem(videoId) { itemState ->
                            itemState.copy(
                                status = DownloadStatus.DOWNLOADING,
                                progress = pct.coerceIn(0.03f, 0.99f),
                            )
                        }
                    }
                    if (downloaded != null) {
                        updateQueueItem(videoId) {
                            it.copy(
                                status = DownloadStatus.COMPLETED,
                                progress = 1f,
                                artUri = downloaded.artUri ?: it.artUri,
                                exportedToMusic = exportToMusicFolder,
                            )
                        }
                        onLibraryChanged?.invoke()
                    } else {
                        updateQueueItem(videoId) {
                            it.copy(
                                status = DownloadStatus.FAILED,
                                progress = 0f,
                                error = "Stream unavailable",
                            )
                        }
                    }
                }
                activeJobs.remove(videoId)
            }
            activeJobs[videoId] = job
        }
    }

    fun cancelQueued(videoId: String) {
        activeJobs.remove(videoId)?.cancel()
        mutableQueue.update { cur -> cur.filterNot { it.videoId == videoId } }
    }

    fun retryQueued(context: Context, videoId: String, exportToMusicFolder: Boolean) {
        val track = trackByVideoId[videoId] ?: return
        mutableQueue.update { cur -> cur.filterNot { it.videoId == videoId } }
        enqueueTracks(context, listOf(track), exportToMusicFolder)
    }

    fun clearCompletedFromQueue() {
        mutableQueue.update { cur ->
            cur.filter { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING }
        }
    }

    private fun updateQueueItem(videoId: String, transform: (DownloadQueueItem) -> DownloadQueueItem) {
        mutableQueue.update { cur ->
            cur.map { if (it.videoId == videoId) transform(it) else it }
        }
    }

    suspend fun downloadTrack(
        context: Context,
        track: Track,
        exportToMusicFolder: Boolean = true,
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

        // Enrich metadata/artwork from Apple Music catalog when available
        val appleMatch = runCatching { AppleMusicMatcher.match(track) }.getOrNull()
        val enrichedTrack = if (appleMatch != null) {
            track.copy(
                title = appleMatch.title.ifBlank { track.title },
                artist = appleMatch.artist.ifBlank { track.artist },
                album = appleMatch.album.ifBlank { track.album },
                artUri = appleMatch.artworkUrl ?: track.artUri,
                durationMs = if (track.durationMs <= 0L) appleMatch.durationMs else track.durationMs,
            )
        } else {
            track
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
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.92f))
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

        var exportedPublic = false
        if (exportToMusicFolder) {
            onProgress(0.95f)
            exportedPublic = exportAudioToPublicMusic(context, outFile, ext, stream.mimeType, enrichedTrack)
            exportSidecarAssets(context, enrichedTrack)
        }

        val kbps = (stream.bitrate / 1000).takeIf { it > 0 }?.let { "${it}kbps" } ?: "YT Audio"
        val entry = DownloadedTrackEntry(
            id = enrichedTrack.id,
            videoId = videoId,
            title = enrichedTrack.title,
            artist = enrichedTrack.artist,
            album = enrichedTrack.album,
            albumId = enrichedTrack.albumId,
            durationMs = enrichedTrack.durationMs,
            artUri = enrichedTrack.artUri,
            filePath = outFile.absolutePath,
            codecLabel = kbps,
            exportedToMusic = exportedPublic,
        )

        synchronized(this) {
            val current = runCatching {
                val idx = indexFile(context)
                if (idx.exists()) json.decodeFromString<List<DownloadedTrackEntry>>(idx.readText())
                else emptyList()
            }.getOrDefault(emptyList())
            val updated = listOf(entry) + current.filterNot { it.videoId == videoId }
            saveEntries(context, updated)
        }
        onProgress(1f)
        entry.toTrack()
    }

    private fun exportAudioToPublicMusic(
        context: Context,
        sourceFile: File,
        ext: String,
        mimeType: String,
        track: Track,
    ): Boolean = runCatching {
        val baseName = sanitizeFileName("${track.artist} - ${track.title}")
        val displayName = "$baseName.$ext"
        val cleanMime = mimeType.substringBefore(';').trim().ifBlank {
            if (ext == "webm") "audio/webm" else "audio/mp4"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val relPath = "${Environment.DIRECTORY_MUSIC}/$PUBLIC_MUSIC_SUBDIR"
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Audio.Media.MIME_TYPE, cleanMime)
                put(MediaStore.Audio.Media.TITLE, track.title)
                put(MediaStore.Audio.Media.ARTIST, track.artist)
                put(MediaStore.Audio.Media.ALBUM, track.album.ifBlank { "Cadence Downloads" })
                if (track.durationMs > 0L) {
                    put(MediaStore.Audio.Media.DURATION, track.durationMs)
                }
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(MediaStore.Audio.Media.RELATIVE_PATH, relPath)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out)
                }
            }
            val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            true
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                PUBLIC_MUSIC_SUBDIR,
            ).apply { mkdirs() }
            val dst = File(dir, displayName)
            sourceFile.copyTo(dst, overwrite = true)
            true
        }
    }.getOrDefault(false)

    private suspend fun exportSidecarAssets(context: Context, track: Track) {
        val baseName = sanitizeFileName("${track.artist} - ${track.title}")

        // 1. Export synced .lrc lyrics into Music/Cadence/
        runCatching {
            val doc = LyricsRepository.resolveLyrics(context, track)
            if (doc != null && doc.lines.isNotEmpty()) {
                val lrcText = LrcParser.exportLrc(doc, track.title, track.artist)
                writePublicDocument(
                    context = context,
                    subDir = "${Environment.DIRECTORY_DOWNLOADS}/$PUBLIC_MUSIC_SUBDIR",
                    fileName = "$baseName.lrc",
                    mimeType = "text/plain",
                    bytes = lrcText.toByteArray(Charsets.UTF_8),
                )
            }
        }

        // 2. Export hi-res cover art into Music/Cadence/Covers/
        val artUrl = track.artUri?.takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: return
        runCatching {
            val conn = (URL(artUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            conn.disconnect()
            if (bytes.size > 512) {
                writePublicDocument(
                    context = context,
                    subDir = "${Environment.DIRECTORY_DOWNLOADS}/$PUBLIC_MUSIC_SUBDIR/Covers",
                    fileName = "$baseName.jpg",
                    mimeType = "image/jpeg",
                    bytes = bytes,
                )
            }
        }
    }

    private fun writePublicDocument(
        context: Context,
        subDir: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, subDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Cadence").apply { mkdirs() }
            File(dir, fileName).writeBytes(bytes)
        }
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("""[\/:*?"<>|]"""), "_").trim().take(120).ifBlank { "Cadence_Track" }

    fun deleteDownload(context: Context, videoId: String) {
        activeJobs.remove(videoId)?.cancel()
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
        mutableQueue.update { cur -> cur.filterNot { it.videoId == videoId } }
    }
}
