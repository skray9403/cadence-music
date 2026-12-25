package com.cadence.music.applebridge

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class StreamingProvidersTest {

    private class MockTransport(
        private val onGet: (url: String, headers: Map<String, String>) -> Result<String>,
    ) : YouTubeHttpTransport {
        val lastHeaders = mutableListOf<Map<String, String>>()
        override suspend fun postJson(url: String, headers: Map<String, String>, body: String): Result<String> =
            Result.failure(UnsupportedOperationException("POST not expected"))
        override suspend fun get(url: String, headers: Map<String, String>): Result<String> {
            lastHeaders.add(headers)
            return onGet(url, headers)
        }
    }

    @Test
    fun jioSaavnDecryptsEncryptedMediaUrlAndAppliesQualityTier() {
        val plain = "https://aac.saavncdn.com/123/song_96.mp4"
        val encrypted = JioSaavnExtension.encryptMediaUrlForTesting(plain)

        assertEquals(
            "https://aac.saavncdn.com/123/song_96.mp4",
            JioSaavnExtension.decryptMediaUrl(encrypted, AudioQualityTier.LOW),
        )
        assertEquals(
            "https://aac.saavncdn.com/123/song_160.mp4",
            JioSaavnExtension.decryptMediaUrl(encrypted, AudioQualityTier.MEDIUM),
        )
        assertEquals(
            "https://aac.saavncdn.com/123/song_320.mp4",
            JioSaavnExtension.decryptMediaUrl(encrypted, AudioQualityTier.HIGH),
        )
        assertEquals(
            "https://c.saavncdn.com/123/cover-500x500.jpg",
            JioSaavnExtension.upscaleArtworkUrl("https://c.saavncdn.com/123/cover-150x150.jpg"),
        )
    }

    @Test
    fun jioSaavnSearchAndUpNextParseOfflineJsonFixtures() = runBlocking {
        val encrypted = JioSaavnExtension.encryptMediaUrlForTesting("https://aac.saavncdn.com/99/track_96.mp4")
        val searchJson = """
            {"results":[
              {"id":"js1","title":"Amber Sky","image":"https://c.saavncdn.com/99/art-150x150.jpg",
               "more_info":{"album":"Horizon","duration":"210","encrypted_media_url":"$encrypted",
               "artistMap":{"primary_artists":[{"name":"Kairo Solis"}]}}}
            ]}
        """.trimIndent()
        val detailsJson = """
            {"songs":[{"id":"js1","more_info":{"encrypted_media_url":"$encrypted"}}]}
        """.trimIndent()
        val recoJson = """
            [{"id":"js2","title":"Golden Mist","subtitle":"Maya Rao","image":"https://c.saavncdn.com/100/art-150x150.jpg","more_info":{"album":"Dawn","duration":"195"}}]
        """.trimIndent()

        val transport = MockTransport { url, _ ->
            when {
                url.contains("search.getResults") -> Result.success(searchJson)
                url.contains("song.getDetails") -> Result.success(detailsJson)
                url.contains("reco.getreco") -> Result.success(recoJson)
                else -> Result.failure(IllegalArgumentException("Unexpected URL: $url"))
            }
        }
        val ext = JioSaavnExtension(JioSaavnConfig(), transport)

        val tracks = ext.search("Amber")
        assertEquals(1, tracks.size)
        assertEquals("Amber Sky", tracks[0].title)
        assertEquals("Kairo Solis", tracks[0].artist)
        assertEquals(210_000L, tracks[0].durationMs)
        assertEquals("https://c.saavncdn.com/99/art-500x500.jpg", tracks[0].artUri)

        val stream = (ext.resolveStream("js1", AudioQualityTier.HIGH) as StreamResolutionOutcome.Success).stream
        assertEquals(320, stream.bitrateKbps)
        assertTrue(stream.url.endsWith("_320.mp4"))

        val upNext = ext.getUpNext("js1")
        assertEquals(1, upNext.size)
        assertEquals("Golden Mist", upNext[0].title)
    }

    @Test
    fun deezerSearchStreamAndRadioParseOfflineJsonFixtures() = runBlocking {
        val searchJson = """
            {"data":[
              {"id":1001,"title":"Midnight Velvet","duration":204,"artist":{"name":"Clara Vance"},
               "album":{"title":"Echoes","cover_xl":"https://e-cdns-images.dzcdn.net/cover_xl.jpg"}}
            ]}
        """.trimIndent()
        val trackJson = """
            {"id":1001,"preview":"https://cdns-preview.dzcdn.net/stream.mp3"}
        """.trimIndent()
        val radioJson = """
            {"data":[
              {"id":1002,"title":"Silver Echo","duration":188,"artist":{"name":"Lukas Lindholm"},
               "album":{"title":"Snow","cover_big":"https://e-cdns-images.dzcdn.net/cover_big.jpg"}}
            ]}
        """.trimIndent()

        val transport = MockTransport { url, _ ->
            when {
                url.contains("/search?") -> Result.success(searchJson)
                url.contains("/track/1001/radio") -> Result.success(radioJson)
                url.contains("/track/1001") -> Result.success(trackJson)
                else -> Result.failure(IllegalArgumentException("Unexpected URL: $url"))
            }
        }
        val ext = DeezerExtension(DeezerConfig(arlCookie = "my_arl"), transport)

        val tracks = ext.search("Midnight")
        assertEquals(1, tracks.size)
        assertEquals("Midnight Velvet", tracks[0].title)
        assertEquals(204_000L, tracks[0].durationMs)
        assertEquals("https://e-cdns-images.dzcdn.net/cover_xl.jpg", tracks[0].artUri)
        assertEquals("arl=my_arl", transport.lastHeaders.first()["Cookie"])

        val stream = (ext.resolveStream("1001", AudioQualityTier.HIGH) as StreamResolutionOutcome.Success).stream
        assertEquals("https://cdns-preview.dzcdn.net/stream.mp3", stream.url)
        assertEquals(320, stream.bitrateKbps)

        val radio = ext.getUpNext("1001")
        assertEquals(1, radio.size)
        assertEquals("Silver Echo", radio[0].title)
    }

    @Test
    fun tidalSearchAndBase64BtsManifestDecodeLosslessStream() = runBlocking {
        val btsJson = """{"mimeType":"audio/flac","codecs":"flac","urls":["https://sp-ad-fa.audio.tidal.com/lossless.flac"]}"""
        val btsB64 = Base64.getEncoder().encodeToString(btsJson.toByteArray(Charsets.UTF_8))

        val searchJson = """
            {"items":[
              {"id":555,"title":"Fjord Breeze","duration":245,"audioQuality":"HI_RES_LOSSLESS",
               "artist":{"name":"Mina Kurosawa"},"album":{"title":"Nordic","cover":"1111-2222-3333"}}
            ]}
        """.trimIndent()
        val playbackJson = """
            {"manifestMimeType":"application/vnd.tidal.bts","manifest":"$btsB64"}
        """.trimIndent()

        val transport = MockTransport { url, _ ->
            when {
                url.contains("/v1/search/tracks") -> Result.success(searchJson)
                url.contains("/playbackinfopostpaywall") -> Result.success(playbackJson)
                else -> Result.failure(IllegalArgumentException("Unexpected URL: $url"))
            }
        }
        val ext = TidalExtension(TidalConfig(accessToken = "tok_abc", countryCode = "US"), transport)

        val tracks = ext.search("Fjord")
        assertEquals(1, tracks.size)
        assertEquals("Fjord Breeze", tracks[0].title)
        assertTrue(tracks[0].isLossless)
        assertEquals("Hi-Res FLAC", tracks[0].codecLabel)
        assertEquals("https://resources.tidal.com/images/1111/2222/3333/640x640.jpg", tracks[0].artUri)
        assertEquals("Bearer tok_abc", transport.lastHeaders.first()["Authorization"])

        val stream = (ext.resolveStream("555", AudioQualityTier.HIGH) as StreamResolutionOutcome.Success).stream
        assertEquals("https://sp-ad-fa.audio.tidal.com/lossless.flac", stream.url)
        assertEquals("audio/flac", stream.mimeType)
        assertEquals(1411, stream.bitrateKbps)
    }

    @Test
    fun tidalHealthCheckReturnsAuthRequiredOnHttp401() = runBlocking {
        val ext = TidalExtension(
            TidalConfig(accessToken = "expired_tok"),
            MockTransport { _, _ -> Result.failure(YouTubeHttpException(401, "Unauthorized")) },
        )
        assertEquals(ExtensionHealthState.AuthRequired, ext.healthCheck())
    }

    @Test
    fun telegramAudioCatalogSearchAndGetFileStreamResolution() = runBlocking {
        val audioJson = """
            {"file_id":"BQACAgIAAx0","performer":"Soren Lind","title":"Crimson Horizon","duration":230,"mime_type":"audio/flac","file_name":"crimson.flac"}
        """.trimIndent()
        val entry = TelegramAudioExtension.parseAudioMessageObject(Json.parseToJsonElement(audioJson).jsonObject)
        assertNotNull(entry)

        val getFileJson = """
            {"ok":true,"result":{"file_id":"BQACAgIAAx0","file_size":28000000,"file_path":"music/crimson.flac"}}
        """.trimIndent()
        val transport = MockTransport { _, _ -> Result.success(getFileJson) }
        val ext = TelegramAudioExtension(
            TelegramAudioConfig(
                botToken = "12345:SECRET_TOKEN",
                chatId = "-100123",
                cachedAudioEntries = listOf(entry!!),
            ),
            transport,
        )

        val tracks = ext.search("crimson")
        assertEquals(1, tracks.size)
        assertEquals("Crimson Horizon", tracks[0].title)
        assertTrue(tracks[0].isLossless)

        val stream = (ext.resolveStream("BQACAgIAAx0", AudioQualityTier.HIGH) as StreamResolutionOutcome.Success).stream
        assertEquals("https://api.telegram.org/file/bot12345:SECRET_TOKEN/music/crimson.flac", stream.url)
        assertEquals("audio/flac", stream.mimeType)
        assertEquals(28_000_000L, stream.contentLength)
    }

    @Test
    fun telegramAudioReturnsAuthRequiredOnUnauthorizedBotToken() = runBlocking {
        val secretToken = "99999:SUPER_SECRET_DO_NOT_LEAK"
        val ext = TelegramAudioExtension(
            TelegramAudioConfig(botToken = secretToken),
            MockTransport { _, _ -> Result.failure(YouTubeHttpException(401, "Unauthorized for $secretToken")) },
        )
        assertEquals(ExtensionHealthState.AuthRequired, ext.healthCheck())

        val outcome = ext.resolveStream("file_1")
        assertTrue(outcome is StreamResolutionOutcome.Failure)
        val err = (outcome as StreamResolutionOutcome.Failure).error
        assertTrue(err is YouTubeBackendError.LoginRequired)
        assertFalse((err as YouTubeBackendError.LoginRequired).reason.contains(secretToken))
    }

    @Test
    fun allFourStreamingProvidersFederateCleanlyInsideCadenceExtensionEngine() = runBlocking {
        val engine = CadenceExtensionEngine()
        val transport = MockTransport { url, _ ->
            when {
                url.contains("jiosaavn.com") -> Result.success(
                    """{"results":[{"id":"js1","title":"Shared Song","more_info":{"album":"A","duration":"200","artistMap":{"primary_artists":[{"name":"Artist One"}]}}}]}"""
                )
                url.contains("api.deezer.com") -> Result.success(
                    """{"data":[{"id":2,"title":"Deezer Track","duration":180,"artist":{"name":"Artist Two"},"album":{"title":"B"}}]}"""
                )
                url.contains("api.tidal.com") -> Result.failure(RuntimeException("Tidal temporary outage"))
                else -> Result.failure(IllegalArgumentException("Unexpected URL: $url"))
            }
        }
        val tgEntry = TelegramAudioEntry(
            fileId = "tg_1",
            performer = "Artist Three",
            title = "Telegram Only",
            durationSec = 190,
            mimeType = "audio/mpeg",
        )

        registerStreamingProviders(
            engine = engine,
            transport = transport,
            jioSaavnConfig = JioSaavnConfig(priority = 95),
            deezerConfig = DeezerConfig(priority = 90),
            tidalConfig = TidalConfig(accessToken = "tok", priority = 105),
            telegramAudioConfig = TelegramAudioConfig(botToken = "bot", cachedAudioEntries = listOf(tgEntry), priority = 80),
        )

        assertEquals(4, engine.descriptors.value.size)

        // Federated search isolates Tidal's exception while returning results from JioSaavn, Deezer, and Telegram
        val results = engine.searchAcrossEnabled("")
        assertEquals(3, results.size)
        assertEquals(listOf("Shared Song", "Deezer Track", "Telegram Only"), results.map { it.title })

        val tidalHealth = engine.descriptors.value.first { it.manifest.id == "provider.tidal" }.health
        assertTrue(tidalHealth is ExtensionHealthState.Error)
        val jioHealth = engine.descriptors.value.first { it.manifest.id == "provider.jiosaavn" }.health
        assertTrue(jioHealth is ExtensionHealthState.Ready)
    }
}
