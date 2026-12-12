package com.cadence.music.applemusic

import android.content.Context

/**
 * Stores only the Wrapper server URL. Apple credentials and playback tokens
 * remain owned by Wrapper and are never saved by Cadence.
 */
object AppleMusicWrapperSettings {
    private const val PREFERENCES = "apple_music_settings"
    private const val BASE_URL_KEY = "wrapper_base_url"
    const val DEFAULT_BASE_URL = "http://127.0.0.1:8080"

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

    fun createClient(context: Context): AppleMusicWrapperClient =
        AppleMusicWrapperClient(getBaseUrl(context))
}
