package com.cadence.music.catalog

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import com.enes.innertube.models.StreamInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

/**
 * Storage bridge for Tidal & Qobuz lossless broker sessions and DASH manifests.
 */
object LosslessStore {
    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var manifestDir: File? = null

    fun init(context: Context) {
        val app = context.applicationContext
        prefs = app.getSharedPreferences("cadence_lossless_sessions", Context.MODE_PRIVATE)
        manifestDir = File(app.cacheDir, "lossless_manifests").apply { mkdirs() }
        LosslessProvider.all.forEach { it.session.reload() }
    }

    private const val ENC_PREFIX = "enc_v1:"
    private const val KEY_ALIAS = "cadence.lossless.sessions.v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    private fun encryptionKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    @Synchronized
    fun read(key: String): String? {
        val raw = prefs?.getString(key, null) ?: return null
        if (!raw.startsWith(ENC_PREFIX)) {
            runCatching { write(key, raw) }
            return raw
        }
        return runCatching {
            val packed = Base64.decode(raw.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
            if (packed.size <= IV_BYTES) return null
            val iv = packed.copyOfRange(0, IV_BYTES)
            val ciphertext = packed.copyOfRange(IV_BYTES, packed.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    @Synchronized
    fun write(key: String, value: String?) {
        val editor = prefs?.edit() ?: return
        if (value == null) {
            editor.remove(key).apply()
            return
        }
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey())
            val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            val packed = ByteArray(cipher.iv.size + encrypted.size)
            cipher.iv.copyInto(packed, 0)
            encrypted.copyInto(packed, cipher.iv.size)
            editor.putString(key, ENC_PREFIX + Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
        }.onFailure { err ->
            Log.e("LosslessStore", "Failed to encrypt lossless session", err)
        }
    }

    fun saveManifestFile(name: String, mpd: String): String? {
        val dir = manifestDir ?: return null
        return runCatching {
            val file = File(dir, name)
            file.writeText(mpd, Charsets.UTF_8)
            file.toURI().toString()
        }.getOrNull()
    }
}

class VerificationRequired(val url: String = "") : Exception("Verification required")
class ZarzException(message: String) : Exception(message)

/**
 * Signed session with the lossless broker (ported from Laya / Mornye LGPL-3.0 protocol).
 * Uses a one-time captcha verification in [com.cadence.music.auth.LosslessVerifyDialog]
 * and rolling 5-minute HMAC-SHA256 request signing.
 */
class ZarzSession(val appVersion: String, private val userAgent: () -> String) {

    @Serializable
    private data class Record(
        @SerialName("install_id") val installId: String = randomHex(16),
        @SerialName("session_id") val sessionId: String = "",
        @SerialName("session_secret") val sessionSecret: String = "",
        @SerialName("expires_at") val expiresAt: String = "",
    ) {
        fun expiryMs(): Long? = expiresAt.takeIf { it.isNotBlank() }?.let {
            runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
        }

        fun usable(nowMs: Long): Boolean =
            sessionId.isNotBlank() && sessionSecret.isNotBlank() && (expiryMs()?.let { nowMs < it } ?: true)

        fun cleared(): Record = copy(sessionId = "", sessionSecret = "", expiresAt = "")
    }

    private val key = "zarz_session_" + appVersion.substringBefore('@')
    private val mutex = Mutex()
    private var record: Record = Record()

    private val _verified = MutableStateFlow(false)
    val verified: StateFlow<Boolean> = _verified.asStateFlow()

    private val _expiresAtMs = MutableStateFlow<Long?>(null)
    val expiresAtMs: StateFlow<Long?> = _expiresAtMs.asStateFlow()

    fun reload() {
        val stored = LosslessStore.read(key)
            ?.let { runCatching { json.decodeFromString(Record.serializer(), it) }.getOrNull() }
        if (stored != null) {
            record = stored
        }
        val now = System.currentTimeMillis()
        val ok = record.usable(now)
        _verified.value = ok
        _expiresAtMs.value = record.expiryMs()?.takeIf { ok }
    }

    private fun save(next: Record) {
        record = next
        LosslessStore.write(key, json.encodeToString(Record.serializer(), next))
        val now = System.currentTimeMillis()
        val ok = next.usable(now)
        _verified.value = ok
        _expiresAtMs.value = next.expiryMs()?.takeIf { ok }
    }

    fun forget() {
        save(record.cleared())
    }

    suspend fun verificationUrl(): String = mutex.withLock {
        val url = "$BASE/bootstrap?app_version=${encode(appVersion)}&install_id=${encode(record.installId)}"
        val (code, text) = httpSend("GET", url, null, emptyMap())
        if (code !in 200..299) throw ZarzException("Verification service returned HTTP $code")
        val body = json.parseToJsonElement(text).jsonObject
        val sid = body.str("session_id")
        val sec = body.str("session_secret")
        if (sid.isNotBlank() && sec.isNotBlank()) {
            save(record.copy(sessionId = sid, sessionSecret = sec, expiresAt = body.str("expires_at")))
            return@withLock ""
        }
        val authUrl = body.str("auth_url").ifBlank { body.str("challenge_url") }.ifBlank {
            body.str("challenge_id").takeIf { it.isNotBlank() }?.let {
                "$BASE/challenge?id=${encode(it)}&cb=${encode("$CALLBACK?cb_version=v2grant")}"
            }.orEmpty()
        }
        if (authUrl.isBlank()) throw ZarzException("Verification service returned neither a session nor a challenge")
        authUrl
    }

    suspend fun completeGrant(grant: String) = mutex.withLock {
        val body = buildJsonObject {
            put("grant", grant)
            put("install_id", record.installId)
            put("app_version", appVersion)
            put("platform", PLATFORM)
        }.toString()
        val (code, text) = httpSend("POST", "$BASE/session/exchange", body, mapOf("Content-Type" to "application/json"))
        if (code !in 200..299) throw ZarzException("Verification was not accepted (HTTP $code)")
        val fields = json.parseToJsonElement(text).jsonObject
        val sid = fields.str("session_id")
        val sec = fields.str("session_secret")
        if (sid.isBlank() || sec.isBlank()) throw ZarzException("Verification response held no session")
        save(record.copy(sessionId = sid, sessionSecret = sec, expiresAt = fields.str("expires_at")))
    }

    suspend fun post(path: String, body: JsonObject, headers: Map<String, String> = emptyMap()): JsonObject =
        call("POST", path, body.toString(), headers)

    suspend fun get(path: String): JsonObject =
        call("GET", path, null, emptyMap())

    private suspend fun call(method: String, path: String, text: String?, headers: Map<String, String>): JsonObject {
        refreshIfDue()
        var retries = 0
        while (true) {
            val current = record
            if (!current.usable(System.currentTimeMillis())) {
                mutex.withLock {
                    if (record == current && current.sessionId.isNotBlank()) save(current.cleared())
                }
                throw VerificationRequired()
            }
            val signed = signedHeaders(
                sessionId = current.sessionId,
                sessionSecret = current.sessionSecret,
                appVersion = appVersion,
                method = method,
                path = "/v2" + path.substringBefore('?'),
                body = text.orEmpty(),
                nowMs = System.currentTimeMillis(),
                nonce = randomHex(12),
            )
            val contentHeaders = if (text != null) mapOf("Content-Type" to "application/json") else emptyMap()
            val (code, respText) = httpSend(method, BASE + path, text, signed + contentHeaders + headers)
            val errObj = runCatching { json.parseToJsonElement(respText).jsonObject }.getOrNull()
            val errCode = errObj?.str("code")?.uppercase().orEmpty()
            val origin = errObj?.str("origin")?.lowercase().orEmpty()
            when {
                code in 200..299 -> return json.parseToJsonElement(respText).jsonObject
                code == 503 && origin == "provider" && errCode == "PROVIDER_UNAVAILABLE" && retries < 2 -> {
                    retries++
                    delay(1_500L)
                }
                (code == 401 && errCode == "SESSION_INVALID") || (code == 428 && errCode == "VERIFY_REQUIRED") -> {
                    mutex.withLock {
                        if (record == current && current.sessionId.isNotBlank()) save(current.cleared())
                    }
                    throw VerificationRequired()
                }
                else -> throw ZarzException("HTTP $code for $path")
            }
        }
    }

    private suspend fun refreshIfDue() = mutex.withLock {
        val now = System.currentTimeMillis()
        val exp = record.expiryMs() ?: return@withLock
        if (!record.usable(now) || (exp - now) > 3_600_000L) return@withLock
        val text = buildJsonObject { put("install_id", record.installId) }.toString()
        runCatching {
            val signed = signedHeaders(
                record.sessionId,
                record.sessionSecret,
                appVersion,
                "POST",
                "/v2/session/refresh",
                text,
                now,
                randomHex(12),
            )
            val (code, respText) = httpSend("POST", "$BASE/session/refresh", text, signed + ("Content-Type" to "application/json"))
            if (code in 200..299) {
                val fields = json.parseToJsonElement(respText).jsonObject
                save(
                    record.copy(
                        sessionId = fields.str("session_id").ifBlank { record.sessionId },
                        sessionSecret = fields.str("session_secret").ifBlank { record.sessionSecret },
                        expiresAt = fields.str("expires_at").ifBlank { record.expiresAt },
                    ),
                )
            }
        }
    }

    private suspend fun httpSend(
        method: String,
        url: String,
        body: String?,
        headers: Map<String, String>,
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", userAgent())
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
            }
        }
        try {
            if (body != null) {
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to text
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val BASE = "https://api.zarz.moe/v2"
        const val CALLBACK = "mornye://session-grant"
        private const val SCHEME = "ZARZ-HMAC-V1"
        private const val PREFIX = "X-Zarz-"
        private const val PLATFORM = "extension"
        private const val WINDOW_SECONDS = 300L
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        fun grantFrom(url: String, callback: String = CALLBACK): String? {
            if (!url.startsWith(callback)) return null
            return url.substringAfter('?', "").split('&')
                .firstOrNull { it.startsWith("grant=") }
                ?.removePrefix("grant=")
                ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                ?.takeIf { it.isNotBlank() }
        }

        fun sha256Hex(text: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun signedHeaders(
            sessionId: String,
            sessionSecret: String,
            appVersion: String,
            method: String,
            path: String,
            body: String,
            nowMs: Long,
            nonce: String,
        ): Map<String, String> {
            val iso = Instant.ofEpochMilli(nowMs).toString()
            val timestamp = iso.substringBefore('.').removeSuffix("Z") + "." +
                (nowMs % 1000).toString().padStart(3, '0') + "Z"
            val hash = sha256Hex(body)
            val window = (nowMs / 1000) / WINDOW_SECONDS
            val rolling = hmacBase64Url(sessionSecret, "$window:$sessionId")
            val signing = listOf(SCHEME, method, path, "", hash, timestamp, nonce, sessionId, appVersion, PLATFORM)
                .joinToString("\n")
            return mapOf(
                "${PREFIX}Session" to sessionId,
                "${PREFIX}Timestamp" to timestamp,
                "${PREFIX}Nonce" to nonce,
                "${PREFIX}Body-SHA256" to hash,
                "${PREFIX}Signature" to hmacBase64Url(rolling, signing),
                "${PREFIX}App-Version" to appVersion,
                "${PREFIX}Platform" to PLATFORM,
            )
        }

        private fun hmacBase64Url(key: String, message: String): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            val raw = mac.doFinal(message.toByteArray(Charsets.UTF_8))
            return Base64.encodeToString(raw, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        }

        private fun randomHex(bytes: Int): String =
            (UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", ""))
                .take(bytes * 2)

        private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")

        private fun JsonObject.str(name: String): String =
            (this[name] as? JsonPrimitive)?.contentOrNull.orEmpty()
    }
}

data class LosslessTrackCandidate(
    val id: String,
    val title: String,
    val artist: String,
    val durationSec: Int?,
)

data class LosslessResolvedStream(
    val providerId: String,
    val providerLabel: String,
    val url: String,
    val codec: String,
    val mimeType: String,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val isDash: Boolean = false,
)

@androidx.compose.runtime.Stable
sealed class LosslessProvider(val id: String, val label: String, appVersion: String) {
    val session = ZarzSession(appVersion) { USER_AGENT }

    abstract suspend fun search(query: String, limit: Int = 8): List<LosslessTrackCandidate>
    abstract suspend fun stream(trackId: String): LosslessResolvedStream?

    protected suspend fun ticket(provider: String, resource: String): String {
        val payload = session.post(
            "/tickets",
            buildJsonObject {
                put("capability", "download_ticket")
                put("provider", provider)
                put("resource_hash", ZarzSession.sha256Hex("$provider:track:${resource.lowercase()}"))
            },
        )
        return payload.str("ticket_id").ifBlank { payload.str("ticket") }.ifBlank {
            throw ZarzException("Ticket response held no ticket")
        }
    }

    data object Tidal : LosslessProvider("tidal", "Tidal", "tidal-web@1.2.5") {
        private const val API = "https://tidal.com/v1"
        private const val CLIENT_ID = "txNoH4kkV41MfH25"
        private const val CLIENT_KEY = "dQjy0MinCEvxi1O4UmxvxWnDjt4cgHBPw8ll6nYBk98="
        private val tokenLock = Mutex()
        private var token = ""
        private var tokenExpiresAtMs = 0L

        private suspend fun accessToken(): String = tokenLock.withLock {
            val now = System.currentTimeMillis()
            if (token.isNotBlank() && now < tokenExpiresAtMs) return@withLock token
            val form = "client_id=$CLIENT_ID&client_secret=${URLEncoder.encode(CLIENT_KEY, "UTF-8")}&grant_type=client_credentials"
            val (code, body) = simpleHttp(
                url = "https://auth.tidal.com/v1/oauth2/token",
                method = "POST",
                body = form,
                contentType = "application/x-www-form-urlencoded",
            )
            val obj = body?.jsonObject ?: throw ZarzException("Tidal token failed (HTTP $code)")
            token = obj.str("access_token").ifBlank { throw ZarzException("Tidal gave no access token") }
            val lifetimeSec = obj["expires_in"]?.jsonPrimitive?.intOrNull ?: 3600
            tokenExpiresAtMs = now + (lifetimeSec - 60).coerceAtLeast(60) * 1000L
            token
        }

        override suspend fun search(query: String, limit: Int): List<LosslessTrackCandidate> {
            val url = "$API/search/tracks?query=${URLEncoder.encode(query, "UTF-8")}&limit=$limit&offset=0" +
                "&countryCode=US&locale=en_US&deviceType=BROWSER"
            val (code, body) = simpleHttp(url, headers = mapOf("Authorization" to "Bearer ${accessToken()}"))
            if (code == 401) token = ""
            val items = body?.jsonObject?.get("items")?.jsonArray ?: return emptyList()
            return items.mapNotNull { el ->
                val tr = el.jsonObject
                if (tr["streamReady"]?.jsonPrimitive?.contentOrNull == "false") return@mapNotNull null
                val id = tr.str("id").ifBlank { return@mapNotNull null }
                val version = tr.str("version")
                val title = tr.str("title") + if (version.isNotBlank()) " ($version)" else ""
                val artist = tr["artists"]?.jsonArray?.joinToString(", ") { it.jsonObject.str("name") }
                    ?.ifBlank { null } ?: tr["artist"]?.jsonObject?.str("name").orEmpty()
                LosslessTrackCandidate(
                    id = id,
                    title = title,
                    artist = artist,
                    durationSec = tr["duration"]?.jsonPrimitive?.intOrNull,
                )
            }
        }

        override suspend fun stream(trackId: String): LosslessResolvedStream? {
            val tkt = ticket("tid", trackId)
            val payload = session.post(
                "/dl/tid",
                buildJsonObject {
                    put("id", trackId)
                    put("quality", "LOSSLESS")
                },
                mapOf("X-Zarz-Ticket" to tkt),
            )
            val data = payload["data"] as? JsonObject ?: return null
            if (data.str("assetPresentation").equals("PREVIEW", ignoreCase = true)) return null
            val manifestB64 = data.str("manifest").ifBlank { return null }
            val manifest = String(Base64.decode(manifestB64, Base64.DEFAULT), Charsets.UTF_8)
            val sampleRate = data["sampleRate"]?.jsonPrimitive?.intOrNull
            val bitDepth = data["bitDepth"]?.jsonPrimitive?.intOrNull

            if (!manifest.trimStart().startsWith("{")) {
                val fileUri = LosslessStore.saveManifestFile("tidal-$trackId.mpd", manifest) ?: return null
                return LosslessResolvedStream(
                    providerId = id,
                    providerLabel = label,
                    url = fileUri,
                    codec = "FLAC (DASH)",
                    mimeType = "application/dash+xml",
                    sampleRateHz = sampleRate ?: 44_100,
                    bitDepth = bitDepth ?: 16,
                    isDash = true,
                )
            }
            val bts = json.parseToJsonElement(manifest).jsonObject
            val url = bts["urls"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.contentOrNull ?: return null
            val mime = bts.str("mimeType").ifBlank { "audio/flac" }
            val codec = if ("flac" in mime.lowercase()) "FLAC" else mime.substringAfter('/').uppercase()
            return LosslessResolvedStream(
                providerId = id,
                providerLabel = label,
                url = url,
                codec = codec,
                mimeType = mime,
                sampleRateHz = sampleRate ?: 44_100,
                bitDepth = bitDepth ?: 16,
                isDash = false,
            )
        }
    }

    data object Qobuz : LosslessProvider("qobuz", "Qobuz", "qobuz-web@1.2.21") {
        private const val WIDGET_APP_ID = "735532640"
        private const val APP_ID = "798273057"

        override suspend fun search(query: String, limit: Int): List<LosslessTrackCandidate> {
            val params = "query=${URLEncoder.encode(query, "UTF-8")}&limit=$limit&offset=0"
            val body = runCatching { session.get("/qbz/track/search?$params&app_id=$APP_ID") }
                .onFailure { if (it is VerificationRequired) throw it }
                .getOrNull()
                ?: simpleHttp(
                    "https://www.qobuz.com/api.json/0.2/track/search?$params",
                    headers = mapOf("X-App-Id" to WIDGET_APP_ID),
                ).second?.jsonObject
            val items = body?.get("tracks")?.jsonObject?.get("items")?.jsonArray ?: return emptyList()
            return items.mapNotNull { el ->
                val tr = el.jsonObject
                if (tr["streamable"]?.jsonPrimitive?.contentOrNull == "false") return@mapNotNull null
                val id = tr.str("id").ifBlank { return@mapNotNull null }
                val version = tr.str("version")
                val album = tr["album"] as? JsonObject
                val artist = (tr["performer"] as? JsonObject)?.str("name")?.ifBlank { null }
                    ?: (album?.get("artist") as? JsonObject)?.str("name").orEmpty()
                LosslessTrackCandidate(
                    id = id,
                    title = tr.str("title") + if (version.isNotBlank()) " ($version)" else "",
                    artist = artist,
                    durationSec = tr["duration"]?.jsonPrimitive?.intOrNull,
                )
            }
        }

        override suspend fun stream(trackId: String): LosslessResolvedStream? {
            val trackUrl = "https://open.qobuz.com/track/$trackId"
            val tkt = ticket("qbz", trackUrl)
            val payload = session.post(
                "/dl/qbz",
                buildJsonObject {
                    put("quality", "hi-res-max")
                    put("upload_to_r2", false)
                    put("id", trackId)
                    put("type", "track")
                    put("url", trackUrl)
                },
                mapOf("X-Zarz-Ticket" to tkt),
            )
            val nested = payload["data"] as? JsonObject
            val url = listOf(payload, nested).firstNotNullOfOrNull { obj ->
                obj?.let { o -> listOf("download_url", "url", "link").map { o.str(it) }.firstOrNull(String::isNotBlank) }
            } ?: return null
            val rate = (payload["sampling_rate"] ?: nested?.get("sampling_rate"))
                ?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
            val sampleRateHz = rate?.let { if (it < 1000.0) (it * 1000.0).toInt() else it.toInt() }
            val bitDepth = (payload["bit_depth"] ?: nested?.get("bit_depth"))?.jsonPrimitive?.intOrNull
            return LosslessResolvedStream(
                providerId = id,
                providerLabel = label,
                url = url,
                codec = "FLAC",
                mimeType = "audio/flac",
                sampleRateHz = sampleRateHz ?: 44_100,
                bitDepth = bitDepth ?: 16,
                isDash = false,
            )
        }
    }

    companion object {
        const val USER_AGENT = "Mornye/5.4.0"
        private val json = Json { ignoreUnknownKeys = true }
        val all: List<LosslessProvider> = listOf(Qobuz, Tidal)

        private fun JsonObject.str(name: String): String =
            (this[name] as? JsonPrimitive)?.contentOrNull.orEmpty()

        private suspend fun simpleHttp(
            url: String,
            method: String = "GET",
            headers: Map<String, String> = emptyMap(),
            body: String? = null,
            contentType: String? = null,
        ): Pair<Int, JsonElement?> = withContext(Dispatchers.IO) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 12_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", USER_AGENT)
                if (contentType != null) setRequestProperty("Content-Type", contentType)
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (body != null) doOutput = true
            }
            try {
                if (body != null) conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val text = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    ""
                }
                code to if (text.isNotBlank()) runCatching { json.parseToJsonElement(text) }.getOrNull() else null
            } finally {
                conn.disconnect()
            }
        }
    }
}

/**
 * Resolves a track to a verified Qobuz or Tidal lossless stream (audio only, no canvas fallback).
 */
object LosslessAudioResolver {
    private const val TAG = "LosslessResolver"
    private const val CACHE_TTL_MS = 25 * 60 * 1000L

    private data class CachedEntry(val stream: StreamInfo, val resolved: LosslessResolvedStream, val expiresAtMs: Long)
    private val cache = ConcurrentHashMap<String, CachedEntry>()

    fun init(context: Context) {
        LosslessStore.init(context)
    }

    fun hasCached(cacheKey: String, enableQobuz: Boolean, enableTidal: Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (enableQobuz && cache["${LosslessProvider.Qobuz.id}:$cacheKey"]?.let { it.expiresAtMs > now } == true) return true
        if (enableTidal && cache["${LosslessProvider.Tidal.id}:$cacheKey"]?.let { it.expiresAtMs > now } == true) return true
        return false
    }

    fun evict(cacheKey: String, providerId: String? = null) {
        if (providerId != null) {
            cache.remove("${providerId.lowercase()}:$cacheKey")
        } else {
            cache.remove("${LosslessProvider.Qobuz.id}:$cacheKey")
            cache.remove("${LosslessProvider.Tidal.id}:$cacheKey")
        }
    }

    suspend fun resolve(
        cacheKey: String,
        title: String,
        artist: String,
        durationMs: Long,
        enableQobuz: Boolean,
        enableTidal: Boolean,
    ): Pair<StreamInfo, LosslessResolvedStream>? = withContext(Dispatchers.IO) {
        val providers = buildList {
            if (enableTidal && LosslessProvider.Tidal.session.verified.value) add(LosslessProvider.Tidal)
            if (enableQobuz && LosslessProvider.Qobuz.session.verified.value) add(LosslessProvider.Qobuz)
        }
        if (providers.isEmpty()) return@withContext null

        val cleanTitle = AppleMusicMatcher.cleanTitle(title)
        val primaryArtist = artist.split(",", "&", "feat.", "ft.", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty().ifBlank { artist }
        val query = "$cleanTitle $primaryArtist".trim()
        if (query.isBlank()) return@withContext null
        val targetSec = (durationMs / 1000L).toInt()

        for (provider in providers) {
            val fullKey = "${provider.id}:$cacheKey"
            val now = System.currentTimeMillis()
            cache[fullKey]?.takeIf { it.expiresAtMs > now }?.let {
                return@withContext it.stream to it.resolved
            }

            val resolved = runCatching {
                val candidates = provider.search(query, limit = 8)
                val best = pickBest(candidates, cleanTitle, primaryArtist, targetSec) ?: return@runCatching null
                provider.stream(best.id)
            }.onFailure { e ->
                Log.w(TAG, "${provider.label} resolve failed for '$query': ${e.message}")
            }.getOrNull() ?: continue

            val estBitrate = when {
                (resolved.bitDepth ?: 16) >= 24 && (resolved.sampleRateHz ?: 44_100) >= 96_000 -> 3_200_000
                (resolved.bitDepth ?: 16) >= 24 -> 1_800_000
                else -> 950_000
            }
            val srKhz = (resolved.sampleRateHz ?: 44_100) / 1000.0
            val srLabel = if (srKhz % 1.0 == 0.0) "${srKhz.toInt()}kHz" else "${"%.1f".format(srKhz)}kHz"
            val label = "${provider.label} ${resolved.bitDepth ?: 16}-bit/$srLabel ${resolved.codec}"
            val info = StreamInfo(
                url = resolved.url,
                mimeType = resolved.mimeType,
                bitrate = estBitrate,
                expiresAtMs = now + CACHE_TTL_MS,
                userAgent = LosslessProvider.USER_AGENT,
                clientName = label,
            )
            cache[fullKey] = CachedEntry(info, resolved, now + CACHE_TTL_MS)
            return@withContext info to resolved
        }
        null
    }

    private fun pickBest(
        candidates: List<LosslessTrackCandidate>,
        title: String,
        artist: String,
        targetSec: Int,
    ): LosslessTrackCandidate? {
        val normTitle = title.lowercase().trim()
        val normArtist = artist.lowercase().trim()
        return candidates.mapNotNull { c ->
            val ct = AppleMusicMatcher.cleanTitle(c.title).lowercase().trim()
            val ca = c.artist.lowercase().trim()
            var score = 0
            when {
                ct == normTitle -> score += 60
                ct.contains(normTitle) || normTitle.contains(ct) -> score += 35
                else -> return@mapNotNull null
            }
            when {
                normArtist.isBlank() -> score += 10
                ca.contains(normArtist) || normArtist.contains(ca) -> score += 35
                else -> score -= 20
            }
            val dur = c.durationSec
            if (targetSec > 0 && dur != null && dur > 0) {
                val diff = abs(dur - targetSec)
                score += when {
                    diff <= 2 -> 25
                    diff <= 6 -> 12
                    diff <= 12 -> 0
                    else -> -40
                }
            }
            if (score >= 45) c to score else null
        }.maxByOrNull { it.second }?.first
    }
}
