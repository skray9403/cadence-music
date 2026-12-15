package com.cadence.music.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cadence.music.model.AppThemeMode
import com.cadence.music.model.CadencePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cadence_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val NOW_PLAYING_BLUR = floatPreferencesKey("now_playing_blur_strength")
        val APPLE_MUSIC_CROSS_MATCH = booleanPreferencesKey("apple_music_cross_match")
        val USB_DIRECT_AUDIO = booleanPreferencesKey("usb_direct_audio")
        val YT_COOKIE = stringPreferencesKey("yt_cookie")
        val APPLE_MUSIC_TOKEN = stringPreferencesKey("apple_music_token")
        val DSP_CONFIG_JSON = stringPreferencesKey("dsp_config_json")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BREATHING_BACKDROP = booleanPreferencesKey("breathing_backdrop_enabled")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val AUTOPLAY_INFINITY = booleanPreferencesKey("autoplay_infinity")
        val CLEAN_STUDIO_GUARD = booleanPreferencesKey("clean_studio_guard")
        val SMART_CACHE_CAP_GB = intPreferencesKey("smart_cache_cap_gb")
        val JIOSAAVN_UPGRADE = booleanPreferencesKey("jio_saavn_upgrade")
        val SHOW_PLAYER_CODEC_LINE = booleanPreferencesKey("show_player_codec_line")
        val RECENT_SEARCHES_JSON = stringPreferencesKey("recent_searches_json")
        val HIDDEN_HOME_SECTIONS_CSV = stringPreferencesKey("hidden_home_sections_csv")
        val HOME_SECTION_ORDER_CSV = stringPreferencesKey("home_section_order_csv")
        val TIDAL_LOSSLESS_ENABLED = booleanPreferencesKey("tidal_lossless_enabled")
        val QOBUZ_LOSSLESS_ENABLED = booleanPreferencesKey("qobuz_lossless_enabled")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val WIFI_AUDIO_QUALITY = stringPreferencesKey("wifi_audio_quality")
        val CELLULAR_AUDIO_QUALITY = stringPreferencesKey("cellular_audio_quality")
        val SPOTIFY_SPDC_COOKIE = stringPreferencesKey("spotify_spdc_cookie")
        val SEAMLESS_QUALITY_UPGRADE = booleanPreferencesKey("seamless_quality_upgrade")
        val REPLAY_GAIN_MODE = stringPreferencesKey("replay_gain_mode")
        val DISABLE_NORM_ON_SPEAKER = booleanPreferencesKey("disable_norm_on_speaker")
        val FADE_ON_PLAY_PAUSE = booleanPreferencesKey("fade_on_play_pause")
        val SLEEP_TIMER_FADE_OUT = booleanPreferencesKey("sleep_timer_fade_out")
        val STOP_ON_TASK_REMOVED = booleanPreferencesKey("stop_on_task_removed")
        val DONT_REPEAT_SESSION_SONGS = booleanPreferencesKey("dont_repeat_session_songs")
        val PLAY_RESETS_SHUFFLE = booleanPreferencesKey("play_resets_shuffle")
        val SHOW_QUEUE_HISTORY = booleanPreferencesKey("show_queue_history")
        val PLAY_NEXT_ON_SWIPE = booleanPreferencesKey("play_next_on_swipe")
        val HIDE_STATUS_BAR_IN_PLAYER = booleanPreferencesKey("hide_status_bar_in_player")
        val LYRICS_STYLE = stringPreferencesKey("lyrics_style")
        val FILTER_NON_MUSIC_AUDIO = booleanPreferencesKey("filter_non_music_audio")
        val MIN_LOCAL_DURATION_SEC = intPreferencesKey("min_local_duration_sec")
        val SKIP_NOMEDIA_FOLDERS = booleanPreferencesKey("skip_nomedia_folders")
        val HIDE_VIDEOS_FROM_HOME = booleanPreferencesKey("hide_videos_from_home")
        val CONTINUE_TO_NEXT_ALBUM = booleanPreferencesKey("continue_to_next_album")
        val HIDE_SONG_STATUS = booleanPreferencesKey("hide_song_status")
        val PREFER_MUSIC_ONLY_VERSION = booleanPreferencesKey("prefer_music_only_version")
        val SQUARE_VIDEO_THUMBNAILS = booleanPreferencesKey("square_video_thumbnails")
    }

    val preferencesFlow: Flow<CadencePreferences> = context.cadenceDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
        val themeMode = runCatching { AppThemeMode.valueOf(rawTheme) }.getOrDefault(AppThemeMode.SYSTEM)
        CadencePreferences(
            nowPlayingBlurStrength = (prefs[Keys.NOW_PLAYING_BLUR] ?: 0.085f).coerceIn(0.015f, 0.24f),
            appleMusicCrossMatch = prefs[Keys.APPLE_MUSIC_CROSS_MATCH] ?: true,
            usbDirectAudio = prefs[Keys.USB_DIRECT_AUDIO] ?: true,
            ytCookie = prefs[Keys.YT_COOKIE].orEmpty(),
            appleMusicToken = prefs[Keys.APPLE_MUSIC_TOKEN].orEmpty(),
            dspConfigJson = prefs[Keys.DSP_CONFIG_JSON].orEmpty(),
            themeMode = themeMode,
            breathingBackdropEnabled = prefs[Keys.BREATHING_BACKDROP] ?: true,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 12),
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            autoplayInfinity = prefs[Keys.AUTOPLAY_INFINITY] ?: true,
            cleanStudioGuard = prefs[Keys.CLEAN_STUDIO_GUARD] ?: true,
            smartCacheCapGb = (prefs[Keys.SMART_CACHE_CAP_GB] ?: 2).coerceIn(0, 10),
            jioSaavnUpgrade = prefs[Keys.JIOSAAVN_UPGRADE] ?: true,
            showPlayerCodecLine = prefs[Keys.SHOW_PLAYER_CODEC_LINE] ?: false,
            recentSearchesJson = prefs[Keys.RECENT_SEARCHES_JSON].orEmpty(),
            hiddenHomeSectionsCsv = prefs[Keys.HIDDEN_HOME_SECTIONS_CSV].orEmpty(),
            homeSectionOrderCsv = prefs[Keys.HOME_SECTION_ORDER_CSV].orEmpty(),
            tidalLosslessEnabled = prefs[Keys.TIDAL_LOSSLESS_ENABLED] ?: false,
            qobuzLosslessEnabled = prefs[Keys.QOBUZ_LOSSLESS_ENABLED] ?: false,
            skipSilence = prefs[Keys.SKIP_SILENCE] ?: false,
            wifiAudioQuality = prefs[Keys.WIFI_AUDIO_QUALITY] ?: "LOSSLESS",
            cellularAudioQuality = prefs[Keys.CELLULAR_AUDIO_QUALITY] ?: "HIGH",
            spotifySpdcCookie = prefs[Keys.SPOTIFY_SPDC_COOKIE].orEmpty(),
            seamlessQualityUpgrade = prefs[Keys.SEAMLESS_QUALITY_UPGRADE] ?: true,
            replayGainMode = prefs[Keys.REPLAY_GAIN_MODE] ?: "OFF",
            disableNormalizationOnSpeaker = prefs[Keys.DISABLE_NORM_ON_SPEAKER] ?: true,
            fadeOnPlayPause = prefs[Keys.FADE_ON_PLAY_PAUSE] ?: true,
            sleepTimerFadeOut = prefs[Keys.SLEEP_TIMER_FADE_OUT] ?: true,
            stopOnTaskRemoved = prefs[Keys.STOP_ON_TASK_REMOVED] ?: false,
            dontRepeatSessionSongs = prefs[Keys.DONT_REPEAT_SESSION_SONGS] ?: true,
            playResetsShuffle = prefs[Keys.PLAY_RESETS_SHUFFLE] ?: false,
            showQueueHistory = prefs[Keys.SHOW_QUEUE_HISTORY] ?: true,
            playNextOnSwipe = prefs[Keys.PLAY_NEXT_ON_SWIPE] ?: true,
            hideStatusBarInPlayer = prefs[Keys.HIDE_STATUS_BAR_IN_PLAYER] ?: false,
            lyricsStyle = prefs[Keys.LYRICS_STYLE] ?: "RISE_GLOW",
            filterNonMusicAudio = prefs[Keys.FILTER_NON_MUSIC_AUDIO] ?: true,
            minLocalDurationSec = (prefs[Keys.MIN_LOCAL_DURATION_SEC] ?: 30).coerceIn(0, 120),
            skipNomediaFolders = prefs[Keys.SKIP_NOMEDIA_FOLDERS] ?: true,
            hideVideosFromHome = prefs[Keys.HIDE_VIDEOS_FROM_HOME] ?: false,
            continueToNextAlbum = prefs[Keys.CONTINUE_TO_NEXT_ALBUM] ?: true,
            hideSongStatus = prefs[Keys.HIDE_SONG_STATUS] ?: false,
            preferMusicOnlyVersion = prefs[Keys.PREFER_MUSIC_ONLY_VERSION] ?: false,
            squareVideoThumbnails = prefs[Keys.SQUARE_VIDEO_THUMBNAILS] ?: false,
        )
    }

    suspend fun setNowPlayingBlurStrength(strength: Float) {
        context.cadenceDataStore.edit { it[Keys.NOW_PLAYING_BLUR] = strength.coerceIn(0.015f, 0.24f) }
    }

    suspend fun setAppleMusicCrossMatch(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.APPLE_MUSIC_CROSS_MATCH] = enabled }
    }

    suspend fun setUsbDirectAudio(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.USB_DIRECT_AUDIO] = enabled }
    }

    suspend fun setAppleMusicToken(token: String) {
        context.cadenceDataStore.edit { it[Keys.APPLE_MUSIC_TOKEN] = token.trim() }
    }

    suspend fun setYtCookie(cookie: String) {
        context.cadenceDataStore.edit { it[Keys.YT_COOKIE] = cookie }
    }

    suspend fun setDspConfigJson(json: String) {
        context.cadenceDataStore.edit { it[Keys.DSP_CONFIG_JSON] = json }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.cadenceDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setBreathingBackdropEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.BREATHING_BACKDROP] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.cadenceDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12) }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun setAutoplayInfinity(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.AUTOPLAY_INFINITY] = enabled }
    }

    suspend fun setCleanStudioGuard(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.CLEAN_STUDIO_GUARD] = enabled }
    }

    suspend fun setSmartCacheCapGb(gb: Int) {
        context.cadenceDataStore.edit { it[Keys.SMART_CACHE_CAP_GB] = gb.coerceIn(0, 10) }
    }

    suspend fun setJioSaavnUpgrade(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.JIOSAAVN_UPGRADE] = enabled }
    }

    suspend fun setShowPlayerCodecLine(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.SHOW_PLAYER_CODEC_LINE] = enabled }
    }


    suspend fun setRecentSearchesJson(json: String) {
        context.cadenceDataStore.edit { it[Keys.RECENT_SEARCHES_JSON] = json }
    }

    suspend fun setHiddenHomeSectionsCsv(csv: String) {
        context.cadenceDataStore.edit { it[Keys.HIDDEN_HOME_SECTIONS_CSV] = csv }
    }

    suspend fun setHomeSectionOrderCsv(csv: String) {
        context.cadenceDataStore.edit { it[Keys.HOME_SECTION_ORDER_CSV] = csv }
    }

    suspend fun setTidalLosslessEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.TIDAL_LOSSLESS_ENABLED] = enabled }
    }

    suspend fun setQobuzLosslessEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.QOBUZ_LOSSLESS_ENABLED] = enabled }
    }

    suspend fun setSkipSilence(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    }

    suspend fun setWifiAudioQuality(quality: String) {
        context.cadenceDataStore.edit { it[Keys.WIFI_AUDIO_QUALITY] = quality }
    }

    suspend fun setCellularAudioQuality(quality: String) {
        context.cadenceDataStore.edit { it[Keys.CELLULAR_AUDIO_QUALITY] = quality }
    }

    suspend fun setSpotifySpdcCookie(cookie: String) {
        context.cadenceDataStore.edit { it[Keys.SPOTIFY_SPDC_COOKIE] = cookie.trim() }
    }

    suspend fun setSeamlessQualityUpgrade(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.SEAMLESS_QUALITY_UPGRADE] = enabled }
    }

    suspend fun setReplayGainMode(mode: String) {
        context.cadenceDataStore.edit { it[Keys.REPLAY_GAIN_MODE] = mode }
    }

    suspend fun setDisableNormalizationOnSpeaker(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.DISABLE_NORM_ON_SPEAKER] = enabled }
    }

    suspend fun setFadeOnPlayPause(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.FADE_ON_PLAY_PAUSE] = enabled }
    }

    suspend fun setSleepTimerFadeOut(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.SLEEP_TIMER_FADE_OUT] = enabled }
    }

    suspend fun setStopOnTaskRemoved(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.STOP_ON_TASK_REMOVED] = enabled }
    }

    suspend fun setDontRepeatSessionSongs(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.DONT_REPEAT_SESSION_SONGS] = enabled }
    }

    suspend fun setPlayResetsShuffle(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.PLAY_RESETS_SHUFFLE] = enabled }
    }

    suspend fun setShowQueueHistory(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.SHOW_QUEUE_HISTORY] = enabled }
    }

    suspend fun setPlayNextOnSwipe(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.PLAY_NEXT_ON_SWIPE] = enabled }
    }

    suspend fun setHideStatusBarInPlayer(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.HIDE_STATUS_BAR_IN_PLAYER] = enabled }
    }

    suspend fun setLyricsStyle(style: String) {
        context.cadenceDataStore.edit { it[Keys.LYRICS_STYLE] = style }
    }

    suspend fun setFilterNonMusicAudio(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.FILTER_NON_MUSIC_AUDIO] = enabled }
    }

    suspend fun setMinLocalDurationSec(sec: Int) {
        context.cadenceDataStore.edit { it[Keys.MIN_LOCAL_DURATION_SEC] = sec.coerceIn(0, 120) }
    }

    suspend fun setSkipNomediaFolders(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.SKIP_NOMEDIA_FOLDERS] = enabled }
    }

    suspend fun setHideVideosFromHome(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.HIDE_VIDEOS_FROM_HOME] = enabled }
    }


    suspend fun setContinueToNextAlbum(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.CONTINUE_TO_NEXT_ALBUM] = enabled }
    }

    suspend fun setHideSongStatus(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.HIDE_SONG_STATUS] = enabled }
    }

    suspend fun setPreferMusicOnlyVersion(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.PREFER_MUSIC_ONLY_VERSION] = enabled }
    }

    suspend fun setSquareVideoThumbnails(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.SQUARE_VIDEO_THUMBNAILS] = enabled }
    }
}
