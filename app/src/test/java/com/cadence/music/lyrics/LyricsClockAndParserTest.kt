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
}
