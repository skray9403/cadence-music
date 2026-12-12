package com.cadence.music.audio

import android.content.ComponentName
import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cadence.music.playback.CadencePlaybackService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class Media3IntegrationTest {

    private lateinit var context: Context
    private lateinit var audioManager: AudioManager
    private lateinit var controllerA: MediaController
    private lateinit var controllerB: MediaController

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        audioManager = context.getSystemService(AudioManager::class.java)
        val token = SessionToken(context, ComponentName(context, CadencePlaybackService::class.java))
        controllerA = MediaController.Builder(context, token).buildAsync().get(5, TimeUnit.SECONDS)
        controllerB = MediaController.Builder(context, token).buildAsync().get(5, TimeUnit.SECONDS)
        runOnMain {
            controllerA.setMediaItems(
                listOf(
                    MediaItem.Builder().setMediaId("track_0").setUri("asset:///fixture_44k.wav").build(),
                    MediaItem.Builder().setMediaId("track_1").setUri("asset:///fixture_96k.wav").build(),
                    MediaItem.Builder().setMediaId("track_2").setUri("asset:///fixture_alt.wav").build(),
                ),
            )
            controllerA.prepare()
            controllerA.play()
        }
        waitUntil { controllerA.isPlaying }
    }

    @After
    fun tearDown() {
        runOnMain {
            controllerA.stop()
            controllerA.release()
            controllerB.release()
        }
    }

    @Test
    fun transientAudioFocus_ducksAndPauses_thenRecoversCleanly() {
        val duckRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                PlatformAudioAttributes.Builder()
                    .setUsage(PlatformAudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(PlatformAudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener { }
            .build()
        assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, audioManager.requestAudioFocus(duckRequest))
        waitUntil { controllerA.volume < 0.9f }
        assertTrue(controllerA.playWhenReady)

        audioManager.abandonAudioFocusRequest(duckRequest)
        waitUntil { controllerA.volume >= 0.99f }

        val callRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                PlatformAudioAttributes.Builder()
                    .setUsage(PlatformAudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .build(),
            )
            .setOnAudioFocusChangeListener { }
            .build()
        assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, audioManager.requestAudioFocus(callRequest))
        waitUntil { !controllerA.playWhenReady }

        audioManager.abandonAudioFocusRequest(callRequest)
        waitUntil { controllerA.playWhenReady }
    }

    @Test
    fun externalControllerCommands_syncImmediatelyAcrossClients() {
        runOnMain {
            controllerB.seekToNextMediaItem()
            controllerB.seekTo(500L)
        }
        waitUntil { controllerA.currentMediaItemIndex == 1 }
        assertEquals(controllerB.currentMediaItem?.mediaId, controllerA.currentMediaItem?.mediaId)
        assertTrue(controllerA.currentPosition >= 400L)

        runOnMain { controllerB.pause() }
        waitUntil { !controllerA.playWhenReady }
        assertFalse(controllerA.isPlaying)
    }

    @Test
    fun rapidTapAndShuffleSpam_maintainsConsistentPlayerState() {
        repeat(20) { i ->
            runOnMain {
                if (i % 3 == 0) controllerA.shuffleModeEnabled = !controllerA.shuffleModeEnabled
                controllerA.seekToNextMediaItem()
                controllerA.seekTo((i * 50L).coerceAtMost(1_500L))
            }
            Thread.sleep(30L)
        }
        waitUntil(timeoutMs = 5_000L) { controllerA.playbackState == Player.STATE_READY }
        assertEquals(controllerA.currentMediaItem?.mediaId, controllerB.currentMediaItem?.mediaId)
        assertTrue(controllerA.currentPosition >= 0L)
    }

    private fun runOnMain(block: () -> Unit) =
        InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    private fun waitUntil(timeoutMs: Long = 3_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            var met = false
            runOnMain { met = condition() }
            if (met) return
            Thread.sleep(50L)
        }
        throw AssertionError("Condition not met within ${timeoutMs}ms")
    }
}
