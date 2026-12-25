package com.cadence.music.applebridge

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalServerExtensionsTest {

    private val subsonicConfig = ExternalServerConfig(
        id = "server.navidrome",
        displayName = "My Navidrome",
        type = ExternalServerType.OPENSUBSONIC_NAVIDROME,
        baseUrl = "https://music.home.local/",
        username = "sumit",
        passwordOrApiKey = "s3cr3t",
        allowTranscoding = true,
        maxBitRateKbps = 96,
    )

    private val jellyfinConfig = ExternalServerConfig(
        id = "server.jellyfin",
        displayName = "Home Jellyfin",
        type = ExternalServerType.JELLYFIN,
        baseUrl = "https://jf.home.local/",
        username = "sumit",
        passwordOrApiKey = "jf_api_key_123",
        allowTranscoding = true,
        maxBitRateKbps = 128,
    )

    private class MockGetTransport(
        private val handler: (url: String, headers: Map<String, String>) -> Result<String>,
    ) : YouTubeHttpTransport {
        val requestedUrls = mutableListOf<String>()
        val requestedHeaders = mutableListOf<Map<String, String>>()
        override suspend fun postJson(url: String, headers: Map<String, String>, body: String): Result<String> =
            Result.failure(UnsupportedOperationException("POST not expected"))
        override suspend fun get(url: String, headers: Map<String, String>): Result<String> {
            requestedUrls.add(url)
            requestedHeaders.add(headers)
            return handler(url, headers)
        }
    }

    @Test
    fun openSubsonicAuthComputesSaltedMd5TokenAndNormalizesBaseUrl() {
        val expectedToken = ExternalServerAuth.md5Hex("s3cr3t" + "abc123")
        assertEquals(expectedToken, ExternalServerAuth.openSubsonicToken("s3cr3t", "abc123"))
        assertEquals("https://music.home.local", subsonicConfig.normalizedBaseUrl())

        val qs = ExternalServerAuth.buildOpenSubsonicQueryParams(subsonicConfig, "abc123")
        assertTrue(qs.contains("u=sumit"))
        assertTrue(qs.contains("t=$expectedToken"))
        assertTrue(qs.contains("s=abc123"))
        assertTrue(qs.contains("v=1.16.1"))
        assertTrue(qs.contains("c=Cadence"))
        assertTrue(qs.contains("f=json"))
    }

    @Test
    fun openSubsonicPingReturnsReadyOnOkAndAuthRequiredOnCode40() = runBlocking {
        val okExt = OpenSubsonicExtension(
            config = subsonicConfig,
            transport = MockGetTransport { _, _ ->
                Result.success("""{"subsonic-response":{"status":"ok","version":"1.16.1"}}""")
            },
            saltProvider = { "salt1" },
        )
        assertEquals(ExtensionHealthState.Ready, okExt.healthCheck())

        val authFailExt = OpenSubsonicExtension(
            config = subsonicConfig,
            transport = MockGetTransport { _, _ ->
                Result.success("""{"subsonic-response":{"status":"failed","error":{"code":40,"message":"Wrong username or password"}}}""")
            },
            saltProvider = { "salt1" },
        )
        assertEquals(ExtensionHealthState.AuthRequired, authFailExt.healthCheck())
    }

    @Test
    fun openSubsonicSearchStreamAndSimilarSongsWorkCorrectly() = runBlocking {
        val searchJson = """
            {"subsonic-response":{"status":"ok","searchResult3":{"song":[
              {"id":"s1","title":"FLAC Dream","artist":"Kairo","album":"Skies","duration":215,"suffix":"flac","coverArt":"c1"}
            ]}}}
        """.trimIndent()
        val similarJson = """
            {"subsonic-response":{"status":"ok","similarSongs2":{"song":[
              {"id":"s2","title":"Echo Drift","artist":"Clara","album":"North","duration":180,"suffix":"mp3","coverArt":"c2"}
            ]}}}
        """.trimIndent()
        val transport = MockGetTransport { url, _ ->
            when {
                url.contains("/rest/search3.view") -> Result.success(searchJson)
                url.contains("/rest/getSimilarSongs2.view") -> Result.success(similarJson)
                else -> Result.failure(IllegalArgumentException("Unexpected URL: $url"))
            }
        }
        val ext = OpenSubsonicExtension(subsonicConfig, transport, saltProvider = { "fixedsalt" })

        val songs = ext.search("FLAC")
        assertEquals(1, songs.size)
        assertEquals("FLAC Dream", songs[0].title)
        assertEquals(215_000L, songs[0].durationMs)
        assertTrue(songs[0].isLossless)
        assertTrue(songs[0].artUri!!.contains("/rest/getCoverArt.view"))
        assertTrue(songs[0].artUri!!.contains("id=c1"))

        val highStream = (ext.resolveStream("s1", AudioQualityTier.HIGH) as StreamResolutionOutcome.Success).stream
        assertEquals("audio/flac", highStream.mimeType)
        assertTrue(!highStream.url.contains("maxBitRate="))

        val lowStream = (ext.resolveStream("s1", AudioQualityTier.LOW) as StreamResolutionOutcome.Success).stream
        assertEquals("audio/mpeg", lowStream.mimeType)
        assertTrue(lowStream.url.contains("maxBitRate=96"))

        val similar = ext.getUpNext("s1")
        assertEquals(1, similar.size)
        assertEquals("Echo Drift", similar[0].title)
    }

    @Test
    fun openSubsonicStructuredLyricsMapsToSyncedLyricsDocument() = runBlocking {
        val lyricsJson = """
            {
              "subsonic-response": {
                "status": "ok",
                "lyricsList": {
                  "structuredLyrics": [
                    {
                      "synced": true,
                      "line": [
                        {"start": 5000, "value": "First synced line"},
                        {"start": 9500, "value": "Second synced line"}
                      ]
                    }
                  ]
                }
              }
            }
        """.trimIndent()
        val ext = OpenSubsonicExtension(
            subsonicConfig,
            MockGetTransport { _, _ -> Result.success(lyricsJson) },
            saltProvider = { "salt" },
        )
        val doc = ext.getLyrics(
            com.cadence.music.model.Track(1L, "Song", "Artist", "Album", 0L, 120_000L, null, null, ytVideoId = "s1")
        )
        assertNotNull(doc)
        assertTrue(doc!!.isSynced)
        assertEquals("OpenSubsonic", doc.source)
        assertEquals(2, doc.lines.size)
        assertEquals(5000L, doc.lines[0].startMs)
        assertEquals(9500L, doc.lines[0].endMs)
        assertEquals("First synced line", doc.lines[0].text)
    }

    @Test
    fun jellyfinSearchAndStreamResolutionConvertTicksAndBuildUrls() = runBlocking {
        val itemsJson = """
            {"Items":[
              {"Id":"jf_101","Name":"Blue Fjord","Artists":["Mina Kurosawa"],"Album":"Winter","RunTimeTicks":2400000000}
            ]}
        """.trimIndent()
        val transport = MockGetTransport { _, _ -> Result.success(itemsJson) }
        val ext = JellyfinMusicExtension(jellyfinConfig, transport)

        val tracks = ext.search("Blue")
        assertEquals(1, tracks.size)
        assertEquals("Blue Fjord", tracks[0].title)
        assertEquals(240_000L, tracks[0].durationMs)
        assertEquals("https://jf.home.local/Items/jf_101/Images/Primary", tracks[0].artUri)
        assertEquals("jf_api_key_123", transport.requestedHeaders.first()["X-Emby-Token"])

        val stream = (ext.resolveStream("jf_101", AudioQualityTier.HIGH) as StreamResolutionOutcome.Success).stream
        assertEquals("https://jf.home.local/Audio/jf_101/stream?static=true&api_key=jf_api_key_123", stream.url)

        val lowStream = (ext.resolveStream("jf_101", AudioQualityTier.LOW) as StreamResolutionOutcome.Success).stream
        assertTrue(lowStream.url.contains("audioBitRate=128000"))
    }

    @Test
    fun jellyfinInstantMixAndHttp401HealthCheck() = runBlocking {
        val mixJson = """
            {"Items":[
              {"Id":"jf_mix1","Name":"Night Echo","AlbumArtist":"Clara Vance","Album":"Dusk","RunTimeTicks":1800000000}
            ]}
        """.trimIndent()
        val okExt = JellyfinMusicExtension(jellyfinConfig, MockGetTransport { _, _ -> Result.success(mixJson) })
        val mix = okExt.getUpNext("jf_101")
        assertEquals(1, mix.size)
        assertEquals("Night Echo", mix[0].title)
        assertEquals(180_000L, mix[0].durationMs)

        val unauthorizedExt = JellyfinMusicExtension(
            jellyfinConfig,
            MockGetTransport { _, _ -> Result.failure(YouTubeHttpException(401, "Unauthorized")) },
        )
        assertEquals(ExtensionHealthState.AuthRequired, unauthorizedExt.healthCheck())
    }

    @Test
    fun externalServersRegisterAndFederateInsideExtensionEngine() = runBlocking {
        val engine = CadenceExtensionEngine()
        val subsonic = OpenSubsonicExtension(
            subsonicConfig,
            MockGetTransport { _, _ ->
                Result.success("""{"subsonic-response":{"status":"ok","searchResult3":{"song":[{"id":"s1","title":"Shared Track","artist":"Artist A","album":"Al","duration":200,"suffix":"flac","coverArt":"c1"}]}}}""")
            },
            saltProvider = { "s" },
            priority = 120,
        )
        val jellyfin = JellyfinMusicExtension(
            jellyfinConfig,
            MockGetTransport { _, _ ->
                Result.success("""{"Items":[{"Id":"jf1","Name":"shared track","Artists":["artist a"],"Album":"Al","RunTimeTicks":2000000000},{"Id":"jf2","Name":"Jellyfin Exclusive","Artists":["Artist B"],"Album":"B","RunTimeTicks":1500000000}]}""")
            },
            priority = 110,
        )
        engine.register(subsonic)
        engine.register(jellyfin)

        val results = engine.searchAcrossEnabled("shared")
        assertEquals(2, results.size)
        assertEquals("Shared Track", results[0].title)
        assertTrue(results[0].isLossless) // Higher-priority OpenSubsonic FLAC kept
        assertEquals("Jellyfin Exclusive", results[1].title)
    }
}
