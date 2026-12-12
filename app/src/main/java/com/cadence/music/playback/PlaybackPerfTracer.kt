package com.cadence.music.playback

import android.os.Build
import android.os.Trace
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Emits Perfetto async & sync trace slices queried by perfetto/audio_latency_audit.sql:
 *  - AudioLatency:TapToFirstFrame (async process_track)
 *  - Media3:TapToIsPlaying        (async process_track)
 *  - Media3:StateBuffering        (async process_track)
 *  - Media3:AudioUnderrun         (sync thread_track)
 */
object PlaybackPerfTracer {
    private const val COOKIE_TAP_TO_FIRST_FRAME = 1001
    private const val COOKIE_TAP_TO_IS_PLAYING = 1002
    private const val COOKIE_STATE_BUFFERING = 1003

    private val tapToFirstFrameOpen = AtomicBoolean(false)
    private val tapToIsPlayingOpen = AtomicBoolean(false)
    private val bufferingOpen = AtomicBoolean(false)

    fun onPlayTapped() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (tapToFirstFrameOpen.compareAndSet(false, true)) {
                Trace.beginAsyncSection("AudioLatency:TapToFirstFrame", COOKIE_TAP_TO_FIRST_FRAME)
            }
            if (tapToIsPlayingOpen.compareAndSet(false, true)) {
                Trace.beginAsyncSection("Media3:TapToIsPlaying", COOKIE_TAP_TO_IS_PLAYING)
            }
        }
    }

    fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (tapToIsPlayingOpen.compareAndSet(true, false)) {
                Trace.endAsyncSection("Media3:TapToIsPlaying", COOKIE_TAP_TO_IS_PLAYING)
            }
        }
    }

    fun onAudioFirstFrameOrAdvance() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (tapToFirstFrameOpen.compareAndSet(true, false)) {
                Trace.endAsyncSection("AudioLatency:TapToFirstFrame", COOKIE_TAP_TO_FIRST_FRAME)
            }
        }
    }

    fun onBufferingChanged(isBuffering: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (isBuffering) {
                if (bufferingOpen.compareAndSet(false, true)) {
                    Trace.beginAsyncSection("Media3:StateBuffering", COOKIE_STATE_BUFFERING)
                }
            } else if (bufferingOpen.compareAndSet(true, false)) {
                Trace.endAsyncSection("Media3:StateBuffering", COOKIE_STATE_BUFFERING)
            }
        }
    }

    fun onAudioUnderrun() {
        Trace.beginSection("Media3:AudioUnderrun")
        Trace.endSection()
    }
}
