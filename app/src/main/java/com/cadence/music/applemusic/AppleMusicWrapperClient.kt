package com.cadence.music.applemusic

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.isSuccess
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.net.URI

/**
 * Minimal client for Wrapper v2's documented HTTP API.
 *
 * Wrapper serializes native operations through one worker. Playback and key-context
 * requests are therefore serialized here and 503 worker_busy is retried briefly.
 * The client deliberately does not persist or log Apple credentials.
 */
class AppleMusicWrapperClient(
    baseUrl: String,
    private val http: HttpClient = defaultHttpClient(),
) : AutoCloseable {
    private val baseUrl = normalizeBaseUrl(baseUrl)
    private val workerMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    suspend fun getInfo(): WrapperInfo = http.get(url("/info")).readJson(json)

    suspend fun getSession(): WrapperSession =
        http.get(url("/session")).readJson(json)

    suspend fun getPendingChallenge(): WrapperLoginReply? {
        val response = http.get(url("/session/challenge"))
        if (response.status == HttpStatusCode.NotFound) return null
        return response.readJson(json)
    }

    suspend fun restoreSession(): WrapperSession {
        val response = http.post(url("/session/restore"))
        if (response.status == HttpStatusCode.NotFound) {
            return getSession()
        }
        return response.readJson(json)
    }

    suspend fun login(username: String, password: String): WrapperLoginReply {
        require(username.isNotBlank()) { "Apple Account email is required" }
        require(password.isNotEmpty()) { "Apple Account password is required" }
        val response = http.post(url("/session/login")) {
            contentType(ContentType.Application.Json)
            setBody(WrapperLoginRequest(username, password))
        }
        return when (response.status) {
            HttpStatusCode.OK, HttpStatusCode.Accepted -> response.readJson(json)
            else -> throw response.toWrapperException(json)
        }
    }

    suspend fun submitTwoFactor(challengeId: String, code: String): WrapperLoginReply {
        require(challengeId.isNotBlank())
        require(code.length == 6 && code.all(Char::isDigit)) {
            "Enter the six-digit verification code"
        }
        val response = http.post(url("/session/challenge")) {
            contentType(ContentType.Application.Json)
            setBody(WrapperChallengeRequest(challengeId, code))
        }
        if (response.status != HttpStatusCode.OK && response.status != HttpStatusCode.Accepted) {
            throw response.toWrapperException(json)
        }
        return response.readJson(json)
    }

    suspend fun cancelTwoFactor(challengeId: String) {
        val response = http.post(url("/session/challenge")) {
            contentType(ContentType.Application.Json)
            setBody(WrapperChallengeRequest(challengeId, ""))
        }
        if (!response.status.isSuccess()) throw response.toWrapperException(json)
    }

    suspend fun closeSession() {
        val response = http.post(url("/session/close"))
        if (!response.status.isSuccess()) throw response.toWrapperException(json)
    }

    suspend fun getPlayback(adamId: String): WrapperPlayback {
        require(adamId.isNotBlank() && adamId.length <= 20 && adamId.all { it in '0'..'9' }) {
            "Apple Music catalog ID must be numeric"
        }
        return withWorkerRetry {
            http.get(url("/playback")) { parameter("adam_id", adamId) }
                .readJson(json)
        }
    }

    suspend fun getContext(adamId: String, keyUri: String): JsonObject {
        require(adamId.isNotBlank() && adamId.length <= 20 && adamId.all { it in '0'..'9' })
        require(keyUri.startsWith("skd://") && keyUri.length > "skd://".length)
        return withWorkerRetry {
            val context = http.get(url("/key")) {
                parameter("adamId", adamId)
                parameter("uri", keyUri)
            }.readJson<JsonObject>(json)

            val expectedProfile = when (getInfo().architecture) {
                "x86_64" -> "apple-music-1109-x86_64"
                "arm64-v8a" -> "apple-music-1109-arm64-v8a"
                else -> throw IllegalStateException("Unsupported Wrapper architecture")
            }
            require(context["profile"]?.jsonPrimitive?.contentOrNull == expectedProfile)
            require(!context["ctx"]?.jsonPrimitive?.contentOrNull.isNullOrBlank())
            require(!context["state"]?.jsonPrimitive?.contentOrNull.isNullOrBlank())
            if (expectedProfile.endsWith("x86_64")) {
                require(listOf("bl", "r9b").all { field ->
                    context[field]?.jsonPrimitive?.intOrNull?.let { it in 0..255 } == true
                })
            }
            context
        }
    }

    private suspend fun <T> withWorkerRetry(block: suspend () -> T): T {
        workerMutex.lock()
        try {
            var last: Throwable? = null
            for (attempt in 0..3) {
                try {
                    return block()
                } catch (error: WrapperApiException) {
                    if (error.statusCode != 503 || attempt == 3) throw error
                    last = error
                    kotlinx.coroutines.delay(250L shl attempt)
                }
            }
            throw last ?: IllegalStateException("Wrapper request did not complete")
        } finally {
            workerMutex.unlock()
        }
    }

    private fun url(path: String): String = "$baseUrl$path"

    override fun close() {
        http.close()
    }

    companion object {
        private fun defaultHttpClient() = HttpClient(OkHttp) {
            expectSuccess = false
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; explicitNulls = false })
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 120_000
                requestTimeoutMillis = 180_000
            }
        }

        private fun normalizeBaseUrl(value: String): String {
            val candidate = value.trim().trimEnd('/')
            require(candidate.isNotBlank()) { "Wrapper server address is required" }
            val parsed = runCatching { URI(candidate) }
                .getOrElse { throw IllegalArgumentException("Invalid Wrapper server URL", it) }
            val host = parsed.host?.lowercase()
                ?: throw IllegalArgumentException("Wrapper server URL must include a hostname")
            require(parsed.isAbsolute && parsed.rawUserInfo == null &&
                parsed.rawQuery == null && parsed.rawFragment == null &&
                (parsed.rawPath.isNullOrEmpty() || parsed.rawPath == "/")) {
                "Enter only the Wrapper server origin, without credentials, path, query or fragment"
            }
            require(parsed.scheme == "https" ||
                (parsed.scheme == "http" && host in setOf("localhost", "127.0.0.1", "::1", "[::1]"))) {
                "Use HTTPS for remote Wrapper servers; plain HTTP is allowed only on loopback"
            }
            return candidate
        }
    }
}

@Serializable
data class WrapperInfo(
    val version: String = "",
    @SerialName("protocol_version") val protocolVersion: Int = 0,
    @SerialName("context_format") val contextFormat: String = "",
    val profile: String = "",
    val architecture: String = "",
    @SerialName("context_supported") val contextSupported: Boolean = false,
    val decryption: String = "",
)

@Serializable
data class WrapperSession(
    val state: String = "logged_out",
    val storefront: String? = null,
)

@Serializable
data class WrapperLoginRequest(val username: String, val password: String)

@Serializable
data class WrapperChallengeRequest(
    @SerialName("challenge_id") val challengeId: String,
    val code: String,
)

@Serializable
data class WrapperLoginReply(
    val state: String? = null,
    val status: String? = null,
    val kind: String? = null,
    @SerialName("challenge_id") val challengeId: String? = null,
    val storefront: String? = null,
)

@Serializable
data class WrapperPlayback(
    @SerialName("songList") val songList: List<WrapperPlaybackSong> = emptyList(),
)

@Serializable
data class WrapperPlaybackSong(
    @SerialName("songId") val songId: String? = null,
    @SerialName("hls-playlist-url") val hlsPlaylistUrl: String? = null,
)

class WrapperApiException(
    val code: String,
    val statusCode: Int,
) : Exception("Apple Music service request failed: $code (HTTP $statusCode)")

private suspend inline fun <reified T> io.ktor.client.statement.HttpResponse.readJson(
    json: Json,
): T {
    if (!status.isSuccess()) throw toWrapperException(json)
    return body()
}

private suspend fun io.ktor.client.statement.HttpResponse.toWrapperException(
    json: Json,
): WrapperApiException {
    val errorCode = runCatching {
        val payload = body<JsonObject>()
        payload["error"]?.jsonObject?.get("code")?.toString()?.trim('"')
    }.getOrNull()?.takeIf { it.matches(Regex("[a-z_]{1,64}")) } ?: "request_failed"
    return WrapperApiException(errorCode, status.value)
}
