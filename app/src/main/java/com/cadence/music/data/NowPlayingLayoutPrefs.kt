package com.cadence.music.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight persisted preference for Now Playing visual layout skin
 * ("DEFAULT", "POSTER", or "VINYL").
 * Kept outside Compose/PlayerPreferences stability baselines so opting into
 * alternate skins has zero runtime overhead.
 */
object NowPlayingLayoutPrefs {
    const val LAYOUT_DEFAULT = "DEFAULT"
    const val LAYOUT_POSTER = "POSTER"
    const val LAYOUT_VINYL = "VINYL"

    private const val PREFS_NAME = "cadence_ui_prefs"
    private const val KEY_LAYOUT = "now_playing_layout"

    private val _layout = MutableStateFlow(LAYOUT_DEFAULT)
    val layout: StateFlow<String> = _layout.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val saved = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAYOUT, LAYOUT_DEFAULT)
            _layout.value = normalize(saved)
            loaded = true
        }
    }

    fun setLayout(context: Context, value: String) {
        val normalized = normalize(value)
        _layout.value = normalized
        loaded = true
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAYOUT, normalized)
            .apply()
    }

    fun displayName(value: String): String = when (normalize(value)) {
        LAYOUT_POSTER -> "Poster"
        LAYOUT_VINYL -> "Vinyl"
        else -> "Default"
    }

    private fun normalize(value: String?): String = when (value?.uppercase()) {
        LAYOUT_POSTER -> LAYOUT_POSTER
        LAYOUT_VINYL -> LAYOUT_VINYL
        else -> LAYOUT_DEFAULT
    }
}
