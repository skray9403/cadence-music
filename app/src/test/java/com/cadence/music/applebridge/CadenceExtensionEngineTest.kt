package com.cadence.music.applebridge

import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.lyrics.SyncedLyricLine
import com.cadence.music.model.Track
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CadenceExtensionEngineTest {

    private fun sampleTrack(id: Long, title: String, artist: String, videoId: String? = null) = Track(
        id = id,
        title = title,
        artist = artist,
        album = "Test Album",
        albumId = 0L,
        durationMs = 200_000L,
        contentUri = null,
        artUri = null,
        ytVideoId = videoId,
    )

    private class FakeExtension(
        override val manifest: ExtensionManifest,
        private val onSearch: suspend (String) -> List<Track> = { emptyList() },
        private val onResolve: suspend (String, AudioQualityTier) -> StreamResolutionOutcome = { id, _ ->
            StreamResolutionOutcome.Failure(
                YouTubeBackendError.Unplayable(id, "Not implemented"),
                emptyList(),
            )
        },
        private val onLyrics: suspend (Track) -> LyricsDocument? = { null },
    ) : CadenceMusicExtension {
        override suspend fun search(query: String, category: YouTubeSearchCategory): List<Track> = onSearch(query)
        override suspend fun resolveStream(trackId: String, quality: AudioQualityTier): StreamResolutionOutcome =
            onResolve(trackId, quality)
        override suspend fun getLyrics(track: Track): LyricsDocument? = onLyrics(track)
    }

    @Test
    fun registryTracksEnableDisablePriorityAndUnregisterInStateFlow() {
        val engine = CadenceExtensionEngine()
        val extA = FakeExtension(
            ExtensionManifest("ext.alpha", "Alpha", "1.0", "A", setOf(ExtensionCapability.SEARCH), priority = 10)
        )
        val extB = FakeExtension(
            ExtensionManifest("ext.beta", "Beta", "1.0", "B", setOf(ExtensionCapability.SEARCH), priority = 50)
        )

        engine.register(extA)
        engine.register(extB)
        assertEquals(listOf("ext.beta", "ext.alpha"), engine.descriptors.value.map { it.manifest.id })

        engine.setPriority("ext.alpha", 100)
        assertEquals(listOf("ext.alpha", "ext.beta"), engine.descriptors.value.map { it.manifest.id })

        engine.setEnabled("ext.alpha", false)
        val alphaDesc = engine.descriptors.value.first { it.manifest.id == "ext.alpha" }
        assertTrue(alphaDesc.health is ExtensionHealthState.Disabled)

        engine.unregister("ext.beta")
        assertEquals(listOf("ext.alpha"), engine.descriptors.value.map { it.manifest.id })
    }

    @Test
    fun federatedSearchMergesAndDeduplicatesAcrossEnabledExtensions() = runBlocking {
        val engine = CadenceExtensionEngine()
        val high = FakeExtension(
            ExtensionManifest("ext.high", "High", "1.0", "A", setOf(ExtensionCapability.SEARCH), priority = 90),
            onSearch = {
                listOf(
                    sampleTrack(1L, "Starlight", "Nova Echo", "v1"),
                    sampleTrack(2L, "Moonrise", "Kairo Solis", "v2"),
                )
            },
        )
        val low = FakeExtension(
            ExtensionManifest("ext.low", "Low", "1.0", "B", setOf(ExtensionCapability.SEARCH), priority = 20),
            onSearch = {
                listOf(
                    sampleTrack(3L, " starlight ", "nova  echo", "v1_dup"),
                    sampleTrack(4L, "Solar Flare", "Mina Kurosawa", "v3"),
                )
            },
        )
        engine.register(high)
        engine.register(low)

        val results = engine.searchAcrossEnabled("starlight")
        assertEquals(3, results.size)
        assertEquals(listOf("Starlight", "Moonrise", "Solar Flare"), results.map { it.title })
        assertEquals("v1", results.first().ytVideoId)
    }

    @Test
    fun faultIsolationMarksFailingExtensionErrorWithoutBreakingHealthyResults() = runBlocking {
        val engine = CadenceExtensionEngine()
        val broken = FakeExtension(
            ExtensionManifest("ext.broken", "Broken", "1.0", "A", setOf(ExtensionCapability.SEARCH), priority = 100),
            onSearch = { throw IllegalStateException("Boom timeout") },
        )
        val healthy = FakeExtension(
            ExtensionManifest("ext.healthy", "Healthy", "1.0", "B", setOf(ExtensionCapability.SEARCH), priority = 50),
            onSearch = { listOf(sampleTrack(10L, "Azure Tide", "Mina Kurosawa", "v10")) },
        )
        engine.register(broken)
        engine.register(healthy)

        val results = engine.searchAcrossEnabled("azure")
        assertEquals(1, results.size)
        assertEquals("Azure Tide", results.first().title)

        val brokenHealth = engine.descriptors.value.first { it.manifest.id == "ext.broken" }.health
        assertTrue(brokenHealth is ExtensionHealthState.Error)
        assertEquals("Boom timeout", (brokenHealth as ExtensionHealthState.Error).message)

        val healthyHealth = engine.descriptors.value.first { it.manifest.id == "ext.healthy" }.health
        assertTrue(healthyHealth is ExtensionHealthState.Ready)
    }

    @Test
    fun resolveStreamFallsBackAcrossExtensionsWhenPreferredReturnsUnplayable() = runBlocking {
        val engine = CadenceExtensionEngine()
        val callOrder = mutableListOf<String>()

        val primary = FakeExtension(
            ExtensionManifest("ext.primary", "Primary", "1.0", "A", setOf(ExtensionCapability.STREAM_RESOLVE), priority = 100),
            onResolve = { id, _ ->
                callOrder.add("ext.primary")
                StreamResolutionOutcome.Failure(
                    YouTubeBackendError.Unplayable(id, "Region locked"),
                    listOf(YouTubeClientContext.ANDROID_VR),
                )
            },
        )
        val backup = FakeExtension(
            ExtensionManifest("ext.backup", "Backup", "1.0", "B", setOf(ExtensionCapability.STREAM_RESOLVE), priority = 50),
            onResolve = { _, _ ->
                callOrder.add("ext.backup")
                StreamResolutionOutcome.Success(
                    StreamResult(
                        url = "https://example.com/audio.webm",
                        mimeType = "audio/webm; codecs=\"opus\"",
                        bitrateKbps = 160,
                        expiresAtEpochMs = 1_800_000_000_000L,
                        contentLength = 5_000_000L,
                        clientUsed = YouTubeClientContext.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
                    )
                )
            },
        )
        engine.register(primary)
        engine.register(backup)

        val outcome = engine.resolveStreamWithFallback("vid_99", preferredExtensionId = "ext.primary")
        assertTrue(outcome is StreamResolutionOutcome.Success)
        assertEquals(listOf("ext.primary", "ext.backup"), callOrder)
        assertEquals(160, (outcome as StreamResolutionOutcome.Success).stream.bitrateKbps)
    }

    @Test
    fun resolveLyricsPrefersSyncedLyricsOverPlainTextAcrossExtensions() = runBlocking {
        val engine = CadenceExtensionEngine()
        val plainDoc = LyricsDocument(
            lines = listOf(SyncedLyricLine(0L, 4000L, "Plain lyric line")),
            source = "PLAIN_EXT",
            isSynced = false,
        )
        val syncedDoc = LyricsDocument(
            lines = listOf(SyncedLyricLine(12_000L, 16_000L, "Synced lyric line")),
            source = "SYNCED_EXT",
            isSynced = true,
        )
        val plainExt = FakeExtension(
            ExtensionManifest("ext.plain", "Plain", "1.0", "A", setOf(ExtensionCapability.LYRICS), priority = 100),
            onLyrics = { plainDoc },
        )
        val syncedExt = FakeExtension(
            ExtensionManifest("ext.synced", "Synced", "1.0", "B", setOf(ExtensionCapability.LYRICS), priority = 50),
            onLyrics = { syncedDoc },
        )
        engine.register(plainExt)
        engine.register(syncedExt)

        val resolved = engine.resolveLyricsWithFallback(sampleTrack(1L, "Test", "Artist"))
        assertNotNull(resolved)
        assertTrue(resolved!!.isSynced)
        assertEquals("SYNCED_EXT", resolved.source)
    }

    @Test
    fun youtubeMusicExtensionDelegatesToInnerTubeClientWithMockTransport() = runBlocking {
        val searchJson = """
            {
              "contents": {
                "musicShelfRenderer": {
                  "contents": [{
                    "musicResponsiveListItemRenderer": {
                      "playlistItemData": { "videoId": "yt_abc" },
                      "flexColumns": [
                        { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Neon Pulse" }] } } },
                        { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Song" }, { "text": " • " }, { "text": "Kairo Solis" }, { "text": " • " }, { "text": "3:10" }] } } }
                      ]
                    }
                  }]
                }
              }
            }
        """.trimIndent()
        val transport = object : YouTubeHttpTransport {
            override suspend fun postJson(url: String, headers: Map<String, String>, body: String): Result<String> =
                Result.success(searchJson)
            override suspend fun get(url: String, headers: Map<String, String>): Result<String> =
                Result.success("""{"syncedLyrics":"[00:10.00] Hello world"}""")
        }

        val ytExt = YouTubeMusicExtension(YouTubeInnerTubeClient(transport))
        assertEquals("cadence.builtin.youtube", ytExt.manifest.id)
        assertTrue(ExtensionCapability.SEARCH in ytExt.manifest.capabilities)
        assertTrue(ExtensionCapability.STREAM_RESOLVE in ytExt.manifest.capabilities)
        assertTrue(ExtensionCapability.UP_NEXT_RADIO in ytExt.manifest.capabilities)
        assertTrue(ExtensionCapability.LYRICS in ytExt.manifest.capabilities)

        val tracks = ytExt.search("Neon Pulse")
        assertEquals(1, tracks.size)
        assertEquals("yt_abc", tracks.first().ytVideoId)

        val lyrics = ytExt.getLyrics(tracks.first())
        assertNotNull(lyrics)
        assertTrue(lyrics!!.isSynced)
    }

    @Test
    fun extensionManifestParserAcceptsValidCatalogAndRejectsUnsupportedEntries() {
        val catalogJson = """
            {
              "extensions": [
                {
                  "id": "community.jiosaavn",
                  "name": "JioSaavn",
                  "version": "1.2.0",
                  "author": "Cadence Community",
                  "capabilities": ["SEARCH", "STREAM_RESOLVE"],
                  "priority": 80,
                  "enabled": true,
                  "requiresAuth": false,
                  "homepageUrl": "https://example.com/ext"
                },
                {
                  "id": "bad.capability",
                  "name": "BadExt",
                  "version": "0.1.0",
                  "author": "Anon",
                  "capabilities": ["DYNAMIC_DEX_EXEC"],
                  "priority": 10
                },
                {
                  "id": "x",
                  "name": "",
                  "version": "1.0",
                  "author": "Anon",
                  "capabilities": ["SEARCH"]
                }
              ]
            }
        """.trimIndent()

        val parsed = ExtensionManifestParser.parseCatalog(catalogJson)
        assertEquals(1, parsed.manifests.size)
        assertEquals("community.jiosaavn", parsed.manifests.first().id)
        assertEquals(setOf(ExtensionCapability.SEARCH, ExtensionCapability.STREAM_RESOLVE), parsed.manifests.first().capabilities)
        assertEquals(2, parsed.rejectedEntries.size)
    }
}
