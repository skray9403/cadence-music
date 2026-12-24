package com.cadence.music.applebridge

import com.cadence.music.playback.AudioSourceRequest
import com.cadence.music.playback.AudioSourceResolver
import com.cadence.music.playback.AudioSourceResolverRegistry
import com.cadence.music.playback.ResolvedAudioSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OfflineShortCircuitTest {

    @Test
    fun offlineModeSkipsNetworkResolversImmediately() = runBlocking {
        var networkCalls = 0
        val fakeNetworkResolver = object : AudioSourceResolver {
            override val id: String = "test_network_resolver"
            override val displayName: String = "Test Network"
            override val priority: Int = 95
            override val isLosslessCapable: Boolean = true
            override fun isEnabled(): Boolean = true
            override suspend fun resolve(request: AudioSourceRequest): ResolvedAudioSource? {
                networkCalls++
                return null
            }
        }

        AudioSourceResolverRegistry.register(fakeNetworkResolver)
        try {
            val result = AudioSourceResolverRegistry.resolve(
                AudioSourceRequest(
                    cacheKey = "offline_test_key",
                    title = "Offline Song",
                    artist = "Test Artist",
                    isNetworkAvailable = false,
                )
            )
            assertNull(result)
            assertEquals(0, networkCalls)
        } finally {
            AudioSourceResolverRegistry.unregister(fakeNetworkResolver.id)
            AudioSourceResolverRegistry.clearCache()
        }
    }
}
