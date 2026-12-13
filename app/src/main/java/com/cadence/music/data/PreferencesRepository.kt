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
import com.cadence.music.model.RecentSearchEntry
import kotlinx.coroutines.flow.Flow
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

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
        val AUTO_DOWNLOAD_ON_PLAY = booleanPreferencesKey("auto_download_on_play")
        val EXPORT_TO_MUSIC_FOLDER = booleanPreferencesKey("export_to_music_folder")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
    }

    val preferencesFlow: Flow<CadencePreferences> = context.cadenceDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
        val themeMode = runCatching { AppThemeMode.valueOf(rawTheme) }.getOrDefault(AppThemeMode.SYSTEM)
        CadencePreferences(
            nowPlayingBlurStrength = (prefs[Keys.NOW_PLAYING_BLUR] ?: 0.085f).coerceIn(0.015f, 0.24f),
            appleMusicCrossMatch = prefs[Keys.APPLE_MUSIC_CROSS_MATCH] ?: true,
            usbDirectAudio = prefs[Keys.USB_DIRECT_AUDIO] ?: true,
            ytCookie = KeystoreSecretBox.decrypt(prefs[Keys.YT_COOKIE].orEmpty()),
            appleMusicToken = KeystoreSecretBox.decrypt(prefs[Keys.APPLE_MUSIC_TOKEN].orEmpty()),
            dspConfigJson = prefs[Keys.DSP_CONFIG_JSON].orEmpty(),
            themeMode = themeMode,
            breathingBackdropEnabled = prefs[Keys.BREATHING_BACKDROP] ?: true,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 12),
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            autoplayInfinity = prefs[Keys.AUTOPLAY_INFINITY] ?: true,
            cleanStudioGuard = prefs[Keys.CLEAN_STUDIO_GUARD] ?: true,
            smartCacheCapGb = (prefs[Keys.SMART_CACHE_CAP_GB] ?: 2).coerceIn(0, 10),
            autoDownloadOnPlay = prefs[Keys.AUTO_DOWNLOAD_ON_PLAY] ?: true,
            exportDownloadsToMusicFolder = prefs[Keys.EXPORT_TO_MUSIC_FOLDER] ?: true,
            searchHistoryRaw = prefs[Keys.SEARCH_HISTORY].orEmpty(),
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
        val clean = token.trim()
        context.cadenceDataStore.edit { it[Keys.APPLE_MUSIC_TOKEN] = KeystoreSecretBox.encrypt(clean) }
    }

    suspend fun setYtCookie(cookie: String) {
        context.cadenceDataStore.edit { it[Keys.YT_COOKIE] = KeystoreSecretBox.encrypt(cookie) }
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

    suspend fun setAutoDownloadOnPlay(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.AUTO_DOWNLOAD_ON_PLAY] = enabled }
    }

    suspend fun setExportDownloadsToMusicFolder(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.EXPORT_TO_MUSIC_FOLDER] = enabled }
    }

    suspend fun addSearchHistory(query: String) {
        val clean = query.trim().replace("\n", " ")
        if (clean.length < 2) return
        addRecentSearch(RecentSearchEntry(type = "QUERY", targetId = clean, title = clean))
    }

    suspend fun addRecentSearch(entry: RecentSearchEntry) {
        if (entry.title.isBlank() || entry.targetId.isBlank()) return
        val key = "${entry.type}:${entry.targetId.lowercase()}"
        context.cadenceDataStore.edit { prefs ->
            val existing = prefs[Keys.SEARCH_HISTORY].orEmpty()
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { RecentSearchEntry.decode(it) }
                .filterNot { "${it.type}:${it.targetId.lowercase()}" == key }
            val updated = (listOf(entry) + existing).take(15).joinToString("\n") { it.encode() }
            prefs[Keys.SEARCH_HISTORY] = updated
        }
    }

    suspend fun removeSearchHistory(keyOrTitle: String) {
        val target = keyOrTitle.trim()
        context.cadenceDataStore.edit { prefs ->
            val updated = prefs[Keys.SEARCH_HISTORY].orEmpty()
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { RecentSearchEntry.decode(it) }
                .filterNot {
                    "${it.type}:${it.targetId}".equals(target, ignoreCase = true) ||
                        it.title.equals(target, ignoreCase = true)
                }
                .joinToString("\n") { it.encode() }
            prefs[Keys.SEARCH_HISTORY] = updated
        }
    }

    suspend fun clearSearchHistory() {
        context.cadenceDataStore.edit { prefs ->
            prefs[Keys.SEARCH_HISTORY] = ""
        }
    }
}

private object KeystoreSecretBox {
    private const val PROVIDER = "AndroidKeyStore"
    private const val ALIAS = "cadence_secret_prefs_v1"
    private const val PREFIX = "enc:v1:"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun encrypt(plaintext: String): String {
        if (plaintext.isBlank()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ct.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ct, 0, combined, iv.size, ct.size)
            PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrElse { plaintext }
    }

    fun decrypt(stored: String): String {
        if (stored.isBlank()) return ""
        if (!stored.startsWith(PREFIX)) return stored // Seamless migration for legacy plaintext cookies
        return runCatching {
            val raw = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
            if (raw.size <= 12) return ""
            val iv = raw.copyOfRange(0, 12)
            val ct = raw.copyOfRange(12, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrDefault("")
    }
}
