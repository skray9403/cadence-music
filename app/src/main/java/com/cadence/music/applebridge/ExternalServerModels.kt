package com.cadence.music.applebridge

import java.net.URLEncoder
import java.security.MessageDigest

enum class ExternalServerType {
    OPENSUBSONIC_NAVIDROME,
    JELLYFIN,
}

data class ExternalServerConfig(
    val id: String,
    val displayName: String,
    val type: ExternalServerType,
    val baseUrl: String,
    val username: String,
    val passwordOrApiKey: String,
    val clientName: String = "Cadence",
    val allowTranscoding: Boolean = false,
    val maxBitRateKbps: Int? = null,
) {
    fun normalizedBaseUrl(): String = baseUrl.trim().trimEnd('/')
}

object ExternalServerAuth {
    const val OPENSUBSONIC_API_VERSION = "1.16.1"

    fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (b in digest) {
                val hex = (b.toInt() and 0xFF).toString(16)
                if (hex.length == 1) append('0')
                append(hex)
            }
        }
    }

    /**
     * Pure-Kotlin OpenSubsonic salted MD5 auth token: token = md5(password + salt).
     */
    fun openSubsonicToken(password: String, salt: String): String =
        md5Hex(password + salt)

    fun buildOpenSubsonicQueryParams(
        config: ExternalServerConfig,
        salt: String,
        extraParams: Map<String, String> = emptyMap(),
    ): String {
        val token = openSubsonicToken(config.passwordOrApiKey, salt)
        val params = linkedMapOf(
            "u" to config.username,
            "t" to token,
            "s" to salt,
            "v" to OPENSUBSONIC_API_VERSION,
            "c" to config.clientName,
            "f" to "json",
        )
        params.putAll(extraParams)
        return params.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
    }

    fun buildJellyfinHeaders(config: ExternalServerConfig): Map<String, String> {
        val token = config.passwordOrApiKey.trim()
        val authHeader = """MediaBrowser Client="${config.clientName}", Device="Android", DeviceId="cadence-android", Version="1.0", Token="$token""""
        return mapOf(
            "X-Emby-Token" to token,
            "Authorization" to authHeader,
        )
    }
}
