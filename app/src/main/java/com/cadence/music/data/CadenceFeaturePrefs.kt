package com.cadence.music.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight persisted preferences for Spatial Audio, Video in Mini Player,
 * and granular YouTube Music / Apple Music source sub-toggles.
 * Kept outside Compose/PlayerPreferences stability baselines.
 */
object CadenceFeaturePrefs {
    private const val PREFS_NAME = "cadence_feature_prefs"

    private const val KEY_SPATIAL_AUDIO = "spatial_audio_enabled"
    private const val KEY_VIDEO_MINI_PLAYER = "video_in_mini_player"

    private const val KEY_YT_HOME = "yt_source_home"
    private const val KEY_YT_SEARCH = "yt_source_search"
    private const val KEY_YT_RADIO = "yt_source_radio"
    private const val KEY_YT_VIDEO = "yt_source_music_videos"

    private const val KEY_APPLE_HOME = "apple_source_home"
    private const val KEY_APPLE_SEARCH = "apple_source_search"
    private const val KEY_APPLE_LYRICS = "apple_source_lyrics"

    private val _spatialAudioEnabled = MutableStateFlow(false)
    val spatialAudioEnabled: StateFlow<Boolean> = _spatialAudioEnabled.asStateFlow()

    private val _videoInMiniPlayer = MutableStateFlow(false)
    val videoInMiniPlayer: StateFlow<Boolean> = _videoInMiniPlayer.asStateFlow()

    private val _ytHomeEnabled = MutableStateFlow(true)
    val ytHomeEnabled: StateFlow<Boolean> = _ytHomeEnabled.asStateFlow()

    private val _ytSearchEnabled = MutableStateFlow(true)
    val ytSearchEnabled: StateFlow<Boolean> = _ytSearchEnabled.asStateFlow()

    private val _ytRadioEnabled = MutableStateFlow(true)
    val ytRadioEnabled: StateFlow<Boolean> = _ytRadioEnabled.asStateFlow()

    private val _ytMusicVideosEnabled = MutableStateFlow(true)
    val ytMusicVideosEnabled: StateFlow<Boolean> = _ytMusicVideosEnabled.asStateFlow()

    private val _appleHomeEnabled = MutableStateFlow(true)
    val appleHomeEnabled: StateFlow<Boolean> = _appleHomeEnabled.asStateFlow()

    private val _appleSearchEnabled = MutableStateFlow(true)
    val appleSearchEnabled: StateFlow<Boolean> = _appleSearchEnabled.asStateFlow()

    private val _appleLyricsEnabled = MutableStateFlow(true)
    val appleLyricsEnabled: StateFlow<Boolean> = _appleLyricsEnabled.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _spatialAudioEnabled.value = sp.getBoolean(KEY_SPATIAL_AUDIO, false)
            _videoInMiniPlayer.value = sp.getBoolean(KEY_VIDEO_MINI_PLAYER, false)
            _ytHomeEnabled.value = sp.getBoolean(KEY_YT_HOME, true)
            _ytSearchEnabled.value = sp.getBoolean(KEY_YT_SEARCH, true)
            _ytRadioEnabled.value = sp.getBoolean(KEY_YT_RADIO, true)
            _ytMusicVideosEnabled.value = sp.getBoolean(KEY_YT_VIDEO, true)
            _appleHomeEnabled.value = sp.getBoolean(KEY_APPLE_HOME, true)
            _appleSearchEnabled.value = sp.getBoolean(KEY_APPLE_SEARCH, true)
            _appleLyricsEnabled.value = sp.getBoolean(KEY_APPLE_LYRICS, true)
            loaded = true
        }
    }

    private fun setBool(context: Context, key: String, flow: MutableStateFlow<Boolean>, value: Boolean) {
        flow.value = value
        loaded = true
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(key, value)
            .apply()
    }

    fun setSpatialAudio(context: Context, enabled: Boolean) = setBool(context, KEY_SPATIAL_AUDIO, _spatialAudioEnabled, enabled)
    fun setVideoInMiniPlayer(context: Context, enabled: Boolean) = setBool(context, KEY_VIDEO_MINI_PLAYER, _videoInMiniPlayer, enabled)
    fun setYtHome(context: Context, enabled: Boolean) = setBool(context, KEY_YT_HOME, _ytHomeEnabled, enabled)
    fun setYtSearch(context: Context, enabled: Boolean) = setBool(context, KEY_YT_SEARCH, _ytSearchEnabled, enabled)
    fun setYtRadio(context: Context, enabled: Boolean) = setBool(context, KEY_YT_RADIO, _ytRadioEnabled, enabled)
    fun setYtMusicVideos(context: Context, enabled: Boolean) = setBool(context, KEY_YT_VIDEO, _ytMusicVideosEnabled, enabled)
    fun setAppleHome(context: Context, enabled: Boolean) = setBool(context, KEY_APPLE_HOME, _appleHomeEnabled, enabled)
    fun setAppleSearch(context: Context, enabled: Boolean) = setBool(context, KEY_APPLE_SEARCH, _appleSearchEnabled, enabled)
    fun setAppleLyrics(context: Context, enabled: Boolean) = setBool(context, KEY_APPLE_LYRICS, _appleLyricsEnabled, enabled)
}
