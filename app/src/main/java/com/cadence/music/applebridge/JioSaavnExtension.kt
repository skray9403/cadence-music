package com.cadence.music.applebridge

import com.cadence.music.model.Track
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-Kotlin JioSaavn extension with DES/ECB/PKCS5Padding URL decryption
 * and quality-tier suffix rewriting (_96/_160/_320.mp4).
 */
class JioSaavnExtension(
    private val config: JioSaavnConfig = JioSaavnConfig(),
    private val transport: YouTubeHttpTransport = DefaultYouTubeHttpTransport,
    priority: Int = config.priority,
    enabled: Boolean = config.enabled,
) : CadenceMusicExtension {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override val manifest: ExtensionManifest = ExtensionManifest(
        id = config.id,
        name = config.displayName,
        version = "1.0.0",
        author = "Cadence",
        capabilities = setOf(
            ExtensionCapability.SEARCH,
            ExtensionCapability.STREAM_RESOLVE,
            ExtensionCapability.UP_NEXT_RADIO,
        ),
        priority = priority,
        enabled = enabled,
        requiresAuth = false,
        homepageUrl = config.normalizedBaseUrl(),
    )

    override suspend fun healthCheck(): ExtensionHealthState {
        val url = "${config.normalizedBaseUrl()}/api.php?__call=search.getResults&_format=json&q=test&n=1"
        val res = transport.get(url)
        return if (res.isSuccess) {
            ExtensionHealthState.Ready
        } else {
            ExtensionHealthState.Error(res.exceptionOrNull()?.message ?: "JioSaavn health check failed")
        }
    }

    override suspend fun search(
        query: String,
        category: YouTubeSearchCategory,
    ): List<Track> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "${config.normalizedBaseUrl()}/api.php?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&q=$encoded&n=20"
        val body = transport.get(url).getOrThrow()
        val root = json.parseToJsonElement(body).jsonObject
        val results = root["results"]?.jsonArray ?: return emptyList()
        return parseTrackArray(results)
    }

    override suspend fun resolveStream(
        trackId: String,
        quality: AudioQualityTier,
    ): StreamResolutionOutcome {
        val encodedId = URLEncoder.encode(trackId, "UTF-8")
        val url = "${config.normalizedBaseUrl()}/api.php?__call=song.getDetails&_format=json&_marker=0&api_version=4&ctx=web6dot0&pids=$encodedId"
        val body = transport.get(url).getOrElse { ex ->
            val code = (ex as? YouTubeHttpException)?.statusCode
            return StreamResolutionOutcome.Failure(
                YouTubeBackendError.NetworkError(ex.message ?: "JioSaavn stream request failed", code),
                emptyList(),
            )
        }
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return StreamResolutionOutcome.Failure(
                YouTubeBackendError.NetworkError("Malformed JioSaavn details JSON"),
                emptyList(),
            )

        val songObj = root["songs"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: root[trackId]?.jsonObject
            ?: return StreamResolutionOutcome.Failure(
                YouTubeBackendError.Unplayable(trackId, "Song not found in JioSaavn response"),
                emptyList(),
            )

        val encryptedUrl = songObj["more_info"]?.jsonObject?.get("encrypted_media_url")?.jsonPrimitive?.contentOrNull
            ?: songObj["encrypted_media_url"]?.jsonPrimitive?.contentOrNull
            ?: return StreamResolutionOutcome.Failure(
                YouTubeBackendError.Unplayable(trackId, "Missing encrypted_media_url"),
                emptyList(),
            )

        val decrypted = runCatching { decryptMediaUrl(encryptedUrl, quality) }.getOrElse { ex ->
            return StreamResolutionOutcome.Failure(
                YouTubeBackendError.Unplayable(trackId, "Decrypt failed: ${ex.message}"),
                emptyList(),
            )
        }

        return StreamResolutionOutcome.Success(
            StreamResult(
                url = decrypted,
                mimeType = "audio/mp4",
                bitrateKbps = StreamingProviderQuality.jioSaavnBitrateKbps(quality),
                expiresAtEpochMs = System.currentTimeMillis() + 6L * 60L * 60L * 1000L,
                contentLength = 0L,
                clientUsed = YouTubeClientContext.ANDROID_VR,
            )
        )
    }

    override suspend fun getUpNext(trackId: String): List<Track> {
        val encodedId = URLEncoder.encode(trackId, "UTF-8")
        val url = "${config.normalizedBaseUrl()}/api.php?__call=reco.getreco&_format=json&_marker=0&api_version=4&ctx=web6dot0&pid=$encodedId"
        val body = transport.get(url).getOrThrow()
        val elem = json.parseToJsonElement(body)
        val arr = when (elem) {
            is JsonArray -> elem
            is JsonObject -> elem["results"]?.jsonArray ?: elem["songs"]?.jsonArray ?: return emptyList()
            else -> return emptyList()
        }
        return parseTrackArray(arr)
    }

    private fun parseTrackArray(arr: JsonArray): List<Track> =
        arr.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: return@mapIndexedNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull
                ?: obj["song"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val more = obj["more_info"]?.jsonObject
            val artist = more?.get("artistMap")?.jsonObject
                ?.get("primary_artists")?.jsonArray
                ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
                ?.joinToString(", ")
                ?.takeIf { it.isNotBlank() }
                ?: obj["subtitle"]?.jsonPrimitive?.contentOrNull
                ?: obj["primary_artists"]?.jsonPrimitive?.contentOrNull
                ?: "Unknown Artist"
            val album = more?.get("album")?.jsonPrimitive?.contentOrNull
                ?: obj["album"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val durationSec = more?.get("duration")?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                ?: more?.get("duration")?.jsonPrimitive?.longOrNull
                ?: obj["duration"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                ?: 0L
            val imageUrl = obj["image"]?.jsonPrimitive?.contentOrNull.orEmpty()
            Track(
                id = id.hashCode().toLong() + idx,
                title = title,
                artist = artist,
                album = album,
                albumId = 0L,
                durationMs = durationSec * 1000L,
                contentUri = null,
                artUri = upscaleArtworkUrl(imageUrl).ifBlank { null },
                ytVideoId = id,
                isLossless = false,
                codecLabel = "JioSaavn AAC",
            )
        }

    companion object {
        const val DES_KEY = "38346591"
        private val BITRATE_SUFFIX_REGEX = Regex("""_(?:96|160|320)\.mp4$""")
        private val ART_SIZE_REGEX = Regex("""(?:50x50|150x150)""")

        fun decryptMediaUrl(
            encryptedBase64: String,
            quality: AudioQualityTier = AudioQualityTier.HIGH,
        ): String {
            val cipherBytes = Base64.getDecoder().decode(encryptedBase64.trim())
            val keySpec = SecretKeySpec(DES_KEY.toByteArray(Charsets.UTF_8), "DES")
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec)
            val decrypted = String(cipher.doFinal(cipherBytes), Charsets.UTF_8).trim()
            val targetSuffix = StreamingProviderQuality.jioSaavnBitrateSuffix(quality)
            return if (BITRATE_SUFFIX_REGEX.containsMatchIn(decrypted)) {
                decrypted.replace(BITRATE_SUFFIX_REGEX, targetSuffix)
            } else {
                decrypted
            }
        }

        fun encryptMediaUrlForTesting(plainUrl: String): String {
            val keySpec = SecretKeySpec(DES_KEY.toByteArray(Charsets.UTF_8), "DES")
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.ENCRYPT_MODE, keySpec)
            return Base64.getEncoder().encodeToString(cipher.doFinal(plainUrl.toByteArray(Charsets.UTF_8)))
        }

        fun upscaleArtworkUrl(rawUrl: String): String =
            rawUrl.trim().replace(ART_SIZE_REGEX, "500x500")
    }
}
