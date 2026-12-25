package com.cadence.music.applebridge

import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.lyrics.SyncedLyricLine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class OfflineCacheAndPerfTest {

    private fun tempCacheDir(): File =
        Files.createTempDirectory("cadence_offline_cache_test").toFile()

    @Test
    fun lruEvictionPurgesOldestUnpinnedEntriesWhenBudgetExceeded() {
        val dir = tempCacheDir()
        try {
            var now = 1_000L
            val engine = CadenceOfflineCacheEngine(
                config = OfflineCacheConfig(cacheRootDir = dir, maxAudioBytes = 25L),
                clockMs = { now++ },
            )
            engine.putAudio("t1", "yt", ByteArray(10) { 1 }) // oldest (1000)
            engine.putAudio("t2", "yt", ByteArray(10) { 2 }) // middle (1001)
            engine.putAudio("t3", "yt", ByteArray(10) { 3 }) // newest (1002) -> total 30 > 25, evicts t1

            assertNull(engine.getRecord("t1"))
            assertNotNull(engine.getRecord("t2"))
            assertNotNull(engine.getRecord("t3"))
            assertTrue(engine.getStats().totalAudioBytes <= 25L)
            assertEquals(1L, engine.getStats().evictionCount)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun pinnedOfflineTracksSurviveLruEviction() {
        val dir = tempCacheDir()
        try {
            var now = 1_000L
            val engine = CadenceOfflineCacheEngine(
                config = OfflineCacheConfig(cacheRootDir = dir, maxAudioBytes = 25L),
                clockMs = { now++ },
            )
            engine.putAudio("pinned_old", "yt", ByteArray(10) { 1 }, pinnedOffline = true) // oldest, pinned
            engine.putAudio("unpinned_mid", "yt", ByteArray(10) { 2 }, pinnedOffline = false)
            engine.putAudio("unpinned_new", "yt", ByteArray(10) { 3 }, pinnedOffline = false) // evicts unpinned_mid

            assertNotNull(engine.getRecord("pinned_old"))
            assertNull(engine.getRecord("unpinned_mid"))
            assertNotNull(engine.getRecord("unpinned_new"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun atomicWritePreventsCorruptedCacheOnDownloadFailure() = runBlocking {
        val dir = tempCacheDir()
        try {
            val engine = CadenceOfflineCacheEngine(OfflineCacheConfig(cacheRootDir = dir))
            val res = engine.downloadTrack("fail_track", "yt") { onProgress ->
                onProgress(0.4f)
                throw IllegalStateException("Network dropped mid-stream")
            }
            assertTrue(res.isFailure)
            assertNull(engine.getRecord("fail_track"))
            val state = engine.downloadStates.value["fail_track"]
            assertTrue(state is DownloadStatus.Failed)
            // No leftover .tmp files
            val audioFiles = File(dir, "audio").listFiles().orEmpty()
            assertEquals(0, audioFiles.size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun offlineFirstResolverReturnsLocalFileOnHitAndFallsBackOnMiss() = runBlocking {
        val dir = tempCacheDir()
        try {
            val engine = CadenceOfflineCacheEngine(OfflineCacheConfig(cacheRootDir = dir))
            engine.putAudio("cached_id", "subsonic", ByteArray(16) { 7 })

            var remoteCalls = 0
            val hit = engine.resolvePlayableUri("cached_id") {
                remoteCalls++
                Result.success("https://remote.example/stream")
            }
            assertTrue(hit.isSuccess)
            assertTrue(hit.getOrThrow().startsWith("file:"))
            assertEquals(0, remoteCalls)

            val missWithRemote = engine.resolvePlayableUri("missing_id") {
                remoteCalls++
                Result.success("https://remote.example/fallback")
            }
            assertEquals("https://remote.example/fallback", missWithRemote.getOrThrow())
            assertEquals(1, remoteCalls)

            val missOffline = engine.resolvePlayableUri("missing_offline", remoteResolver = null)
            assertTrue(missOffline.isFailure)
            assertTrue(missOffline.exceptionOrNull() is OfflineCacheMissException)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun downloadStateFlowTransitionsQueuedDownloadingCompleted() = runBlocking {
        val dir = tempCacheDir()
        try {
            val engine = CadenceOfflineCacheEngine(OfflineCacheConfig(cacheRootDir = dir))
            val res = engine.downloadTrack("dl_1", "tidal", pinnedOffline = true) { onProgress ->
                onProgress(0.5f)
                assertTrue(engine.downloadStates.value["dl_1"] is DownloadStatus.Downloading)
                onProgress(1.0f)
                ByteArray(32) { 9 }
            }
            assertTrue(res.isSuccess)
            val finalState = engine.downloadStates.value["dl_1"]
            assertTrue(finalState is DownloadStatus.Completed)
            assertTrue(File((finalState as DownloadStatus.Completed).localPath).exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun lyricsAndArtworkCacheRoundTripPersistsAcrossEngineRestart() = runBlocking {
        val dir = tempCacheDir()
        try {
            val doc = LyricsDocument(
                lines = listOf(SyncedLyricLine(startMs = 2000L, endMs = 6000L, text = "Persistent line")),
                source = "LRCLIB",
                isSynced = true,
            )
            val artBytes = byteArrayOf(1, 2, 3, 4, 5)

            val engine1 = CadenceOfflineCacheEngine(OfflineCacheConfig(cacheRootDir = dir))
            engine1.putLyrics("persist_1", "yt", doc)
            engine1.putArtwork("persist_1", "yt", artBytes)

            // Recreate fresh engine instance pointing to same cacheRootDir
            val engine2 = CadenceOfflineCacheEngine(OfflineCacheConfig(cacheRootDir = dir))
            val loadedLyrics = engine2.resolveLyrics("persist_1") { null }
            assertNotNull(loadedLyrics)
            assertEquals("Persistent line", loadedLyrics!!.lines.first().text)
            assertArrayEquals(artBytes, engine2.readCachedArtwork("persist_1"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun cacheStatsTrackHitsMissesAndEvictionsAccurately() = runBlocking {
        val dir = tempCacheDir()
        try {
            var now = 100L
            val engine = CadenceOfflineCacheEngine(
                config = OfflineCacheConfig(cacheRootDir = dir, maxAudioBytes = 15L),
                clockMs = { now++ },
            )
            engine.putAudio("a", "yt", ByteArray(10))
            engine.resolvePlayableUri("a") // hit 1
            engine.resolvePlayableUri("nonexistent") // miss 1
            engine.putAudio("b", "yt", ByteArray(10)) // evicts "a"

            val stats = engine.getStats()
            assertEquals(10L, stats.totalAudioBytes)
            assertEquals(1, stats.entryCount)
            assertEquals(1L, stats.hitCount)
            assertEquals(1L, stats.missCount)
            assertEquals(1L, stats.evictionCount)
        } finally {
            dir.deleteRecursively()
        }
    }
}
