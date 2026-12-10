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
import com.cadence.music.model.DockStyle
import com.cadence.music.model.MotionPreset
import com.cadence.music.model.PunchHoleMode
import com.cadence.music.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cadence_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DOCK_STYLE = stringPreferencesKey("dock_style")
        val PUNCH_HOLE_MODE = stringPreferencesKey("punch_hole_mode")
        val MOTION_PRESET = stringPreferencesKey("motion_preset")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val NOW_PLAYING_BLUR = floatPreferencesKey("now_playing_blur_strength")
    }

    val preferencesFlow: Flow<CadencePreferences> = context.cadenceDataStore.data.map { prefs ->
        CadencePreferences(
            dockStyle = prefs[Keys.DOCK_STYLE]
                ?.let { runCatching { DockStyle.valueOf(it) }.getOrNull() }
                ?: DockStyle.SCROLL_MORPH,
            punchHoleMode = prefs[Keys.PUNCH_HOLE_MODE]
                ?.let { runCatching { PunchHoleMode.valueOf(it) }.getOrNull() }
                ?: PunchHoleMode.HALO_RING,
            motionPreset = prefs[Keys.MOTION_PRESET]
                ?.let { runCatching { MotionPreset.valueOf(it) }.getOrNull() }
                ?: MotionPreset.EXPRESSIVE,
            themePreference = prefs[Keys.THEME_PREFERENCE]
                ?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
                ?: ThemePreference.SYSTEM,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            nowPlayingBlurStrength = (prefs[Keys.NOW_PLAYING_BLUR] ?: 0.085f).coerceIn(0.015f, 0.24f)
        )
    }

    suspend fun setDockStyle(style: DockStyle) {
        context.cadenceDataStore.edit { it[Keys.DOCK_STYLE] = style.name }
    }

    suspend fun setPunchHoleMode(mode: PunchHoleMode) {
        context.cadenceDataStore.edit { it[Keys.PUNCH_HOLE_MODE] = mode.name }
    }

    suspend fun setMotionPreset(preset: MotionPreset) {
        context.cadenceDataStore.edit { it[Keys.MOTION_PRESET] = preset.name }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.cadenceDataStore.edit { it[Keys.THEME_PREFERENCE] = theme.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setNowPlayingBlurStrength(strength: Float) {
        context.cadenceDataStore.edit { it[Keys.NOW_PLAYING_BLUR] = strength.coerceIn(0.015f, 0.24f) }
    }
}
