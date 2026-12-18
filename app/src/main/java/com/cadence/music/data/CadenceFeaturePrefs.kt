package com.cadence.music.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight persisted preferences for Spatial Audio, Video in Mini Player,
 * Wait-for-Best-Source pre-resolution, Blocked Artists, Home shelf customization,
 * and granular YouTube Music / Apple Music source sub-toggles.
 * Kept outside Compose/PlayerPreferences stability baselines.
 */
object CadenceFeaturePrefs {
    private const val PREFS_NAME = "cadence_feature_prefs"

    private const val KEY_SPATIAL_AUDIO = "spatial_audio_enabled"
    private const val KEY_VIDEO_MINI_PLAYER = "video_in_mini_player"
    private const val KEY_WAIT_FOR_BEST_SOURCE = "wait_for_best_source"
    private const val KEY_PREFER_ONLINE_LOSSLESS = "prefer_online_lossless_over_downloads"
    private const val KEY_BLOCKED_ARTISTS = "blocked_artists"
    private const val KEY_HIDDEN_HOME_SHELVES = "hidden_home_shelves"
    private const val KEY_HOME_SHELF_ORDER = "home_shelf_order"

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

    private val _waitForBestSource = MutableStateFlow(true)
    val waitForBestSource: StateFlow<Boolean> = _waitForBestSource.asStateFlow()

    private val _preferOnlineLosslessOverDownloads = MutableStateFlow(false)
    val preferOnlineLosslessOverDownloads: StateFlow<Boolean> = _preferOnlineLosslessOverDownloads.asStateFlow()

    private val _blockedArtists = MutableStateFlow<Set<String>>(emptySet())
    val blockedArtists: StateFlow<Set<String>> = _blockedArtists.asStateFlow()

    private val _hiddenHomeShelves = MutableStateFlow<Set<String>>(emptySet())
    val hiddenHomeShelves: StateFlow<Set<String>> = _hiddenHomeShelves.asStateFlow()

    private val _homeShelfOrder = MutableStateFlow<List<String>>(emptyList())
    val homeShelfOrder: StateFlow<List<String>> = _homeShelfOrder.asStateFlow()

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
            _waitForBestSource.value = sp.getBoolean(KEY_WAIT_FOR_BEST_SOURCE, true)
            _preferOnlineLosslessOverDownloads.value = sp.getBoolean(KEY_PREFER_ONLINE_LOSSLESS, false)
            _blockedArtists.value = sp.getStringSet(KEY_BLOCKED_ARTISTS, emptySet())?.toSet().orEmpty()
            _hiddenHomeShelves.value = sp.getStringSet(KEY_HIDDEN_HOME_SHELVES, emptySet())?.toSet().orEmpty()
            _homeShelfOrder.value = sp.getString(KEY_HOME_SHELF_ORDER, "")
                .orEmpty()
                .split("|")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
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
    fun setWaitForBestSource(context: Context, enabled: Boolean) = setBool(context, KEY_WAIT_FOR_BEST_SOURCE, _waitForBestSource, enabled)
    fun setPreferOnlineLosslessOverDownloads(context: Context, enabled: Boolean) = setBool(context, KEY_PREFER_ONLINE_LOSSLESS, _preferOnlineLosslessOverDownloads, enabled)
    fun setYtHome(context: Context, enabled: Boolean) = setBool(context, KEY_YT_HOME, _ytHomeEnabled, enabled)
    fun setYtSearch(context: Context, enabled: Boolean) = setBool(context, KEY_YT_SEARCH, _ytSearchEnabled, enabled)
    fun setYtRadio(context: Context, enabled: Boolean) = setBool(context, KEY_YT_RADIO, _ytRadioEnabled, enabled)
    fun setYtMusicVideos(context: Context, enabled: Boolean) = setBool(context, KEY_YT_VIDEO, _ytMusicVideosEnabled, enabled)
    fun setAppleHome(context: Context, enabled: Boolean) = setBool(context, KEY_APPLE_HOME, _appleHomeEnabled, enabled)
    fun setAppleSearch(context: Context, enabled: Boolean) = setBool(context, KEY_APPLE_SEARCH, _appleSearchEnabled, enabled)
    fun setAppleLyrics(context: Context, enabled: Boolean) = setBool(context, KEY_APPLE_LYRICS, _appleLyricsEnabled, enabled)

    fun normalizeArtistKey(artist: String): String =
        artist.split(",", "&", " feat.", " ft.", " x ", "·")
            .firstOrNull()
            .orEmpty()
            .trim()
            .lowercase()

    fun isArtistBlocked(artist: String): Boolean {
        val blocked = _blockedArtists.value
        if (blocked.isEmpty() || artist.isBlank()) return false
        val full = artist.trim().lowercase()
        val primary = normalizeArtistKey(artist)
        return full in blocked || (primary.isNotEmpty() && primary in blocked)
    }

    fun blockArtist(context: Context, artist: String) {
        val key = normalizeArtistKey(artist).ifBlank { artist.trim().lowercase() }
        if (key.isBlank()) return
        val next = _blockedArtists.value + key
        _blockedArtists.value = next
        loaded = true
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_BLOCKED_ARTISTS, next)
            .apply()
    }

    fun unblockArtist(context: Context, artistKey: String) {
        val key = artistKey.trim().lowercase()
        val next = _blockedArtists.value - key
        _blockedArtists.value = next
        loaded = true
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_BLOCKED_ARTISTS, next)
            .apply()
    }

    fun toggleHomeShelf(context: Context, shelfTitle: String) {
        val key = shelfTitle.trim().lowercase()
        if (key.isBlank()) return
        val cur = _hiddenHomeShelves.value
        val next = if (key in cur) cur - key else cur + key
        _hiddenHomeShelves.value = next
        loaded = true
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_HIDDEN_HOME_SHELVES, next)
            .apply()
    }

    fun moveHomeShelf(context: Context, shelfTitle: String, delta: Int, allTitles: List<String>) {
        val normalizedAll = allTitles.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
        val existing = _homeShelfOrder.value.filter { it in normalizedAll }
        val merged = (existing + normalizedAll.filterNot { it in existing }).toMutableList()
        val key = shelfTitle.trim().lowercase()
        val idx = merged.indexOf(key)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, merged.lastIndex)
        if (target == idx) return
        merged.add(target, merged.removeAt(idx))
        _homeShelfOrder.value = merged
        loaded = true
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HOME_SHELF_ORDER, merged.joinToString("|"))
            .apply()
    }
}
