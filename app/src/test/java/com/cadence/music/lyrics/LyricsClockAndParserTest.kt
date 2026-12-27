package com.cadence.music.lyrics

import com.cadence.music.appleui.LyricsClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsClockAndParserTest {

    @Test
    fun lyricsClockNudgesSmoothlyAndNeverStepsBackwardOnPollJitter() {
        val next = LyricsClock.stepPositionMs(
            displayedMs = 10_000L,
            polledMs = 9_920L,
            frameDeltaMs = 16L,
            isPlaying = true,
        )
        assertTrue("Expected non-backward step >= 10000, got $next", next >= 10_000L)
    }

    @Test
    fun lyricsClockHardJumpsOnExplicitSeek() {
        val jumped = LyricsClock.stepPositionMs(
            displayedMs = 10_000L,
            polledMs = 45_000L,
            frameDeltaMs = 16L,
            isPlaying = true,
        )
        assertEquals(45_000L, jumped)
    }

    @Test
    fun ttmlParserRejectsDoctypeAndEntityPayloads() {
        val xxe = """<!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><tt><body><p begin="0:01" end="0:03">&xxe;</p></body></tt>"""
        assertNull(TtmlLyricsParser.parse(xxe))
    }

    @Test
    fun ttmlParserExtractsSyllableWordTimings() {
        val xml = """
            <tt><body><div>
              <p begin="00:01.000" end="00:04.000">
                <span begin="00:01.000" end="00:02.000">All</span>
                <span begin="00:02.100" end="00:03.500">I Want</span>
              </p>
            </div></body></tt>
        """.trimIndent()
        val doc = TtmlLyricsParser.parse(xml)
        assertNotNull(doc)
        assertTrue(doc!!.isWordSynced)
        assertEquals(1, doc.lines.size)
        assertEquals(2, doc.lines[0].words.size)
        assertEquals(1000L, doc.lines[0].words[0].startMs)
        assertEquals("I Want", doc.lines[0].words[1].text)
    }

    @Test
    fun wordFillProgressGlidesContinuouslyWithoutBinaryJump() {
        val words = listOf("All", "I", "want", "for", "Christmas")
        val early = LyricsClock.computeWordFillProgress(
            displayedTimeMs = 1000L,
            lineStartMs = 1000L,
            lineEndMs = 4000L,
            words = words,
            wordIndex = 2,
        )
        val mid = LyricsClock.computeWordFillProgress(
            displayedTimeMs = 2100L,
            lineStartMs = 1000L,
            lineEndMs = 4000L,
            words = words,
            wordIndex = 2,
        )
        val done = LyricsClock.computeWordFillProgress(
            displayedTimeMs = 4000L,
            lineStartMs = 1000L,
            lineEndMs = 4000L,
            words = words,
            wordIndex = 2,
        )
        assertEquals(0f, early, 1e-4f)
        assertTrue("Expected smooth intermediate fill, got $mid", mid > 0.05f && mid < 0.95f)
        assertEquals(1f, done, 1e-4f)
    }

    @Test
    fun lineSweepFractionAdvancesMonotonicallyAcrossWordTimingsAndBlurScalesByDistance() {
        val words = listOf("All", "I", "want")
        val timings = listOf(1000L to "All", 1500L to "I", 2000L to "want")
        val s0 = LyricsClock.computeLineSweepFraction(1000L, 1000L, 3000L, words, timings)
        val s1 = LyricsClock.computeLineSweepFraction(1750L, 1000L, 3000L, words, timings)
        val s2 = LyricsClock.computeLineSweepFraction(2500L, 1000L, 3000L, words, timings)
        val s3 = LyricsClock.computeLineSweepFraction(3000L, 1000L, 3000L, words, timings)
        assertEquals(0f, s0, 1e-4f)
        assertTrue("Expected s1 > s0", s1 > s0 && s1 < s2)
        assertTrue("Expected s2 < 1f", s2 < 1f)
        assertEquals(1f, s3, 1e-4f)

        assertEquals(0f, LyricsClock.computeInactiveLineBlurDp(0, false), 1e-4f)
        assertEquals(0.8f, LyricsClock.computeInactiveLineBlurDp(1, false), 1e-4f)
        assertEquals(1.6f, LyricsClock.computeInactiveLineBlurDp(2, false), 1e-4f)
        assertEquals(2.8f, LyricsClock.computeInactiveLineBlurDp(4, false), 1e-4f)
        assertEquals(0f, LyricsClock.computeInactiveLineBlurDp(3, true), 1e-4f)
    }

    @Test
    fun ttmlParserPreservesIntraWordSyllablesWithoutInjectingSpaces() {
        val xml = """
            <tt><body><div>
              <p begin="00:01.000" end="00:04.000">
                <span begin="00:01.000" end="00:01.500">Christ</span><span begin="00:01.500" end="00:02.000">mas</span> <span begin="00:02.100" end="00:03.000">day</span>
              </p>
            </div></body></tt>
        """.trimIndent()
        val doc = TtmlLyricsParser.parse(xml)
        assertNotNull(doc)
        assertEquals("Christmas day", doc!!.lines[0].text)
        assertEquals("Christmas day", doc.lines[0].words.joinToString("") { it.text }.trim())
    }

    @Test
    fun metadataFilterStripsLeadingCreditsWithin5sAndPreservesRealLyrics() {
        val lines = listOf(
            SyncedLyricLine(startMs = 0L, endMs = 2000L, text = "Blinding Lights - The Weeknd"),
            SyncedLyricLine(startMs = 2100L, endMs = 4000L, text = "Written by: Abel Tesfaye"),
            SyncedLyricLine(startMs = 4500L, endMs = 8000L, text = "I've been tryna call"),
            SyncedLyricLine(startMs = 12_000L, endMs = 16_000L, text = "Written by the stars tonight"),
        )
        val filtered = LyricsMetadataFilter.stripLeadingMetadataLines(
            lines = lines,
            trackTitle = "Blinding Lights",
            trackArtist = "The Weeknd",
        )
        assertEquals(2, filtered.size)
        assertEquals("I've been tryna call", filtered[0].text)
        assertEquals("Written by the stars tonight", filtered[1].text)
    }
}
