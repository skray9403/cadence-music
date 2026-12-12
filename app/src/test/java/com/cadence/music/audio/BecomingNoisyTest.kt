package com.cadence.music.audio

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.PAUSED)
class BecomingNoisyTest {

    @Test
    fun bluetoothDisconnectBroadcast_pausesPlayerImmediately() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val player = ExoPlayer.Builder(context)
            .setLooper(Looper.getMainLooper())
            .setHandleAudioBecomingNoisy(true)
            .build()
        try {
            player.setMediaItem(MediaItem.fromUri("asset:///fixture_44k.wav"))
            player.prepare()
            player.play()
            // Wait for ExoPlayer's internal playback thread to register the AudioBecomingNoisyManager receiver
            val mainLooper = shadowOf(Looper.getMainLooper())
            repeat(5) {
                mainLooper.idle()
                Thread.sleep(50L)
            }

            context.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
            // First idle dispatches BroadcastReceiver; subsequent idles execute AudioBecomingNoisyManager's posted Runnable
            repeat(5) {
                mainLooper.idle()
                Thread.sleep(50L)
            }

            assertFalse("Player did not pause on ACTION_AUDIO_BECOMING_NOISY", player.playWhenReady)
        } finally {
            player.release()
        }
    }
}
