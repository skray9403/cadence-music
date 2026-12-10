package com.cadence.music.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
        val DSP_CONFIG_JSON = stringPreferencesKey("dsp_config_json")
    }

    val preferencesFlow: Flow<CadencePreferences> = context.cadenceDataStore.data.map { prefs ->
        CadencePreferences(
            nowPlayingBlurStrength = (prefs[Keys.NOW_PLAYING_BLUR] ?: 0.085f).coerceIn(0.015f, 0.24f),
            appleMusicCrossMatch = prefs[Keys.APPLE_MUSIC_CROSS_MATCH] ?: true,
            usbDirectAudio = prefs[Keys.USB_DIRECT_AUDIO] ?: true,
            ytCookie = prefs[Keys.YT_COOKIE].orEmpty(),
            dspConfigJson = prefs[Keys.DSP_CONFIG_JSON].orEmpty(),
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

    suspend fun setYtCookie(cookie: String) {
        context.cadenceDataStore.edit { it[Keys.YT_COOKIE] = cookie }
    }

    suspend fun setDspConfigJson(json: String) {
        context.cadenceDataStore.edit { it[Keys.DSP_CONFIG_JSON] = json }
    }
}
