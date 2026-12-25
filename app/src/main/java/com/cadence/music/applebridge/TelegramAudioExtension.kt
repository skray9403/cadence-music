package com.cadence.music.applebridge

import com.cadence.music.model.Track
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder

/**
 * Pure-Kotlin Telegram Bot API / HTTP bridge audio extension.
 * ZERO TDLib native binaries (.so), ZERO JNI.
 * Never leaks [TelegramAudioConfig.botToken] in error messages.
 */
class TelegramAudioExtension(
    private val config: TelegramAudioConfig,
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
            ExtensionCapability.EXTERNAL_LIBRARY,
        ),
        priority = priority,
        enabled = enabled,
        requiresAuth = true,
        homepageUrl = "https://core.telegram.org/bots/api",
    )

    override suspend fun healthCheck(): ExtensionHealthState {
        if (config.botToken.isBlank()) return ExtensionHealthState.AuthRequired
        val url = "${config.normalizedBaseUrl()}/bot${config.botToken}/getMe"
        val res = transport.get(url)
        if (res.isFailure) {
            val code = (res.exceptionOrNull() as? YouTubeHttpException)?.statusCode
            return if (code == 401 || code == 403) {
                ExtensionHealthState.AuthRequired
            } else {
                ExtensionHealthState.Error(sanitizeMessage(res.exceptionOrNull()?.message ?: "Telegram health check failed"))
            }
        }
        val ok = runCatching { json.parseToJsonElement(res.getOrThrow()).jsonObject["ok"]?.jsonPrimitive?.contentOrNull }.getOrNull()
        return if (ok == "true") ExtensionHealthState.Ready else ExtensionHealthState.AuthRequired
    }

    override suspend fun search(
        query: String,
        category: YouTubeSearchCategory,
    ): List<Track> {
        val needle = query.trim().lowercase()
        val matched = if (needle.isEmpty()) {
            config.cachedAudioEntries
        } else {
            config.cachedAudioEntries.filter { entry ->
                entry.title.lowercase().contains(needle) ||
                    entry.performer.lowercase().contains(needle) ||
                    entry.fileName.lowercase().contains(needle)
            }
        }
        return matched.mapIndexed { idx, entry ->
            Track(
                id = entry.fileId.hashCode().toLong() + idx,
                title = entry.title.ifBlank { entry.fileName.ifBlank { "Telegram Audio" } },
                artist = entry.performer.ifBlank { "Unknown Artist" },
                album = "Telegram Library",
                albumId = 0L,
                durationMs = entry.durationSec * 1000L,
                contentUri = null,
                artUri = null,
                ytVideoId = entry.fileId,
                isLossless = entry.mimeType.contains("flac", ignoreCase = true),
                codecLabel = if (entry.mimeType.contains("flac", ignoreCase = true)) "FLAC" else "Telegram Audio",
            )
        }
    }

    override suspend fun resolveStream(
        trackId: String,
        quality: AudioQualityTier,
    ): StreamResolutionOutcome {
        if (config.botToken.isBlank()) {
            return StreamResolutionOutcome.Failure(
                YouTubeBackendError.LoginRequired(trackId, "Telegram bot token not configured"),
                emptyList(),
            )
        }
        val encodedFileId = URLEncoder.encode(trackId, "UTF-8")
        val getFileUrl = "${config.normalizedBaseUrl()}/bot${config.botToken}/getFile?file_id=$encodedFileId"
        val body = transport.get(getFileUrl).getOrElse { ex ->
            val code = (ex as? YouTubeHttpException)?.statusCode
            return if (code == 401 || code == 403) {
                StreamResolutionOutcome.Failure(
                    YouTubeBackendError.LoginRequired(trackId, "Telegram bot unauthorized (HTTP $code)"),
                    emptyList(),
                )
            } else {
                StreamResolutionOutcome.Failure(
                    YouTubeBackendError.NetworkError(sanitizeMessage(ex.message ?: "Telegram getFile failed"), code),
                    emptyList(),
                )
            }
        }

        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return StreamResolutionOutcome.Failure(
                YouTubeBackendError.NetworkError("Malformed Telegram getFile JSON"),
                emptyList(),
            )
        val ok = root["ok"]?.jsonPrimitive?.contentOrNull == "true"
        if (!ok) {
            val errorCode = root["error_code"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
            val desc = sanitizeMessage(root["description"]?.jsonPrimitive?.contentOrNull ?: "Telegram error")
            return if (errorCode == 401 || errorCode == 403) {
                StreamResolutionOutcome.Failure(YouTubeBackendError.LoginRequired(trackId, desc), emptyList())
            } else {
                StreamResolutionOutcome.Failure(YouTubeBackendError.Unplayable(trackId, desc), emptyList())
            }
        }

        val filePath = root["result"]?.jsonObject?.get("file_path")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return StreamResolutionOutcome.Failure(
                YouTubeBackendError.Unplayable(trackId, "Missing file_path in Telegram getFile response"),
                emptyList(),
            )
        val fileSize = root["result"]?.jsonObject?.get("file_size")?.jsonPrimitive?.longOrNull ?: 0L
        val directUrl = "${config.normalizedBaseUrl()}/file/bot${config.botToken}/$filePath"
        val matchedEntry = config.cachedAudioEntries.firstOrNull { it.fileId == trackId }
        val mimeType = matchedEntry?.mimeType ?: "audio/mpeg"

        return StreamResolutionOutcome.Success(
            StreamResult(
                url = directUrl,
                mimeType = mimeType,
                bitrateKbps = if (mimeType.contains("flac", ignoreCase = true)) 1411 else 256,
                expiresAtEpochMs = System.currentTimeMillis() + 60L * 60L * 1000L,
                contentLength = fileSize,
                clientUsed = YouTubeClientContext.ANDROID_VR,
            )
        )
    }

    private fun sanitizeMessage(raw: String): String {
        val token = config.botToken.trim()
        return if (token.isNotEmpty()) raw.replace(token, "[REDACTED]") else raw
    }

    companion object {
        fun parseAudioMessageObject(audioObj: JsonObject): TelegramAudioEntry? {
            val fileId = audioObj["file_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: return null
            val performer = audioObj["performer"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val title = audioObj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val duration = audioObj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
            val mimeType = audioObj["mime_type"]?.jsonPrimitive?.contentOrNull ?: "audio/mpeg"
            val fileName = audioObj["file_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            return TelegramAudioEntry(
                fileId = fileId,
                performer = performer,
                title = title,
                durationSec = duration,
                mimeType = mimeType,
                fileName = fileName,
            )
        }
    }
}
