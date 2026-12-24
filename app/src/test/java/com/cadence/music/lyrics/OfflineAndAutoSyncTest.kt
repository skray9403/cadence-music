package com.cadence.music.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class OfflineAndAutoSyncTest {

    @Test
    fun offlineLyricsCacheRoundTripsAtomically() {
        val dir = Files.createTempDirectory("cadence-lyrics-cache").toFile()
        val cache = OfflineLyricsCache(dir)
        val doc = LyricsDocument(
            lines = listOf(SyncedLyricLine(1000L, 4000L, "All I want for Christmas")),
            source = "LRCLIB",
            isWordSynced = false,
            isSynced = true,
        )
        cache.save("track_123", doc)
        assertTrue(cache.hasCached("track_123"))
        val loaded = cache.load("track_123")
        assertNotNull(loaded)
        assertEquals("All I want for Christmas", loaded!!.lines[0].text)
        dir.deleteRecursively()
    }

    @Test
    fun confidenceScorerPrefersExactMatchOverWrongCover() {
        val good = LyricsCandidate(
            title = "All I Want for Christmas Is You",
            artist = "Mariah Carey",
            durationMs = 241_000L,
            document = LyricsDocument(listOf(SyncedLyricLine(0, 3000, "I don't want a lot")), "TTML", isWordSynced = true),
            providerTrust = 0.95f,
        )
        val wrong = LyricsCandidate(
            title = "Christmas Eve Acoustic Cover",
            artist = "Random Cover Band",
            durationMs = 190_000L,
            document = LyricsDocument(listOf(SyncedLyricLine(0, 3000, "Wrong")), "LRC", isWordSynced = true),
            providerTrust = 0.7f,
        )
        val best = LyricsConfidenceScorer.selectBest(
            queryTitle = "All I Want for Christmas Is You",
            queryArtist = "Mariah Carey",
            queryDurationMs = 241_000L,
            candidates = listOf(wrong, good),
        )
        assertEquals(good, best)
    }

    @Test
    fun autoSyncRecoversTwoSecondDriftWithin150Ms() {
        // 6s window = 120 frames at 50ms. Vocal burst starts at 3000ms (frame 60), lyrics say 1000ms (frame 20) -> +2000ms offset
        val envelope = FloatArray(120) { i -> if (i in 60 until 84) 1f else 0.05f }
        val offset = LyricsAutoSyncEngine.estimateOffsetMs(
            vocalEnergyEnvelope = envelope,
            lyricStartTimesMs = listOf(1000L),
        )
        assertTrue("Expected offset near +2000ms, got $offset", kotlin.math.abs(offset - 2000L) <= 150L)
    }
}
