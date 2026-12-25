package com.cadence.music.applebridge

import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe, pure-Kotlin Laya-style pluggable extension registry, federated router,
 * and fault-isolated aggregator. Zero dynamic DEX loading or arbitrary code execution.
 */
class CadenceExtensionEngine {

    private data class RegisteredEntry(
        val extension: CadenceMusicExtension,
        var manifest: ExtensionManifest,
        var health: ExtensionHealthState,
    )

    private val lock = Any()
    private val entries = ConcurrentHashMap<String, RegisteredEntry>()
    private val _descriptors = MutableStateFlow<List<ExtensionDescriptor>>(emptyList())
    val descriptors: StateFlow<List<ExtensionDescriptor>> = _descriptors.asStateFlow()

    fun register(extension: CadenceMusicExtension) {
        synchronized(lock) {
            val initialHealth = if (extension.manifest.enabled) {
                if (extension.manifest.requiresAuth) ExtensionHealthState.AuthRequired else ExtensionHealthState.Ready
            } else {
                ExtensionHealthState.Disabled
            }
            entries[extension.manifest.id] = RegisteredEntry(
                extension = extension,
                manifest = extension.manifest,
                health = initialHealth,
            )
            publishLocked()
        }
    }

    fun unregister(extensionId: String) {
        synchronized(lock) {
            entries.remove(extensionId)
            publishLocked()
        }
    }

    fun setEnabled(extensionId: String, enabled: Boolean) {
        synchronized(lock) {
            val entry = entries[extensionId] ?: return
            entry.manifest = entry.manifest.copy(enabled = enabled)
            entry.health = if (enabled) {
                if (entry.manifest.requiresAuth) ExtensionHealthState.AuthRequired else ExtensionHealthState.Ready
            } else {
                ExtensionHealthState.Disabled
            }
            publishLocked()
        }
    }

    fun setPriority(extensionId: String, priority: Int) {
        synchronized(lock) {
            val entry = entries[extensionId] ?: return
            entry.manifest = entry.manifest.copy(priority = priority)
            publishLocked()
        }
    }

    suspend fun searchAcrossEnabled(
        query: String,
        category: YouTubeSearchCategory = YouTubeSearchCategory.SONGS,
    ): List<Track> {
        val candidates = snapshotEnabled(ExtensionCapability.SEARCH)
        val merged = mutableListOf<Track>()
        val seenKeys = mutableSetOf<String>()

        for (entry in candidates) {
            try {
                val results = entry.extension.search(query, category)
                updateHealth(entry.manifest.id, ExtensionHealthState.Ready)
                for (track in results) {
                    val key = dedupeKey(track)
                    if (seenKeys.add(key)) {
                        merged.add(track)
                    }
                }
            } catch (t: Throwable) {
                updateHealth(
                    entry.manifest.id,
                    ExtensionHealthState.Error(t.message ?: t::class.simpleName ?: "Search failed"),
                )
            }
        }
        return merged
    }

    suspend fun resolveStreamWithFallback(
        trackId: String,
        preferredExtensionId: String? = null,
        quality: AudioQualityTier = AudioQualityTier.HIGH,
    ): StreamResolutionOutcome {
        val ordered = snapshotEnabled(ExtensionCapability.STREAM_RESOLVE).toMutableList()
        if (preferredExtensionId != null) {
            val idx = ordered.indexOfFirst { it.manifest.id == preferredExtensionId }
            if (idx > 0) {
                val preferred = ordered.removeAt(idx)
                ordered.add(0, preferred)
            }
        }

        val attempted = mutableListOf<YouTubeClientContext>()
        var lastError: YouTubeBackendError = YouTubeBackendError.Unplayable(
            videoId = trackId,
            reason = "No enabled STREAM_RESOLVE extensions",
        )

        for (entry in ordered) {
            try {
                when (val outcome = entry.extension.resolveStream(trackId, quality)) {
                    is StreamResolutionOutcome.Success -> {
                        updateHealth(entry.manifest.id, ExtensionHealthState.Ready)
                        return outcome
                    }
                    is StreamResolutionOutcome.Failure -> {
                        attempted.addAll(outcome.attemptedClients)
                        lastError = outcome.error
                    }
                }
            } catch (t: Throwable) {
                val msg = t.message ?: t::class.simpleName ?: "Stream resolve failed"
                updateHealth(entry.manifest.id, ExtensionHealthState.Error(msg))
                lastError = YouTubeBackendError.NetworkError(msg)
            }
        }

        return StreamResolutionOutcome.Failure(error = lastError, attemptedClients = attempted)
    }

    suspend fun resolveLyricsWithFallback(track: Track): LyricsDocument? {
        val candidates = snapshotEnabled(ExtensionCapability.LYRICS)
        var bestPlainFallback: LyricsDocument? = null

        for (entry in candidates) {
            try {
                val doc = entry.extension.getLyrics(track) ?: continue
                updateHealth(entry.manifest.id, ExtensionHealthState.Ready)
                if (doc.isSynced && doc.lines.isNotEmpty()) {
                    return doc
                }
                if (bestPlainFallback == null && doc.lines.isNotEmpty()) {
                    bestPlainFallback = doc
                }
            } catch (t: Throwable) {
                updateHealth(
                    entry.manifest.id,
                    ExtensionHealthState.Error(t.message ?: t::class.simpleName ?: "Lyrics fetch failed"),
                )
            }
        }
        return bestPlainFallback
    }

    private fun snapshotEnabled(capability: ExtensionCapability): List<RegisteredEntry> =
        synchronized(lock) {
            entries.values
                .filter { it.manifest.enabled && capability in it.manifest.capabilities }
                .sortedWith(compareByDescending<RegisteredEntry> { it.manifest.priority }.thenBy { it.manifest.id })
        }

    private fun updateHealth(extensionId: String, health: ExtensionHealthState) {
        synchronized(lock) {
            val entry = entries[extensionId] ?: return
            if (entry.health != health) {
                entry.health = health
                publishLocked()
            }
        }
    }

    private fun publishLocked() {
        _descriptors.value = entries.values
            .sortedWith(compareByDescending<RegisteredEntry> { it.manifest.priority }.thenBy { it.manifest.id })
            .map { ExtensionDescriptor(manifest = it.manifest, health = it.health) }
    }

    private fun dedupeKey(track: Track): String {
        val normalizedTitle = track.title.trim().lowercase().replace(MULTI_SPACE, " ")
        val normalizedArtist = track.artist.trim().lowercase().replace(MULTI_SPACE, " ")
        return if (normalizedTitle.isNotEmpty() || normalizedArtist.isNotEmpty()) {
            "$normalizedTitle::$normalizedArtist"
        } else {
            track.ytVideoId ?: "id:${track.id}"
        }
    }

    companion object {
        private val MULTI_SPACE = Regex("""\s+""")
    }
}
