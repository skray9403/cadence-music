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
import com.cadence.music.audio.dsp.CadenceDspStore
import com.cadence.music.playback.YtPremiumResolver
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

    fun isValidAudioContainer(file: File): Boolean {
        if (!file.exists() || file.length() <= 4096L) return false
        return runCatching {
            val hdr = ByteArray(12)
            val n = file.inputStream().use { it.read(hdr) }
            if (n < 8) return@runCatching false
            val isWebm = hdr[0] == 0x1A.toByte() && hdr[1] == 0x45.toByte() &&
                hdr[2] == 0xDF.toByte() && hdr[3] == 0xA3.toByte()
            val isMp4 = hdr[4] == 'f'.code.toByte() && hdr[5] == 't'.code.toByte() &&
                hdr[6] == 'y'.code.toByte() && hdr[7] == 'p'.code.toByte()
            val isOgg = hdr[0] == 'O'.code.toByte() && hdr[1] == 'g'.code.toByte() &&
                hdr[2] == 'g'.code.toByte() && hdr[3] == 'S'.code.toByte()
            val isFlac = hdr[0] == 'f'.code.toByte() && hdr[1] == 'L'.code.toByte() &&
                hdr[2] == 'a'.code.toByte() && hdr[3] == 'C'.code.toByte()
            val isMp3 = (hdr[0] == 'I'.code.toByte() && hdr[1] == 'D'.code.toByte() && hdr[2] == '3'.code.toByte()) ||
                (hdr[0] == 0xFF.toByte() && (hdr[1].toInt() and 0xE0) == 0xE0)
            isWebm || isMp4 || isOgg || isFlac || isMp3
        }.getOrDefault(false)
    }

    fun localFileFor(context: Context, videoId: String): File? {
        val dir = downloadsDir(context)
        val m4a = File(dir, "$videoId.m4a")
        if (m4a.exists()) {
            if (isValidAudioContainer(m4a)) return m4a
            m4a.delete()
        }
        val webm = File(dir, "$videoId.webm")
        if (webm.exists()) {
            if (isValidAudioContainer(webm)) return webm
            webm.delete()
        }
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

        val preferAac = CadenceDspStore.current().preferAacOnBluetooth
        val stream = runCatching {
            YtPremiumResolver.resolve(context, videoId, preferAac) ?: InnerTube.resolveStream(videoId)
        }.getOrNull() ?: return@withContext null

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
            if (isValidAudioContainer(tmpFile)) {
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
        // Store lyrics & cover art in app-private storage (hidden from Gallery/MediaStore)
        // while keeping the downloaded audio files in public userspace (Music/Cadence).
        val privateLrcDir = File(context.filesDir, "cadence_lyrics").apply { mkdirs() }
        val privateCoverDir = File(context.filesDir, "cadence_covers").apply { mkdirs() }

        // 1. Cache synced .lrc lyrics in app-private storage
        runCatching {
            val doc = LyricsRepository.resolveLyrics(context, track)
            if (doc != null && doc.lines.isNotEmpty()) {
                val lrcText = LrcParser.exportLrc(doc, track.title, track.artist)
                File(privateLrcDir, "$baseName.lrc").writeText(lrcText, Charsets.UTF_8)
            }
        }

        // 2. Cache hi-res cover art in app-private storage (never indexed by Android Gallery)
        val artUrl = track.artUri
            ?.let { if (it.startsWith("http://")) "https://" + it.removePrefix("http://") else it }
            ?.takeIf { it.startsWith("https://") } ?: return
        runCatching {
            val conn = (URL(artUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            conn.disconnect()
            if (bytes.size > 512) {
                File(privateCoverDir, "$baseName.jpg").writeBytes(bytes)
            }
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
