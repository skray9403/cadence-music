package com.cadence.music.applebridge

data class JioSaavnConfig(
    val id: String = "provider.jiosaavn",
    val displayName: String = "JioSaavn",
    val baseUrl: String = "https://www.jiosaavn.com",
    val priority: Int = 95,
    val enabled: Boolean = true,
) {
    fun normalizedBaseUrl(): String = baseUrl.trim().trimEnd('/')
}

data class DeezerConfig(
    val id: String = "provider.deezer",
    val displayName: String = "Deezer",
    val baseUrl: String = "https://api.deezer.com",
    val arlCookie: String? = null,
    val priority: Int = 90,
    val enabled: Boolean = true,
) {
    fun normalizedBaseUrl(): String = baseUrl.trim().trimEnd('/')
}

data class TidalConfig(
    val id: String = "provider.tidal",
    val displayName: String = "Tidal",
    val baseUrl: String = "https://api.tidal.com",
    val accessToken: String = "",
    val countryCode: String = "US",
    val priority: Int = 105,
    val enabled: Boolean = true,
) {
    fun normalizedBaseUrl(): String = baseUrl.trim().trimEnd('/')
}

data class TelegramAudioEntry(
    val fileId: String,
    val performer: String,
    val title: String,
    val durationSec: Long,
    val mimeType: String = "audio/mpeg",
    val fileName: String = "",
)

data class TelegramAudioConfig(
    val id: String = "provider.telegram",
    val displayName: String = "Telegram Audio",
    val botApiBaseUrl: String = "https://api.telegram.org",
    val botToken: String = "",
    val chatId: String = "",
    val cachedAudioEntries: List<TelegramAudioEntry> = emptyList(),
    val priority: Int = 80,
    val enabled: Boolean = true,
) {
    fun normalizedBaseUrl(): String = botApiBaseUrl.trim().trimEnd('/')
}

object StreamingProviderQuality {
    fun jioSaavnBitrateSuffix(quality: AudioQualityTier): String = when (quality) {
        AudioQualityTier.LOW -> "_96.mp4"
        AudioQualityTier.MEDIUM -> "_160.mp4"
        AudioQualityTier.HIGH -> "_320.mp4"
    }

    fun jioSaavnBitrateKbps(quality: AudioQualityTier): Int = when (quality) {
        AudioQualityTier.LOW -> 96
        AudioQualityTier.MEDIUM -> 160
        AudioQualityTier.HIGH -> 320
    }

    fun tidalAudioQualityParam(quality: AudioQualityTier): String = when (quality) {
        AudioQualityTier.LOW -> "LOW"
        AudioQualityTier.MEDIUM -> "HIGH"
        AudioQualityTier.HIGH -> "LOSSLESS"
    }

    fun tidalBitrateKbps(quality: AudioQualityTier): Int = when (quality) {
        AudioQualityTier.LOW -> 96
        AudioQualityTier.MEDIUM -> 320
        AudioQualityTier.HIGH -> 1411
    }
}

/**
 * Registers all configured pure-Kotlin R8 streaming providers into R6's [CadenceExtensionEngine].
 */
fun registerStreamingProviders(
    engine: CadenceExtensionEngine,
    transport: YouTubeHttpTransport = DefaultYouTubeHttpTransport,
    jioSaavnConfig: JioSaavnConfig? = null,
    deezerConfig: DeezerConfig? = null,
    tidalConfig: TidalConfig? = null,
    telegramAudioConfig: TelegramAudioConfig? = null,
) {
    jioSaavnConfig?.let {
        engine.register(JioSaavnExtension(it, transport, priority = it.priority, enabled = it.enabled))
    }
    deezerConfig?.let {
        engine.register(DeezerExtension(it, transport, priority = it.priority, enabled = it.enabled))
    }
    tidalConfig?.let {
        engine.register(TidalExtension(it, transport, priority = it.priority, enabled = it.enabled))
    }
    telegramAudioConfig?.let {
        engine.register(TelegramAudioExtension(it, transport, priority = it.priority, enabled = it.enabled))
    }
}
