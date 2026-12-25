package com.cadence.music.applebridge

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeInnerTubeClientTest {

    private class FakeTransport(
        private val onPost: (url: String, headers: Map<String, String>, body: String) -> Result<String>,
        private val onGet: (url: String) -> Result<String> = { Result.failure(RuntimeException("Unexpected GET $it")) },
    ) : YouTubeHttpTransport {
        val postedBodies = mutableListOf<String>()
        override suspend fun postJson(url: String, headers: Map<String, String>, body: String): Result<String> {
            postedBodies.add(body)
            return onPost(url, headers, body)
        }
        override suspend fun get(url: String, headers: Map<String, String>): Result<String> = onGet(url)
    }

    @Test
    fun normalizeSquareArtworkUrlRewritesGoogleUserContentSuffixes() {
        assertEquals(
            "https://lh3.googleusercontent.com/abc123=w544-h544-l90-rj",
            YouTubeInnerTubeClient.normalizeSquareArtworkUrl("https://lh3.googleusercontent.com/abc123=w120-h120-l90-rj"),
        )
        assertEquals(
            "https://lh3.googleusercontent.com/xyz789=w544-h544-l90-rj",
            YouTubeInnerTubeClient.normalizeSquareArtworkUrl("https://lh3.googleusercontent.com/xyz789=s192"),
        )
        assertEquals(
            "https://lh3.googleusercontent.com/nosize=w544-h544-l90-rj",
            YouTubeInnerTubeClient.normalizeSquareArtworkUrl("https://lh3.googleusercontent.com/nosize"),
        )
        assertEquals(
            "https://example.com/cover.jpg",
            YouTubeInnerTubeClient.normalizeSquareArtworkUrl("https://example.com/cover.jpg"),
        )
    }

    @Test
    fun parseDurationMsHandlesMinutesSecondsAndHours() {
        assertEquals(222_000L, YouTubeInnerTubeClient.parseDurationMs("3:42"))
        assertEquals(3_735_000L, YouTubeInnerTubeClient.parseDurationMs("1:02:15"))
        assertEquals(45_000L, YouTubeInnerTubeClient.parseDurationMs("45"))
        assertEquals(0L, YouTubeInnerTubeClient.parseDurationMs(""))
    }

    @Test
    fun parseSearchResponseExtractsSongsMetadataArtworkAndExplicitBadge() {
        val searchJson = """
            {
              "contents": {
                "tabbedSearchResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "musicShelfRenderer": {
                              "contents": [{
                                "musicResponsiveListItemRenderer": {
                                  "playlistItemData": { "videoId": "vid_001" },
                                  "thumbnail": {
                                    "musicThumbnailRenderer": {
                                      "thumbnail": {
                                        "thumbnails": [
                                          { "url": "https://lh3.googleusercontent.com/track1=w60-h60-l90-rj", "width": 60, "height": 60 },
                                          { "url": "https://lh3.googleusercontent.com/track1=w120-h120-l90-rj", "width": 120, "height": 120 }
                                        ]
                                      }
                                    }
                                  },
                                  "badges": [{
                                    "musicInlineBadgeRenderer": {
                                      "icon": { "iconType": "MUSIC_EXPLICIT_BADGE" }
                                    }
                                  }],
                                  "flexColumns": [
                                    {
                                      "musicResponsiveListItemFlexColumnRenderer": {
                                        "text": { "runs": [{ "text": "Midnight Skyline" }] }
                                      }
                                    },
                                    {
                                      "musicResponsiveListItemFlexColumnRenderer": {
                                        "text": {
                                          "runs": [
                                            { "text": "Song" },
                                            { "text": " • " },
                                            { "text": "Nova Echo" },
                                            { "text": " • " },
                                            { "text": "Neon Dreams" },
                                            { "text": " • " },
                                            { "text": "3:42" }
                                          ]
                                        }
                                      }
                                    }
                                  ]
                                }
                              }]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """.trimIndent()

        val client = YouTubeInnerTubeClient(FakeTransport({ _, _, _ -> Result.success(searchJson) }))
        val results = runBlocking { client.search("Midnight Skyline", YouTubeSearchCategory.SONGS) }.getOrThrow()

        assertEquals(1, results.size)
        val item = results.first()
        assertEquals("vid_001", item.id)
        assertEquals("Midnight Skyline", item.title)
        assertEquals("Nova Echo", item.artist)
        assertEquals("Neon Dreams", item.album)
        assertEquals(222_000L, item.durationMs)
        assertEquals("https://lh3.googleusercontent.com/track1=w544-h544-l90-rj", item.artworkUrl)
        assertTrue(item.isExplicit)

        val track = item.toCadenceTrack(42L)
        assertEquals("vid_001", track.ytVideoId)
        assertFalse(track.isLossless)
    }

    @Test
    fun resolveStreamFallsBackAcrossClientsWhenPrimaryUnplayable() = runBlocking {
        val unplayableJson = """
            { "playabilityStatus": { "status": "UNPLAYABLE", "reason": "Video unavailable" } }
        """.trimIndent()
        val loginRequiredJson = """
            { "playabilityStatus": { "status": "LOGIN_REQUIRED", "reason": "Sign in to confirm you're not a bot" } }
        """.trimIndent()
        val okJson = """
            {
              "playabilityStatus": { "status": "OK" },
              "streamingData": {
                "adaptiveFormats": [
                  { "mimeType": "video/mp4; codecs=\"avc1.4d401f\"", "bitrate": 1200000, "url": "https://rr1.googlevideo.com/video" },
                  { "mimeType": "audio/webm; codecs=\"opus\"", "bitrate": 160000, "contentLength": "4123456", "url": "https://rr1.googlevideo.com/audio?expire=1790000000" }
                ]
              }
            }
        """.trimIndent()

        val transport = FakeTransport(onPost = { _, _, body ->
            when {
                body.contains("\"ANDROID_VR\"") -> Result.success(unplayableJson)
                body.contains("\"IOS\"") -> Result.success(loginRequiredJson)
                body.contains("\"TVHTML5_SIMPLY_EMBEDDED_PLAYER\"") -> Result.success(okJson)
                else -> Result.failure(IllegalStateException("Unexpected client body: $body"))
            }
        })

        val client = YouTubeInnerTubeClient(transport)
        val outcome = client.resolveStream("vid_fallback", AudioQualityTier.HIGH, nowEpochMs = 1_700_000_000_000L)

        assertTrue(outcome is StreamResolutionOutcome.Success)
        val stream = (outcome as StreamResolutionOutcome.Success).stream
        assertEquals(YouTubeClientContext.TVHTML5_SIMPLY_EMBEDDED_PLAYER, stream.clientUsed)
        assertEquals(160, stream.bitrateKbps)
        assertEquals(4_123_456L, stream.contentLength)
        assertEquals(1_790_000_000_000L, stream.expiresAtEpochMs)
        assertTrue(stream.mimeType.startsWith("audio/"))
        assertEquals(3, transport.postedBodies.size)
    }

    @Test
    fun selectBestAudioFormatRespectsQualityTiersAndIgnoresVideo() {
        val formatsJson = """
            [
              { "mimeType": "video/mp4; codecs=\"avc1\"", "bitrate": 2400000, "url": "https://example.com/v.mp4" },
              { "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"", "bitrate": 64000, "contentLength": "1000", "url": "https://example.com/a64.m4a" },
              { "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"", "bitrate": 128000, "contentLength": "2000", "url": "https://example.com/a128.m4a" },
              { "mimeType": "audio/webm; codecs=\"opus\"", "bitrate": 256000, "contentLength": "4000", "url": "https://example.com/a256.webm" }
            ]
        """.trimIndent()
        val array = Json.parseToJsonElement(formatsJson).jsonArray

        val low = YouTubeInnerTubeClient.selectBestAudioFormat(array, AudioQualityTier.LOW, YouTubeClientContext.ANDROID_VR)
        val med = YouTubeInnerTubeClient.selectBestAudioFormat(array, AudioQualityTier.MEDIUM, YouTubeClientContext.ANDROID_VR)
        val high = YouTubeInnerTubeClient.selectBestAudioFormat(array, AudioQualityTier.HIGH, YouTubeClientContext.ANDROID_VR)

        assertNotNull(low)
        assertNotNull(med)
        assertNotNull(high)
        assertEquals(64, low!!.bitrateKbps)
        assertEquals(128, med!!.bitrateKbps)
        assertEquals(256, high!!.bitrateKbps)
    }

    @Test
    fun mapPlayabilityErrorMapsSealedTaxonomyCleanly() {
        assertTrue(YouTubeInnerTubeClient.mapPlayabilityError("v1", "UNPLAYABLE", "Video unavailable") is YouTubeBackendError.Unplayable)
        assertTrue(YouTubeInnerTubeClient.mapPlayabilityError("v2", "UNPLAYABLE", "Not available in your country") is YouTubeBackendError.GeoBlocked)
        assertTrue(YouTubeInnerTubeClient.mapPlayabilityError("v3", "LOGIN_REQUIRED", "Sign in to confirm your age") is YouTubeBackendError.AgeRestricted)
        assertTrue(YouTubeInnerTubeClient.mapPlayabilityError("v4", "LOGIN_REQUIRED", "Please sign in") is YouTubeBackendError.LoginRequired)
    }

    @Test
    fun parseUpNextQueueExtractsPlaylistPanelVideoRenderers() {
        val nextJson = """
            {
              "contents": {
                "singleColumnMusicWatchNextResultsRenderer": {
                  "tabbedRenderer": {
                    "watchNextTabbedResultsRenderer": {
                      "tabs": [{
                        "tabRenderer": {
                          "content": {
                            "musicQueueRenderer": {
                              "content": {
                                "playlistPanelRenderer": {
                                  "contents": [
                                    {
                                      "playlistPanelVideoRenderer": {
                                        "videoId": "q_1",
                                        "title": { "runs": [{ "text": "Aurora Drift" }] },
                                        "shortBylineText": { "runs": [{ "text": "Clara Vance" }, { "text": " • " }, { "text": "Northbound" }] },
                                        "lengthText": { "runs": [{ "text": "4:05" }] },
                                        "thumbnail": {
                                          "thumbnails": [{ "url": "https://lh3.googleusercontent.com/q1=w120-h120-l90-rj", "width": 120, "height": 120 }]
                                        }
                                      }
                                    },
                                    {
                                      "playlistPanelVideoRenderer": {
                                        "videoId": "q_2",
                                        "title": { "runs": [{ "text": "Cobalt Sky" }] },
                                        "shortBylineText": { "runs": [{ "text": "Mina Kurosawa" }] },
                                        "lengthText": { "runs": [{ "text": "2:58" }] },
                                        "thumbnail": {
                                          "thumbnails": [{ "url": "https://lh3.googleusercontent.com/q2=s96", "width": 96, "height": 96 }]
                                        }
                                      }
                                    }
                                  ]
                                }
                              }
                            }
                          }
                        }
                      }]
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val client = YouTubeInnerTubeClient(FakeTransport({ _, _, _ -> Result.success(nextJson) }))
        val queue = runBlocking { client.fetchUpNextQueue("seed_vid") }.getOrThrow()

        assertEquals(2, queue.size)
        assertEquals("q_1", queue[0].videoId)
        assertEquals("Aurora Drift", queue[0].title)
        assertEquals("Clara Vance", queue[0].artist)
        assertEquals("Northbound", queue[0].album)
        assertEquals(245_000L, queue[0].durationMs)
        assertEquals("https://lh3.googleusercontent.com/q1=w544-h544-l90-rj", queue[0].artworkUrl)

        val cadenceTrack = queue[1].toCadenceTrack(99L)
        assertEquals("q_2", cadenceTrack.ytVideoId)
        assertEquals(178_000L, cadenceTrack.durationMs)
    }

    @Test
    fun parseLrcSyncedLyricsProducesSortedR2CompatibleDocument() {
        val lrc = """
            [00:12.50] First line here
            [00:16.250] Second line shining
            [00:08.00] Intro line
        """.trimIndent()

        val doc = YouTubeInnerTubeClient.parseLrcSyncedLyrics(lrc, source = "LRCLIB")
        assertTrue(doc.isSynced)
        assertEquals("LRCLIB", doc.source)
        assertEquals(3, doc.lines.size)
        assertEquals(8_000L, doc.lines[0].startMs)
        assertEquals(12_500L, doc.lines[0].endMs)
        assertEquals("Intro line", doc.lines[0].text)
        assertEquals(12_500L, doc.lines[1].startMs)
        assertEquals(16_250L, doc.lines[1].endMs)
        assertEquals(16_250L, doc.lines[2].startMs)
    }
}
