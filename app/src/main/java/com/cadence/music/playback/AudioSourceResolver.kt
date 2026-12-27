package com.cadence.music.playback

import android.content.Context
import android.net.Uri
import android.util.Log
import com.cadence.music.model.Track
import com.enes.innertube.models.StreamInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.Normalizer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs

/**
 * Input passed to every pluggable [AudioSourceResolver] when resolving a track.
 */
data class AudioSourceRequest(
    val cacheKey: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val qualityCeiling: String = "LOSSLESS",
    val failedProviderIds: Set<String> = emptySet(),
    val isNetworkAvailable: Boolean = true,
)

/**
 * Result returned by an [AudioSourceResolver] when it finds an authorized, matching audio stream.
 */
data class ResolvedAudioSource(
    val providerId: String,
    val stream: StreamInfo,
    val bitDepth: Int = 16,
    val sampleRateHz: Int = 44_100,
)

/**
 * Clean pluggable audio source interface so external/self-hosted/local lossless modules
 * stay completely decoupled from Cadence's core playback engine.
 */
interface AudioSourceResolver {
    val id: String
    val displayName: String
    /** Higher priority resolvers are queried first. */
    val priority: Int
    val isLosslessCapable: Boolean

    fun isEnabled(): Boolean

    suspend fun resolve(request: AudioSourceRequest): ResolvedAudioSource?
}

/**
 * Shared metadata normalization and duration verification so every pluggable resolver
 * rejects covers, remixes, and mismatched edits consistently.
 */
object AudioSourceMatcher {
    private val NOISE_PARENS = Regex(
        """[\(\[\{][^)\]}]*(official|video|audio|lyric|visualizer|hd|4k|remaster|explicit|clean|bonus|from\s+"?[^)\]}]+)[^)\]}]*[\)\]\}]""",
        RegexOption.IGNORE_CASE,
    )
    private val FEAT_SUFFIX = Regex("""\s+(feat\.?|ft\.?|featuring)\s+.*$""", RegexOption.IGNORE_CASE)
    private val NON_ALNUM = Regex("""[^\p{L}\p{N}\s]""")
    private val MULTI_SPACE = Regex("""\s+""")

    fun normalizeTitle(raw: String): String {
        val stripped = raw
            .replace(NOISE_PARENS, " ")
            .replace(FEAT_SUFFIX, "")
        return foldDiacritics(stripped)
            .replace(NON_ALNUM, " ")
            .replace(MULTI_SPACE, " ")
            .trim()
            .lowercase()
    }

    fun normalizePrimaryArtist(raw: String): String {
        val primary = raw.split(",", "&", "·", ";", " x ", " X ", " feat.", " ft.")
            .firstOrNull()
            .orEmpty()
        return foldDiacritics(primary)
            .replace(NON_ALNUM, " ")
            .replace(MULTI_SPACE, " ")
            .trim()
            .lowercase()
    }

    fun isConfidentMatch(
        queryTitle: String,
        queryArtist: String,
        queryDurationMs: Long,
        candidateTitle: String,
        candidateArtist: String,
        candidateDurationMs: Long,
        durationToleranceMs: Long = 4_000L,
    ): Boolean {
        val qt = normalizeTitle(queryTitle)
        val ct = normalizeTitle(candidateTitle)
        if (qt.isBlank() || ct.isBlank()) return false
        val titleMatch = qt == ct || (qt.length >= 5 && ct.contains(qt)) || (ct.length >= 5 && qt.contains(ct))
        if (!titleMatch) return false

        val qa = normalizePrimaryArtist(queryArtist)
        val ca = normalizePrimaryArtist(candidateArtist)
        if (qa.isNotBlank() && ca.isNotBlank()) {
            val artistMatch = qa == ca || ca.contains(qa) || qa.contains(ca)
            if (!artistMatch) return false
        }

        if (queryDurationMs > 10_000L && candidateDurationMs > 10_000L) {
            if (abs(queryDurationMs - candidateDurationMs) > durationToleranceMs) {
                return false
            }
        }
        return true
    }

    private fun foldDiacritics(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
}

/**
 * Lightweight persisted settings for optional self-hosted OpenSubsonic / Navidrome server.
 */
object AudioSourceModulePrefs {
    private const val PREFS_NAME = "cadence_source_modules"
    private const val KEY_LOCAL_UPGRADE = "local_hires_auto_upgrade"
    private const val KEY_SUBSONIC_ENABLED = "opensubsonic_enabled"
    private const val KEY_SUBSONIC_URL = "opensubsonic_url"
    private const val KEY_SUBSONIC_USER = "opensubsonic_user"
    private const val KEY_SUBSONIC_PASS = "opensubsonic_pass"

    @Volatile var localHiResAutoUpgrade: Boolean = true
    @Volatile var openSubsonicEnabled: Boolean = false
    @Volatile var openSubsonicUrl: String = ""
    @Volatile var openSubsonicUser: String = ""
    @Volatile var openSubsonicPassword: String = ""
    @Volatile private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            localHiResAutoUpgrade = sp.getBoolean(KEY_LOCAL_UPGRADE, true)
            openSubsonicEnabled = sp.getBoolean(KEY_SUBSONIC_ENABLED, false)
            openSubsonicUrl = sp.getString(KEY_SUBSONIC_URL, "").orEmpty().trimEnd('/')
            openSubsonicUser = sp.getString(KEY_SUBSONIC_USER, "").orEmpty().trim()
            openSubsonicPassword = sp.getString(KEY_SUBSONIC_PASS, "").orEmpty()
            loaded = true
        }
    }

    fun saveLocalUpgrade(context: Context, enabled: Boolean) {
        localHiResAutoUpgrade = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LOCAL_UPGRADE, enabled).apply()
    }

    fun saveOpenSubsonic(context: Context, enabled: Boolean, url: String, user: String, password: String) {
        openSubsonicEnabled = enabled
        openSubsonicUrl = url.trim().trimEnd('/')
        openSubsonicUser = user.trim()
        openSubsonicPassword = password
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SUBSONIC_ENABLED, enabled)
            .putString(KEY_SUBSONIC_URL, openSubsonicUrl)
            .putString(KEY_SUBSONIC_USER, openSubsonicUser)
            .putString(KEY_SUBSONIC_PASS, openSubsonicPassword)
            .apply()
        AudioSourceResolverRegistry.clearCache()
    }
}

/**
 * Built-in resolver that automatically upgrades matching YouTube Music tracks
 * to the user's own on-device lossless FLAC / WAV / ALAC files when present.
 */
object LocalHiResSourceResolver : AudioSourceResolver {
    override val id: String = "local-hires"
    override val displayName: String = "Local Lossless Library"
    override val priority: Int = 100
    override val isLosslessCapable: Boolean = true

    @Volatile
    private var localLosslessTracks: List<Track> = emptyList()

    fun updateIndex(tracks: List<Track>) {
        localLosslessTracks = tracks.filter { it.isLossless && it.ytVideoId == null && it.contentUri.orEmpty().isNotBlank() }
    }

    override fun isEnabled(): Boolean =
        AudioSourceModulePrefs.localHiResAutoUpgrade && localLosslessTracks.isNotEmpty()

    override suspend fun resolve(request: AudioSourceRequest): ResolvedAudioSource? {
        if (!isEnabled()) return null
        val match = localLosslessTracks.firstOrNull { candidate ->
            AudioSourceMatcher.isConfidentMatch(
                queryTitle = request.title,
                queryArtist = request.artist,
                queryDurationMs = request.durationMs,
                candidateTitle = candidate.title,
                candidateArtist = candidate.artist,
                candidateDurationMs = candidate.durationMs,
            )
        } ?: return null

        val codecUpper = match.codecLabel.uppercase()
        val mime = when {
            codecUpper.contains("WAV") -> "audio/wav"
            codecUpper.contains("ALAC") -> "audio/mp4"
            else -> "audio/flac"
        }
        val bitDepth = if (codecUpper.contains("24")) 24 else 16
        val sampleRate = when {
            codecUpper.contains("192") -> 192_000
            codecUpper.contains("96") -> 96_000
            codecUpper.contains("48") -> 48_000
            else -> 44_100
        }
        return ResolvedAudioSource(
            providerId = id,
            stream = StreamInfo(
                url = match.contentUri.orEmpty(),
                mimeType = mime,
                bitrate = if (bitDepth >= 24) 2_304_000 else 1_411_000,
                userAgent = "CadenceLocal/1.0",
                clientName = "Local Lossless",
                expiresAtMs = Long.MAX_VALUE / 2,
            ),
            bitDepth = bitDepth,
            sampleRateHz = sampleRate,
        )
    }
}

/**
 * Built-in resolver for user-owned OpenSubsonic / Navidrome / Subsonic servers.
 * Uses standard salted MD5 token authentication (`u`, `t`, `s`, `v=1.16.1`, `c=Cadence`, `f=json`).
 */
object OpenSubsonicSourceResolver : AudioSourceResolver {
    private const val TAG = "OpenSubsonicResolver"
    override val id: String = "opensubsonic"
    override val displayName: String = "OpenSubsonic / Navidrome"
    override val priority: Int = 90
    override val isLosslessCapable: Boolean = true

    override fun isEnabled(): Boolean =
        AudioSourceModulePrefs.openSubsonicEnabled &&
            AudioSourceModulePrefs.openSubsonicUrl.startsWith("http") &&
            AudioSourceModulePrefs.openSubsonicUser.isNotBlank() &&
            AudioSourceModulePrefs.openSubsonicPassword.isNotBlank()

    override suspend fun resolve(request: AudioSourceRequest): ResolvedAudioSource? = withContext(Dispatchers.IO) {
        if (!isEnabled()) return@withContext null
        runCatching {
            val baseUrl = AudioSourceModulePrefs.openSubsonicUrl
            val user = AudioSourceModulePrefs.openSubsonicUser
            val salt = UUID.randomUUID().toString().replace("-", "").take(12)
            val token = md5Hex(AudioSourceModulePrefs.openSubsonicPassword + salt)
            val authParams = "u=${enc(user)}&t=$token&s=$salt&v=1.16.1&c=Cadence&f=json"

            val query = "${AudioSourceMatcher.normalizeTitle(request.title)} ${AudioSourceMatcher.normalizePrimaryArtist(request.artist)}".trim()
            if (query.isBlank()) return@runCatching null

            val searchUrl = "$baseUrl/rest/search3.view?query=${enc(query)}&songCount=8&artistCount=0&albumCount=0&$authParams"
            val conn = (URL(searchUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4_000
                readTimeout = 4_500
                setRequestProperty("Accept", "application/json")
            }
            val body = try {
                if (conn.responseCode !in 200..299) return@runCatching null
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }

            val songs = JSONObject(body)
                .optJSONObject("subsonic-response")
                ?.optJSONObject("searchResult3")
                ?.optJSONArray("song")
                ?: return@runCatching null

            for (i in 0 until songs.length()) {
                val song = songs.optJSONObject(i) ?: continue
                val songId = song.optString("id").takeIf { it.isNotBlank() } ?: continue
                val cTitle = song.optString("title")
                val cArtist = song.optString("artist")
                val cDurMs = song.optLong("duration", 0L) * 1_000L
                if (!AudioSourceMatcher.isConfidentMatch(
                        queryTitle = request.title,
                        queryArtist = request.artist,
                        queryDurationMs = request.durationMs,
                        candidateTitle = cTitle,
                        candidateArtist = cArtist,
                        candidateDurationMs = cDurMs,
                    )
                ) continue

                val suffix = song.optString("suffix").lowercase()
                val mime = song.optString("contentType").ifBlank {
                    when (suffix) {
                        "flac" -> "audio/flac"
                        "wav" -> "audio/wav"
                        "m4a", "alac" -> "audio/mp4"
                        else -> "audio/mpeg"
                    }
                }
                val bitRateKbps = song.optInt("bitRate", 1000).coerceAtLeast(128)
                val bitDepth = song.optInt("bitDepth", if (suffix == "flac" || suffix == "wav") 16 else 0)
                val sampleRate = song.optInt("samplingRate", 44_100)
                val streamUrl = "$baseUrl/rest/stream.view?id=${enc(songId)}&format=raw&$authParams"

                return@runCatching ResolvedAudioSource(
                    providerId = id,
                    stream = StreamInfo(
                        url = streamUrl,
                        mimeType = mime,
                        bitrate = bitRateKbps * 1_000,
                        userAgent = "CadenceOpenSubsonic/1.0",
                        clientName = "OpenSubsonic · ${suffix.uppercase().ifBlank { "RAW" }}",
                        expiresAtMs = System.currentTimeMillis() + 60 * 60_000L,
                    ),
                    bitDepth = bitDepth,
                    sampleRateHz = sampleRate,
                )
            }
            null
        }.onFailure { err ->
            Log.w(TAG, "OpenSubsonic lookup skipped: ${err.message}")
        }.getOrNull()
    }

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun md5Hex(input: String): String =
        MessageDigest.getInstance("MD5")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

/**
 * Priority-ordered registry of pluggable [AudioSourceResolver] modules.
 * Core playback calls [resolve] and stays completely agnostic of concrete source implementations.
 */

/**
 * Live health and circuit-breaker state for each audio source provider.
 */
data class SourceHealthStatus(
    val providerId: String,
    val displayName: String,
    val state: String, // "Healthy", "Degraded", "Cooldown", "Idle"
    val lastLatencyMs: Long = 0L,
    val consecutiveFailures: Int = 0,
    val cooldownUntilMs: Long = 0L,
    val lastError: String? = null,
)

object SourceHealthTracker {
    private const val COOLDOWN_THRESHOLD = 2
    private const val COOLDOWN_MS = 60_000L

    private val map = ConcurrentHashMap<String, SourceHealthStatus>()
    private val _statuses = MutableStateFlow<Map<String, SourceHealthStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, SourceHealthStatus>> = _statuses.asStateFlow()

    fun isInCooldown(providerId: String): Boolean {
        val status = map[providerId] ?: return false
        return status.cooldownUntilMs > System.currentTimeMillis()
    }

    fun recordSuccess(providerId: String, displayName: String, latencyMs: Long) {
        map[providerId] = SourceHealthStatus(
            providerId = providerId,
            displayName = displayName,
            state = "Healthy",
            lastLatencyMs = latencyMs.coerceAtLeast(1L),
            consecutiveFailures = 0,
            cooldownUntilMs = 0L,
            lastError = null,
        )
        _statuses.value = map.toMap()
    }

    fun recordFailure(providerId: String, displayName: String, latencyMs: Long, reason: String?) {
        val prev = map[providerId]
        val failures = (prev?.consecutiveFailures ?: 0) + 1
        val now = System.currentTimeMillis()
        val inCooldown = failures >= COOLDOWN_THRESHOLD
        map[providerId] = SourceHealthStatus(
            providerId = providerId,
            displayName = displayName,
            state = if (inCooldown) "Cooldown" else "Degraded",
            lastLatencyMs = latencyMs.coerceAtLeast(1L),
            consecutiveFailures = failures,
            cooldownUntilMs = if (inCooldown) now + COOLDOWN_MS else 0L,
            lastError = reason?.take(80),
        )
        _statuses.value = map.toMap()
    }

    fun resetAll() {
        map.clear()
        _statuses.value = emptyMap()
    }
}

object AudioSourceResolverRegistry {
    private const val TAG = "AudioSourceRegistry"
    private const val PER_RESOLVER_TIMEOUT_MS = 7_500L

    private val resolvers = CopyOnWriteArrayList<AudioSourceResolver>().apply {
        add(LocalHiResSourceResolver)
        add(OpenSubsonicSourceResolver)
    }
    private val cache = ConcurrentHashMap<String, ResolvedAudioSource>()

    fun register(resolver: AudioSourceResolver) {
        resolvers.removeAll { it.id == resolver.id }
        resolvers.add(resolver)
        clearCache()
    }

    fun unregister(resolverId: String) {
        resolvers.removeAll { it.id == resolverId }
        clearCache()
    }

    fun registeredResolvers(): List<AudioSourceResolver> =
        resolvers.sortedByDescending { it.priority }

    fun indexLocalLosslessTracks(tracks: List<Track>) {
        LocalHiResSourceResolver.updateIndex(tracks)
    }

    fun clearCache() {
        cache.clear()
    }

    suspend fun resolveSingle(
        providerId: String,
        request: AudioSourceRequest,
    ): ResolvedAudioSource? {
        if (providerId in request.failedProviderIds) return null
        val now = System.currentTimeMillis()
        val cached = cache[request.cacheKey]
        if (cached != null && cached.providerId == providerId && cached.stream.expiresAtMs > now) {
            return cached
        }
        val resolver = resolvers.firstOrNull { it.id == providerId } ?: return null
        if (!resolver.isEnabled()) return null
        if (!request.isNetworkAvailable && resolver.id != LocalHiResSourceResolver.id) return null
        if (request.qualityCeiling != "LOSSLESS" && resolver.isLosslessCapable && resolver.id != LocalHiResSourceResolver.id) {
            return null
        }
        if (SourceHealthTracker.isInCooldown(resolver.id)) return null

        val startMs = System.currentTimeMillis()
        var timedOutOrErr: String? = null
        val hit = runCatching {
            withTimeoutOrNull(PER_RESOLVER_TIMEOUT_MS) {
                resolver.resolve(request)
            } ?: run {
                if (resolver.id != LocalHiResSourceResolver.id) timedOutOrErr = "No match / timeout"
                null
            }
        }.onFailure { err ->
            if (err is kotlinx.coroutines.CancellationException) throw err
            timedOutOrErr = err.message ?: err.javaClass.simpleName
            Log.w(TAG, "Resolver ${resolver.id} failed for ${request.cacheKey}: ${err.message}")
        }.getOrNull()
        val elapsed = System.currentTimeMillis() - startMs

        if (hit != null) {
            SourceHealthTracker.recordSuccess(resolver.id, resolver.displayName, elapsed)
            cache[request.cacheKey] = hit
            Log.i(TAG, "Pluggable source [${resolver.id}] matched '${request.title}' -> ${hit.stream.clientName}")
            return hit
        } else if (timedOutOrErr != null && elapsed >= PER_RESOLVER_TIMEOUT_MS - 250L) {
            SourceHealthTracker.recordFailure(resolver.id, resolver.displayName, elapsed, "Timeout")
        }
        return null
    }

    suspend fun resolve(request: AudioSourceRequest): ResolvedAudioSource? {
        val now = System.currentTimeMillis()
        val cached = cache[request.cacheKey]
        if (cached != null && cached.stream.expiresAtMs > now && cached.providerId !in request.failedProviderIds) {
            return cached
        }

        val ordered = resolvers
            .asSequence()
            .filter { it.id !in request.failedProviderIds }
            .filter { it.isEnabled() }
            .filter { request.isNetworkAvailable || it.id == LocalHiResSourceResolver.id }
            .filter { request.qualityCeiling == "LOSSLESS" || !it.isLosslessCapable || it.id == LocalHiResSourceResolver.id }
            .sortedByDescending { it.priority }
            .toList()

        val eligible = ordered.filterNot { SourceHealthTracker.isInCooldown(it.id) }.ifEmpty { ordered }
        for (resolver in eligible) {
            val startMs = System.currentTimeMillis()
            var timedOutOrErr: String? = null
            val hit = runCatching {
                withTimeoutOrNull(PER_RESOLVER_TIMEOUT_MS) {
                    resolver.resolve(request)
                } ?: run {
                    if (resolver.id != LocalHiResSourceResolver.id) timedOutOrErr = "No match / timeout"
                    null
                }
            }.onFailure { err ->
                timedOutOrErr = err.message ?: err.javaClass.simpleName
                Log.w(TAG, "Resolver ${resolver.id} failed for ${request.cacheKey}: ${err.message}")
            }.getOrNull()
            val elapsed = System.currentTimeMillis() - startMs

            if (hit != null) {
                SourceHealthTracker.recordSuccess(resolver.id, resolver.displayName, elapsed)
                cache[request.cacheKey] = hit
                Log.i(TAG, "Pluggable source [${resolver.id}] matched '${request.title}' -> ${hit.stream.clientName}")
                return hit
            } else if (timedOutOrErr != null && elapsed >= PER_RESOLVER_TIMEOUT_MS - 250L) {
                SourceHealthTracker.recordFailure(resolver.id, resolver.displayName, elapsed, "Timeout")
            }
        }
        return null
    }
}
