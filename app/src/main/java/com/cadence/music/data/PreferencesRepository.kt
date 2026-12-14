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
        val ANIMATED_COVER_ON_CELLULAR = booleanPreferencesKey("animated_cover_on_cellular")
        val RECENT_SEARCHES_JSON = stringPreferencesKey("recent_searches_json")
        val HIDDEN_HOME_SECTIONS_CSV = stringPreferencesKey("hidden_home_sections_csv")
        val HOME_SECTION_ORDER_CSV = stringPreferencesKey("home_section_order_csv")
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
            animatedCoverOnCellular = prefs[Keys.ANIMATED_COVER_ON_CELLULAR] ?: false,
            recentSearchesJson = prefs[Keys.RECENT_SEARCHES_JSON].orEmpty(),
            hiddenHomeSectionsCsv = prefs[Keys.HIDDEN_HOME_SECTIONS_CSV].orEmpty(),
            homeSectionOrderCsv = prefs[Keys.HOME_SECTION_ORDER_CSV].orEmpty(),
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

    suspend fun setAnimatedCoverOnCellular(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.ANIMATED_COVER_ON_CELLULAR] = enabled }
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
}
