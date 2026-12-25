package com.cadence.music.applebridge

import com.cadence.music.lyrics.LyricsDocument
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.security.MessageDigest

/**
 * Pure-Kotlin disk-backed LRU offline cache engine with:
 * - Persisted JSON index file inside [OfflineCacheConfig.cacheRootDir]
 * - Atomic temp-file write + rename (*.tmp -> target) to prevent partial/corrupted files
 * - Deterministic LRU eviction preserving pinnedOffline = true entries
 * - Offline-first audio URI & lyrics resolution with hit/miss/eviction metrics
 */
class CadenceOfflineCacheEngine(
    private val config: OfflineCacheConfig,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val lock = Any()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val audioDir = File(config.cacheRootDir, "audio")
    private val artworkDir = File(config.cacheRootDir, "artwork")
    private val lyricsDir = File(config.cacheRootDir, "lyrics")
    private val indexFile = File(config.cacheRootDir, INDEX_FILE_NAME)

    private val records = LinkedHashMap<String, CachedTrackRecord>()
    private var hitCount = 0L
    private var missCount = 0L
    private var evictionCount = 0L

    private val _downloadStates = MutableStateFlow<Map<String, DownloadStatus>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadStatus>> = _downloadStates.asStateFlow()

    init {
        audioDir.mkdirs()
        artworkDir.mkdirs()
        lyricsDir.mkdirs()
        synchronized(lock) {
            loadIndexLocked()
        }
    }

    fun getRecord(trackId: String): CachedTrackRecord? = synchronized(lock) {
        records[trackId]
    }

    fun getStats(): CacheStats = synchronized(lock) {
        var audio = 0L
        var artwork = 0L
        var lyrics = 0L
        for (rec in records.values) {
            audio += rec.audioBytes
            artwork += rec.artworkBytes
            lyrics += rec.lyricsBytes
        }
        CacheStats(
            totalAudioBytes = audio,
            totalArtworkBytes = artwork,
            totalLyricsBytes = lyrics,
            entryCount = records.size,
            hitCount = hitCount,
            missCount = missCount,
            evictionCount = evictionCount,
        )
    }

    fun putAudio(
        trackId: String,
        providerId: String,
        bytes: ByteArray,
        extension: String = "audio",
        pinnedOffline: Boolean = false,
    ): CachedTrackRecord = synchronized(lock) {
        val target = File(audioDir, "${safeKey(trackId)}.$extension")
        atomicWriteBytes(target, bytes)
        val existing = records[trackId]
        val updated = (existing ?: CachedTrackRecord(trackId = trackId, providerId = providerId)).copy(
            providerId = providerId,
            localAudioPath = target.absolutePath,
            audioBytes = target.length(),
            byteSize = target.length() + (existing?.artworkBytes ?: 0L) + (existing?.lyricsBytes ?: 0L),
            lastAccessedEpochMs = clockMs(),
            pinnedOffline = pinnedOffline || (existing?.pinnedOffline == true),
        )
        records[trackId] = updated
        evictIfNeededLocked()
        persistIndexLocked()
        updated
    }

    fun putArtwork(
        trackId: String,
        providerId: String,
        bytes: ByteArray,
        extension: String = "jpg",
    ): CachedTrackRecord = synchronized(lock) {
        val target = File(artworkDir, "${safeKey(trackId)}.$extension")
        atomicWriteBytes(target, bytes)
        val existing = records[trackId]
        val updated = (existing ?: CachedTrackRecord(trackId = trackId, providerId = providerId)).copy(
            providerId = providerId,
            localArtworkPath = target.absolutePath,
            artworkBytes = target.length(),
            byteSize = (existing?.audioBytes ?: 0L) + target.length() + (existing?.lyricsBytes ?: 0L),
            lastAccessedEpochMs = clockMs(),
        )
        records[trackId] = updated
        evictIfNeededLocked()
        persistIndexLocked()
        updated
    }

    fun putLyrics(
        trackId: String,
        providerId: String,
        document: LyricsDocument,
    ): CachedTrackRecord = synchronized(lock) {
        val target = File(lyricsDir, "${safeKey(trackId)}.json")
        val payload = json.encodeToString(document).toByteArray(Charsets.UTF_8)
        atomicWriteBytes(target, payload)
        val existing = records[trackId]
        val updated = (existing ?: CachedTrackRecord(trackId = trackId, providerId = providerId)).copy(
            providerId = providerId,
            localLyricsPath = target.absolutePath,
            lyricsBytes = target.length(),
            byteSize = (existing?.audioBytes ?: 0L) + (existing?.artworkBytes ?: 0L) + target.length(),
            lastAccessedEpochMs = clockMs(),
        )
        records[trackId] = updated
        evictIfNeededLocked()
        persistIndexLocked()
        updated
    }

    fun readCachedLyrics(trackId: String): LyricsDocument? = synchronized(lock) {
        val rec = records[trackId] ?: return null
        val path = rec.localLyricsPath ?: return null
        val file = File(path)
        if (!file.exists()) return null
        val decoded = runCatching { json.decodeFromString<LyricsDocument>(file.readText(Charsets.UTF_8)) }.getOrNull()
        if (decoded != null) {
            records[trackId] = rec.copy(lastAccessedEpochMs = clockMs())
            hitCount++
            persistIndexLocked()
        }
        decoded
    }

    fun readCachedArtwork(trackId: String): ByteArray? = synchronized(lock) {
        val rec = records[trackId] ?: return null
        val path = rec.localArtworkPath ?: return null
        val file = File(path)
        if (!file.exists()) return null
        records[trackId] = rec.copy(lastAccessedEpochMs = clockMs())
        hitCount++
        persistIndexLocked()
        file.readBytes()
    }

    fun setPinned(trackId: String, pinned: Boolean) = synchronized(lock) {
        val rec = records[trackId] ?: return
        records[trackId] = rec.copy(pinnedOffline = pinned, lastAccessedEpochMs = clockMs())
        persistIndexLocked()
    }

    /**
     * Offline-first playable URI resolution: returns local file:// URI on hit,
     * falls back to [remoteResolver] on miss, or fails cleanly with [OfflineCacheMissException].
     */
    suspend fun resolvePlayableUri(
        trackId: String,
        remoteResolver: (suspend () -> Result<String>)? = null,
    ): Result<String> {
        val cachedUri = synchronized(lock) {
            val rec = records[trackId]
            val path = rec?.localAudioPath
            val file = path?.let(::File)
            if (rec != null && file != null && file.exists()) {
                records[trackId] = rec.copy(lastAccessedEpochMs = clockMs())
                hitCount++
                persistIndexLocked()
                file.toURI().toString()
            } else {
                missCount++
                null
            }
        }
        if (cachedUri != null) return Result.success(cachedUri)
        if (remoteResolver == null) return Result.failure(OfflineCacheMissException(trackId))
        return remoteResolver()
    }

    /**
     * Offline-first synced lyrics resolution.
     */
    suspend fun resolveLyrics(
        trackId: String,
        remoteResolver: (suspend () -> LyricsDocument?)? = null,
    ): LyricsDocument? {
        val cached = readCachedLyrics(trackId)
        if (cached != null) return cached
        synchronized(lock) { missCount++ }
        return remoteResolver?.invoke()
    }

    /**
     * Downloads a track atomically into the offline cache while updating [downloadStates]
     * through Queued -> Downloading -> Completed (or Failed without leaving partial files).
     */
    suspend fun downloadTrack(
        trackId: String,
        providerId: String,
        pinnedOffline: Boolean = true,
        extension: String = "audio",
        fetcher: suspend (onProgress: (Float) -> Unit) -> ByteArray,
    ): Result<CachedTrackRecord> {
        setDownloadState(trackId, DownloadStatus.Queued)
        val target = File(audioDir, "${safeKey(trackId)}.$extension")
        val tmpFile = File(audioDir, "${safeKey(trackId)}.$extension.tmp")
        return try {
            setDownloadState(trackId, DownloadStatus.Downloading(0f))
            val bytes = fetcher { progress ->
                setDownloadState(trackId, DownloadStatus.Downloading(progress.coerceIn(0f, 1f)))
            }
            tmpFile.writeBytes(bytes)
            if (!tmpFile.renameTo(target)) {
                tmpFile.copyTo(target, overwrite = true)
                tmpFile.delete()
            }
            val record = synchronized(lock) {
                val existing = records[trackId]
                val updated = (existing ?: CachedTrackRecord(trackId = trackId, providerId = providerId)).copy(
                    providerId = providerId,
                    localAudioPath = target.absolutePath,
                    audioBytes = target.length(),
                    byteSize = target.length() + (existing?.artworkBytes ?: 0L) + (existing?.lyricsBytes ?: 0L),
                    lastAccessedEpochMs = clockMs(),
                    pinnedOffline = pinnedOffline || (existing?.pinnedOffline == true),
                )
                records[trackId] = updated
                evictIfNeededLocked()
                persistIndexLocked()
                updated
            }
            setDownloadState(trackId, DownloadStatus.Completed(target.absolutePath))
            Result.success(record)
        } catch (t: Throwable) {
            if (tmpFile.exists()) tmpFile.delete()
            setDownloadState(trackId, DownloadStatus.Failed(t.message ?: "Download failed"))
            Result.failure(t)
        }
    }

    private fun setDownloadState(trackId: String, status: DownloadStatus) {
        _downloadStates.value = _downloadStates.value.toMutableMap().apply {
            put(trackId, status)
        }
    }

    private fun atomicWriteBytes(target: File, bytes: ByteArray) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            if (tmp.exists()) tmp.delete()
            throw t
        }
    }

    private fun evictIfNeededLocked() {
        evictBucketLocked(
            maxBytes = config.maxAudioBytes,
            currentBytes = { records.values.sumOf { it.audioBytes } },
            candidateSize = { it.audioBytes },
            clearEntry = { rec ->
                rec.localAudioPath?.let { File(it).delete() }
                rec.copy(localAudioPath = null, audioBytes = 0L, byteSize = rec.artworkBytes + rec.lyricsBytes)
            },
        )
        evictBucketLocked(
            maxBytes = config.maxArtworkBytes,
            currentBytes = { records.values.sumOf { it.artworkBytes } },
            candidateSize = { it.artworkBytes },
            clearEntry = { rec ->
                rec.localArtworkPath?.let { File(it).delete() }
                rec.copy(localArtworkPath = null, artworkBytes = 0L, byteSize = rec.audioBytes + rec.lyricsBytes)
            },
        )
        evictBucketLocked(
            maxBytes = config.maxLyricsBytes,
            currentBytes = { records.values.sumOf { it.lyricsBytes } },
            candidateSize = { it.lyricsBytes },
            clearEntry = { rec ->
                rec.localLyricsPath?.let { File(it).delete() }
                rec.copy(localLyricsPath = null, lyricsBytes = 0L, byteSize = rec.audioBytes + rec.artworkBytes)
            },
        )
    }

    private fun evictBucketLocked(
        maxBytes: Long,
        currentBytes: () -> Long,
        candidateSize: (CachedTrackRecord) -> Long,
        clearEntry: (CachedTrackRecord) -> CachedTrackRecord,
    ) {
        if (maxBytes <= 0L) return
        while (currentBytes() > maxBytes) {
            val victim = records.values
                .filter { !it.pinnedOffline && candidateSize(it) > 0L }
                .minByOrNull { it.lastAccessedEpochMs }
                ?: break
            val cleared = clearEntry(victim)
            evictionCount++
            if (cleared.localAudioPath == null && cleared.localArtworkPath == null && cleared.localLyricsPath == null) {
                records.remove(victim.trackId)
            } else {
                records[victim.trackId] = cleared
            }
        }
    }

    private fun loadIndexLocked() {
        if (!indexFile.exists()) return
        val arr = runCatching { json.parseToJsonElement(indexFile.readText(Charsets.UTF_8)).jsonArray }.getOrNull()
            ?: return
        records.clear()
        for (elem in arr) {
            val obj = elem as? JsonObject ?: continue
            val trackId = obj["trackId"]?.jsonPrimitive?.contentOrNull ?: continue
            val providerId = obj["providerId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val audioPath = obj["localAudioPath"]?.jsonPrimitive?.contentOrNull?.takeIf { File(it).exists() }
            val artPath = obj["localArtworkPath"]?.jsonPrimitive?.contentOrNull?.takeIf { File(it).exists() }
            val lyricsPath = obj["localLyricsPath"]?.jsonPrimitive?.contentOrNull?.takeIf { File(it).exists() }
            val audioBytes = audioPath?.let { File(it).length() } ?: 0L
            val artBytes = artPath?.let { File(it).length() } ?: 0L
            val lyricsBytes = lyricsPath?.let { File(it).length() } ?: 0L
            if (audioPath != null || artPath != null || lyricsPath != null) {
                records[trackId] = CachedTrackRecord(
                    trackId = trackId,
                    providerId = providerId,
                    localAudioPath = audioPath,
                    localArtworkPath = artPath,
                    localLyricsPath = lyricsPath,
                    byteSize = audioBytes + artBytes + lyricsBytes,
                    audioBytes = audioBytes,
                    artworkBytes = artBytes,
                    lyricsBytes = lyricsBytes,
                    lastAccessedEpochMs = obj["lastAccessedEpochMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                    pinnedOffline = obj["pinnedOffline"]?.jsonPrimitive?.booleanOrNull ?: false,
                )
            }
        }
    }

    private fun persistIndexLocked() {
        val arr: JsonArray = buildJsonArray {
            for (rec in records.values) {
                add(
                    buildJsonObject {
                        put("trackId", rec.trackId)
                        put("providerId", rec.providerId)
                        rec.localAudioPath?.let { put("localAudioPath", it) }
                        rec.localArtworkPath?.let { put("localArtworkPath", it) }
                        rec.localLyricsPath?.let { put("localLyricsPath", it) }
                        put("byteSize", rec.byteSize)
                        put("lastAccessedEpochMs", rec.lastAccessedEpochMs)
                        put("pinnedOffline", rec.pinnedOffline)
                    }
                )
            }
        }
        atomicWriteBytes(indexFile, arr.toString().toByteArray(Charsets.UTF_8))
    }

    private fun safeKey(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return buildString(24) {
            for (i in 0 until 12) {
                val hex = (digest[i].toInt() and 0xFF).toString(16)
                if (hex.length == 1) append('0')
                append(hex)
            }
        }
    }

    companion object {
        const val INDEX_FILE_NAME = "cadence_offline_index.json"
    }
}
