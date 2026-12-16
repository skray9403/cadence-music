package com.cadence.music.applemusic

import com.druware.musickit.DeveloperToken
import com.druware.musickit.DeveloperTokenProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.Base64

/**
 * MusicDL-style developer-token discovery.
 *
 * Apple Music's own website ships the currently accepted short-lived
 * developer JWT in its web bundle. Cadence reads that public web asset at
 * runtime rather than asking the user for a Team ID, Key ID or .p8 private key.
 *
 * This is intentionally only a token provider. The user's media-user-token
 * cookie is stored separately and is never logged or placed in this class.
 */
class AppleMusicWebTokenProvider : DeveloperTokenProvider {
    private val mutex = Mutex()
    @Volatile private var cached: DeveloperToken? = null

    override suspend fun getToken(forceRefresh: Boolean): DeveloperToken {
        mutex.lock()
        try {
            return withContext(Dispatchers.IO) {
                val now = Instant.now()
                cached?.takeIf { !forceRefresh && it.expiresAt.isAfter(now.plusSeconds(90)) }
                    ?.let { return@withContext it }

                val jwt = try {
                    fetchFreshJwt()
                } catch (io: java.io.IOException) {
                    kotlinx.coroutines.delay(300L)
                    try {
                        fetchFreshJwt()
                    } catch (retryError: java.io.IOException) {
                        cached?.takeIf { it.expiresAt.isAfter(now) }?.let { return@withContext it }
                        throw retryError
                    }
                }

                val expiry = runCatching {
                    val payload = jwt.split('.')[1]
                    val decoded = String(Base64.getUrlDecoder().decode(payload), Charsets.UTF_8)
                    Json.parseToJsonElement(decoded).jsonObject["exp"]?.jsonPrimitive?.longOrNull
                }.getOrNull()?.let(Instant::ofEpochSecond) ?: now.plusSeconds(DEFAULT_TOKEN_LIFETIME_SECONDS)

                require(expiry.isAfter(now.plusSeconds(60))) {
                    "Apple Music returned a web token that is already expired."
                }
                DeveloperToken(jwt, expiry).also { cached = it }
            }
        } finally {
            mutex.unlock()
        }
    }

    override fun invalidate() {
        cached = null
    }

    private fun fetchFreshJwt(): String {
        val homepage = getText("$MUSIC_HOME/?l=en-US")
        val assetPath = ASSET_PATH.find(homepage)?.groupValues?.getOrNull(1)
            ?: throw IllegalStateException("Apple Music did not publish its web JavaScript asset path.")
        val assetUrl = if (assetPath.startsWith("http")) assetPath else "$MUSIC_HOME$assetPath"
        val bundle = getText(assetUrl)
        return TOKEN.find(bundle)?.groupValues?.getOrNull(1)
            ?: throw IllegalStateException("Could not locate the current Apple Music web token.")
    }

    private fun getText(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "*/*")
            connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            connection.setRequestProperty("Origin", MUSIC_HOME)
            connection.setRequestProperty("Referer", "$MUSIC_HOME/")
            connection.setRequestProperty("User-Agent", USER_AGENT)

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            check(status in 200..299) {
                "Apple Music web token request failed (HTTP $status)."
            }
            return body
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val MUSIC_HOME = "https://music.apple.com"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 25_000
        const val DEFAULT_TOKEN_LIFETIME_SECONDS = 50L * 60L
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
        val ASSET_PATH = Regex("""["']?(/assets/index[~-][^/"']+\.js)["']?""")
        val TOKEN = Regex("""["'](eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+)["']""")
    }
}
