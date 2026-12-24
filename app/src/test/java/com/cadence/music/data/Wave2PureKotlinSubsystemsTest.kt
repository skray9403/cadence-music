package com.cadence.music.data

import com.cadence.music.data.importer.ExternalPlaylistImporter
import com.cadence.music.data.tags.AudioContainerFormat
import com.cadence.music.data.tags.AudioTagCodecRegistry
import com.cadence.music.playback.AudioFidelityInspector
import com.cadence.music.playback.EbuR128LoudnessScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class Wave2PureKotlinSubsystemsTest {

    @Test
    fun playlistFolderRulesBlockCyclesAndCapPinsAtSix() {
        val folders = mapOf(
            "root" to PlaylistFolder("root", "Root", null),
            "child" to PlaylistFolder("child", "Child", "root"),
        )
        assertFalse(PlaylistFolderRules.canSetParent("root", "child", folders))
        assertFalse(PlaylistFolderRules.canSetParent("root", "root", folders))
        assertTrue(PlaylistFolderRules.canSetParent("leaf", "child", folders))

        val pins = PlaylistFolderRules.enforcePinLimit(listOf("1", "2", "3", "4", "5", "6"), "7")
        assertEquals(6, pins.size)
        assertEquals("7", pins.first())
    }

    @Test
    fun ebuR128Measures1kHzSineWaveAccuratelyAndFidelityInspectorIsHonest() {
        // 1 kHz stereo sine at -20 dBFS (peak = 0.1) -> ~-20.0 LUFS (+-0.5 LU)
        val sr = 48_000
        val frames = sr // 1 second
        val pcm = FloatArray(frames * 2)
        val amp = 0.1f
        for (i in 0 until frames) {
            val s = (amp * sin(2.0 * PI * 1000.0 * i / sr)).toFloat()
            pcm[i * 2] = s
            pcm[i * 2 + 1] = s
        }
        val lufs = EbuR128LoudnessScanner.measureIntegratedLufs(pcm, 2, sr)
        assertTrue("Expected ~-20 LUFS for stereo -20 dBFS 1kHz sine, got $lufs", abs(lufs - (-20.0)) < 1.5)

        val report = AudioFidelityInspector.inspect("FLAC", 24, 96_000, 48_000, isBitPerfectUsb = false)
        assertTrue(report.isResampled)
        assertFalse(report.isBitPerfect)
    }

    @Test
    fun tagCodecSniffsMagicBytesAndImporterParsesEmbeds() {
        assertEquals(AudioContainerFormat.FLAC, AudioTagCodecRegistry.sniffFormat("fLaC\u0000\u0000".toByteArray()))
        assertEquals(AudioContainerFormat.OGG, AudioTagCodecRegistry.sniffFormat("OggS\u0000\u0000".toByteArray()))
        assertEquals(AudioContainerFormat.MP4_ALAC, AudioTagCodecRegistry.sniffFormat("\u0000\u0000\u0000\u0018ftypM4A ".toByteArray()))
        assertEquals(AudioContainerFormat.ID3_MP3, AudioTagCodecRegistry.sniffFormat("ID3\u0004\u0000".toByteArray()))

        val spotify = ExternalPlaylistImporter.parseSpotifyEmbedHtml("""{"title":"Blinding Lights","subtitle":"The Weeknd","duration":200040}""")
        assertEquals(1, spotify.size)
        assertEquals("Blinding Lights", spotify[0].title)

        val apple = ExternalPlaylistImporter.parseAppleMusicServerData("""{"name":"Cruel Summer","artistName":"Taylor Swift","durationInMillis":178426}""")
        assertEquals(1, apple.size)
        assertEquals("Taylor Swift", apple[0].artist)
    }
}
