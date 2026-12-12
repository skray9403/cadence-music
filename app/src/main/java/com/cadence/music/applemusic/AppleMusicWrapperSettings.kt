package com.cadence.music.applemusic

import android.content.Context

/**
 * Stores only the Wrapper server URL. Apple credentials and playback tokens
 * remain owned by Wrapper and are never saved by Cadence.
 */
object AppleMusicWrapperSettings {
    private const val PREFERENCES = "apple_music_settings"
    private const val BASE_URL_KEY = "wrapper_base_url"
    private const val CONNECTED_KEY = "wrapper_connected"
    const val DEFAULT_BASE_URL = "http://localhost:8080"

    fun getBaseUrl(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getString(BASE_URL_KEY, DEFAULT_BASE_URL)
            ?: DEFAULT_BASE_URL

    fun setBaseUrl(context: Context, value: String) {
        // Constructor validation rejects remote cleartext HTTP and URLs with
        // embedded credentials before persisting anything.
        AppleMusicWrapperClient(value).close()
        context.applicationContext
            .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(BASE_URL_KEY, value.trim().trimEnd('/'))
            .apply()
    }

    fun isConnected(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getBoolean(CONNECTED_KEY, false)

    fun setConnected(context: Context, connected: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CONNECTED_KEY, connected)
            .apply()
    }

    fun createClient(context: Context): AppleMusicWrapperClient =
        AppleMusicWrapperClient(getBaseUrl(context))
}
