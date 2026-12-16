package com.cadence.music.applemusic

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.cadence.music.playback.CadencePlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppleMusicBridgeSnapshot(
    val active: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val mediaId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val positionElapsedRealtimeMs: Long = 0L,
)

interface AppleMusicCommandHandler {
    fun onPlay()
    fun onPause()
    fun onNext()
    fun onPrevious()
    fun onSeekTo(positionMs: Long)
    fun onStop()
}

/**
 * Process-wide bridge connecting MusicKit WebView playback to Cadence's
 * foreground Media3 MediaSessionService, Android AudioFocus, noisy-output
 * handling, and a screen-off PARTIAL_WAKE_LOCK.
 */
object AppleMusicMediaBridge {
    private const val TAG = "AppleMusicMediaBridge"
    private const val WAKE_LOCK_TAG = "cadence:AppleMusicPlayback"
    private const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L

    private val mutableSnapshot = MutableStateFlow(AppleMusicBridgeSnapshot())
    val snapshot: StateFlow<AppleMusicBridgeSnapshot> = mutableSnapshot.asStateFlow()

    @Volatile
    var commandHandler: AppleMusicCommandHandler? = null

    private var appContext: Context? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus: Boolean = false
    private var pausedByTransientFocusLoss: Boolean = false
    private var noisyReceiverRegistered: Boolean = false

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                if (mutableSnapshot.value.active && mutableSnapshot.value.isPlaying) {
                    Log.i(TAG, "Audio becoming noisy — pausing Apple Music playback")
                    commandHandler?.onPause()
                }
            }
        }
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                pausedByTransientFocusLoss = false
                if (mutableSnapshot.value.active && mutableSnapshot.value.isPlaying) {
                    commandHandler?.onPause()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (mutableSnapshot.value.active && mutableSnapshot.value.isPlaying) {
                    pausedByTransientFocusLoss = true
                    commandHandler?.onPause()
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                if (pausedByTransientFocusLoss && mutableSnapshot.value.active) {
                    pausedByTransientFocusLoss = false
                    commandHandler?.onPlay()
                }
            }
        }
    }

    fun updateState(context: Context, next: AppleMusicBridgeSnapshot) {
        val ctx = context.applicationContext
        appContext = ctx
        val prev = mutableSnapshot.value
        val stamped = next.copy(
            positionElapsedRealtimeMs = SystemClock.elapsedRealtime(),
        )
        mutableSnapshot.value = stamped

        if (stamped.active && (stamped.isPlaying || stamped.isBuffering)) {
            // Do not call requestAudioFocus(ctx) here: Chromium's WebView AudioFocusDelegate
            // already owns AudioFocus for MusicKit <audio>; requesting it again evicts Chromium.
            registerNoisyReceiver(ctx)
            acquireWakeLock(ctx)
        } else {
            releaseWakeLock()
            if (!stamped.active) {
                abandonAudioFocus(ctx)
                unregisterNoisyReceiver(ctx)
            }
        }

        if (stamped.active && (!prev.active || (stamped.isPlaying && !prev.isPlaying))) {
            runCatching {
                val intent = Intent(ctx, CadencePlaybackService::class.java)
                    .setAction(CadencePlaybackService.ACTION_ACTIVATE_APPLE_MUSIC)
                ContextCompat.startForegroundService(ctx, intent)
            }.onFailure { err ->
                Log.w(TAG, "Could not promote CadencePlaybackService to foreground", err)
            }
        }
    }

    fun deactivate() {
        val ctx = appContext
        mutableSnapshot.value = AppleMusicBridgeSnapshot(active = false)
        releaseWakeLock()
        if (ctx != null) {
            abandonAudioFocus(ctx)
            unregisterNoisyReceiver(ctx)
        }
    }

    private fun requestAudioFocus(context: Context) {
        if (hasAudioFocus) return
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
                .also { audioFocusRequest = it }
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        hasAudioFocus = granted
    }

    private fun abandonAudioFocus(context: Context) {
        if (!hasAudioFocus) return
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusListener)
        }
        hasAudioFocus = false
        pausedByTransientFocusLoss = false
    }

    private fun acquireWakeLock(context: Context) {
        runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val lock = wakeLock ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
                setReferenceCounted(false)
                wakeLock = this
            }
            lock.acquire(WAKE_LOCK_TIMEOUT_MS)
        }.onFailure { err ->
            Log.w(TAG, "Unable to acquire screen-off wake lock", err)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
    }

    private fun registerNoisyReceiver(context: Context) {
        if (noisyReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                context,
                becomingNoisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            noisyReceiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver(context: Context) {
        if (!noisyReceiverRegistered) return
        runCatching { context.unregisterReceiver(becomingNoisyReceiver) }
        noisyReceiverRegistered = false
    }
}
