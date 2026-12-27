package com.cadence.music.lyrics

import androidx.compose.runtime.Immutable

import android.content.Context
import android.icu.text.Transliterator
import android.os.Build
import android.os.Environment
import com.cadence.music.catalog.AppleMusicMatcher
import com.cadence.music.model.Track
import com.enes.innertube.InnerTube
import com.enes.innertube.LrcLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Collections

@Serializable
data class WordTiming(
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

@Serializable
@Immutable
data class SyncedLyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<WordTiming> = emptyList(),
    val romanization: String? = null,
    val isBackgroundVocal: Boolean = false,
    val isInterlude: Boolean = false,
)

@Serializable
@Immutable
data class LyricsDocument(
    val lines: List<SyncedLyricLine>,
    val source: String,
    val offsetMs: Long = 0L,
    val isWordSynced: Boolean = false,
    val isSynced: Boolean = true,
)

object LyricsMetadataFilter {
    private val CREDIT_PREFIX = Regex(
        """^(?i)(작사|작곡|편곡|词|曲|编曲|制作人?|演唱|歌手|lyrics?\s*by|written\s*by|composed\s*by|produced\s*by|music\s*by|arranged\s*by|songwriters?|artist\s*:|title\s*:|album\s*:)"""
    )

    fun isLeadingMetadataLine(
        line: SyncedLyricLine,
        trackTitle: String,
        trackArtist: String,
    ): Boolean {
        if (line.startMs > 5_000L) return false
        val trimmed = line.text.trim()
        if (trimmed.isEmpty() || trimmed == "• • •") return false
        if (CREDIT_PREFIX.containsMatchIn(trimmed)) return true
        val normLine = normalize(trimmed)
        val normTitle = normalize(trackTitle)
        val normArtist = normalize(trackArtist)
        if (normTitle.length >= 2 && normArtist.length >= 2) {
            val looksLikeHeader = trimmed.contains(" - ") || trimmed.contains(" – ") || trimmed.contains(" — ") || trimmed.contains(" / ")
            if (looksLikeHeader && normLine.contains(normTitle) && normLine.contains(normArtist)) {
                return true
            }
        }
        return false
    }

    fun stripLeadingMetadataLines(
        lines: List<SyncedLyricLine>,
        trackTitle: String,
        trackArtist: String,
    ): List<SyncedLyricLine> {
        if (lines.size <= 1) return lines
        var dropCount = 0
        while (dropCount < lines.size - 1 && isLeadingMetadataLine(lines[dropCount], trackTitle, trackArtist)) {
            dropCount++
        }
        return if (dropCount > 0) lines.drop(dropCount) else lines
    }

    private fun normalize(input: String): String =
        input.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")
}

object LyricsRomanizer {
    private val transliterator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { Transliterator.getInstance("Any-Latin; Latin-ASCII") }.getOrNull()
        } else {
            null
        }
    }

    fun romanizeIfNonLatin(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed == "• • •") return null
        val hasNonLatin = trimmed.any { ch ->
            ch.code > 0x024F && !ch.isWhitespace() && ch !in "—–•'\".,!?()[]"
        }
        if (!hasNonLatin) return null
        val t = transliterator ?: return null
        val out = runCatching { t.transliterate(trimmed) }.getOrNull()?.trim() ?: return null
        return out.takeIf { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
    }
}

object LrcParser {
    private val LINE_TAG = Regex("""\[(\d{1,3}):(\d{2})(?:[:.](\d{1,3}))?]""")
    private val WORD_TAG = Regex("""<(\d{1,3}):(\d{2})(?:[:.](\d{1,3}))?>""")
    private val OFFSET_TAG = Regex("""(?i)\[offset\s*:\s*([+-]?\d+)\s*]""")
    private val META_TAG = Regex("""^\[[a-zA-Z]{2,12}\s*:.*]$""")

    fun parse(raw: String, source: String, defaultDurationMs: Long = 240_000L): LyricsDocument? {
        if (raw.isBlank()) return null
        var fileOffsetMs = 0L
        val rawEntries = mutableListOf<Triple<Long, String, List<WordTiming>>>()

        for (rawLine in raw.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            OFFSET_TAG.find(line)?.let { m ->
                fileOffsetMs = m.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            val tags = LINE_TAG.findAll(line).toList()
            if (tags.isEmpty()) {
                if (META_TAG.matches(line)) continue
                continue
            }
            val lastEnd = tags.last().range.last + 1
            val body = line.substring(lastEnd).trim()
            val words = parseEnhancedWords(body)
            val cleanText = if (words.isNotEmpty()) {
                words.joinToString("") { it.text }.trim()
            } else {
                WORD_TAG.replace(body, "").trim()
            }

            for (tag in tags) {
                val ms = toMs(tag.groupValues[1], tag.groupValues[2], tag.groupValues[3])
                rawEntries += Triple(ms, cleanText, words)
            }
        }

        if (rawEntries.isEmpty()) {
            val plain = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (plain.isEmpty()) return null
            val step = (defaultDurationMs / plain.size.coerceAtLeast(1)).coerceAtLeast(1500L)
            val lines = plain.mapIndexed { idx, txt ->
                SyncedLyricLine(
                    startMs = idx * step,
                    endMs = (idx + 1) * step,
                    text = txt,
                    romanization = LyricsRomanizer.romanizeIfNonLatin(txt),
                )
            }
            return LyricsDocument(lines = lines, source = source, offsetMs = 0L, isWordSynced = false)
        }

        val sorted = rawEntries.sortedBy { it.first }
        var hasWordSync = false
        val finalLines = sorted.mapIndexed { idx, (start, text, words) ->
            val nextStart = sorted.getOrNull(idx + 1)?.first ?: (start + 4500L)
            val end = nextStart.coerceAtLeast(start + 600L)
            val normalizedWords = if (words.isNotEmpty()) {
                hasWordSync = true
                words.mapIndexed { wIdx, w ->
                    val wEnd = words.getOrNull(wIdx + 1)?.startMs ?: end
                    w.copy(endMs = wEnd.coerceAtLeast(w.startMs + 80L))
                }
            } else emptyList()

            SyncedLyricLine(
                startMs = start,
                endMs = end,
                text = text.ifBlank { "• • •" },
                words = normalizedWords,
                romanization = LyricsRomanizer.romanizeIfNonLatin(text),
            )
        }

        return LyricsDocument(
            lines = finalLines,
            source = source,
            offsetMs = fileOffsetMs,
            isWordSynced = hasWordSync,
        )
    }

    private fun parseEnhancedWords(body: String): List<WordTiming> {
        val matches = WORD_TAG.findAll(body).toList()
        if (matches.isEmpty()) return emptyList()
        val result = mutableListOf<WordTiming>()
        for (i in matches.indices) {
            val m = matches[i]
            val start = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3])
            val textStart = m.range.last + 1
            val textEnd = matches.getOrNull(i + 1)?.range?.first ?: body.length
            val chunk = body.substring(textStart, textEnd)
            if (chunk.isNotEmpty()) {
                result += WordTiming(text = chunk, startMs = start, endMs = start + 300L)
            }
        }
        return result
    }

    private fun toMs(minStr: String, secStr: String, fracStr: String): Long {
        val min = minStr.toLongOrNull() ?: 0L
        val sec = secStr.toLongOrNull() ?: 0L
        val frac = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return min * 60_000L + sec * 1000L + frac
    }

    fun exportLrc(doc: LyricsDocument, title: String, artist: String): String {
        val sb = StringBuilder()
        sb.appendLine("[ti:$title]")
        sb.appendLine("[ar:$artist]")
        if (doc.offsetMs != 0L) {
            sb.appendLine("[offset:${doc.offsetMs}]")
        }
        for (line in doc.lines) {
            sb.append(formatTag(line.startMs, '[', ']'))
            if (line.words.isNotEmpty()) {
                for (w in line.words) {
                    sb.append(formatTag(w.startMs, '<', '>'))
                    sb.append(w.text)
                }
                sb.appendLine()
            } else {
                sb.appendLine(line.text)
            }
        }
        return sb.toString()
    }

    private fun formatTag(ms: Long, open: Char, close: Char): String {
        val safe = ms.coerceAtLeast(0L)
        val min = safe / 60_000L
        val sec = (safe % 60_000L) / 1000L
        val cs = (safe % 1000L) / 10L
        return "%c%02d:%02d.%02d%c".format(open, min, sec, cs, close)
    }
}

object LyricsRepository {
    private const val PREFS_NAME = "cadence_lyrics_overrides"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val lruCache: MutableMap<String, LyricsDocument> = Collections.synchronizedMap(
        object : LinkedHashMap<String, LyricsDocument>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LyricsDocument>?): Boolean =
                size > 128
        },
    )

    private fun trackKey(track: Track): String =
        track.ytVideoId ?: "${track.artist.lowercase().trim()}::${track.title.lowercase().trim()}"

    fun loadOverride(context: Context, track: Track): LyricsDocument? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(trackKey(track), null) ?: return null
        return runCatching { json.decodeFromString<LyricsDocument>(raw) }.getOrNull()
    }

    fun saveOverride(context: Context, track: Track, doc: LyricsDocument) {
        val key = trackKey(track)
        val saved = doc.copy(source = if (doc.source == "Edited") "Edited" else "${doc.source} (Edited)")
        lruCache[key] = saved
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key, json.encodeToString(saved))
            .apply()
    }

    fun clearOverride(context: Context, track: Track) {
        val key = trackKey(track)
        lruCache.remove(key)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(key)
            .apply()
    }

    fun invalidateTrack(track: Track) {
        lruCache.remove(trackKey(track))
    }

    fun clearCache() {
        lruCache.clear()
    }

    suspend fun resolveLyrics(
        context: Context,
        track: Track,
        forcedProvider: String? = null,
    ): LyricsDocument? = withContext(Dispatchers.IO) {
        val key = trackKey(track)

        if (forcedProvider.isNullOrBlank()) {
            // 1. User-saved edits / timing offset override
            loadOverride(context, track)?.let {
                lruCache[key] = it
                return@withContext it
            }

            // 2. In-memory LRU hit
            lruCache[key]?.let { return@withContext it }
        } else {
            fun LyricsDocument?.takeIfCleanForced(): LyricsDocument? {
                if (this == null || lines.isEmpty()) return null
                if (lines.any { it.text.contains('�') }) return null
                val filtered = LyricsMetadataFilter.stripLeadingMetadataLines(lines, track.title, track.artist)
                return if (filtered.size == lines.size) this else copy(lines = filtered)
            }
            val cleanTitle = AppleMusicMatcher.cleanTitle(track.title)
            val primaryArtist = track.artist.split(",", "&", "feat.", "ft.", ignoreCase = true)
                .firstOrNull()?.trim().orEmpty().ifBlank { track.artist }
            val durSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 }

            val forcedDoc = when (forcedProvider) {
                "LyricsPlus" -> fetchLyricsPlusWordLyrics(track).takeIfCleanForced()
                "Apple TTML" -> fetchAppleTtmlLyrics(track).takeIfCleanForced()
                "PaxSenix" -> ExtraLyricsProviders.fetchPaxSenix(track).takeIfCleanForced()
                "Musixmatch" -> ExtraLyricsProviders.fetchMusixmatch(track).takeIfCleanForced()
                "LRCLIB" -> {
                    val lrcLib = runCatching { LrcLib.lyrics(cleanTitle, primaryArtist, durSec) }.getOrNull()
                        ?: runCatching { LrcLib.lyrics(track.title, track.artist, durSec) }.getOrNull()
                    val syncedDirect = lrcLib?.synced
                    if (!syncedDirect.isNullOrEmpty()) {
                        val lines = syncedDirect.mapIndexed { idx, l ->
                            val nextMs = syncedDirect.getOrNull(idx + 1)?.timeMs ?: (l.timeMs + 4500L)
                            SyncedLyricLine(
                                startMs = l.timeMs,
                                endMs = nextMs.coerceAtLeast(l.timeMs + 600L),
                                text = l.text.ifBlank { "• • •" },
                                romanization = LyricsRomanizer.romanizeIfNonLatin(l.text),
                            )
                        }
                        LyricsDocument(lines = lines, source = "LRCLIB", isSynced = true).takeIfCleanForced()
                    } else {
                        fetchLrcLibSyncedSearch(cleanTitle, primaryArtist, track.durationMs).takeIfCleanForced()
                            ?: lrcLib?.plain?.takeIf { it.isNotBlank() }
                                ?.let { LrcParser.parse(it, "LRCLIB", track.durationMs).takeIfCleanForced() }
                    }
                }
                "YouTube Music" -> {
                    track.ytVideoId?.let { vid ->
                        runCatching { InnerTube.lyrics(vid) }.getOrNull()
                            ?.plain?.takeIf { it.isNotBlank() }
                            ?.let { LrcParser.parse(it, "YT Music", track.durationMs).takeIfCleanForced() }
                    }
                }
                "Genius" -> ExtraLyricsProviders.fetchGenius(track).takeIfCleanForced()
                else -> null
            }
            if (forcedDoc != null) {
                val enriched = if (forcedDoc.isSynced) {
                    forcedDoc.copy(lines = insertInterludeGaps(forcedDoc.lines))
                } else {
                    forcedDoc
                }
                lruCache[key] = enriched
                return@withContext enriched
            }
            return@withContext null
        }

        // 3. Local .lrc file auto-matcher
        findLocalLrc(track)?.let { localDoc ->
            lruCache[key] = localDoc
            return@withContext localDoc
        }

        // 3b. Embedded audio file tags (FLAC Vorbis, MP4 ©lyr, MP3 ID3v2 USLT, WebM)
        EmbeddedLyricsReader.readForTrack(context, track)?.let { tagDoc ->
            val enriched = tagDoc.copy(lines = insertInterludeGaps(tagDoc.lines))
            lruCache[key] = enriched
            return@withContext enriched
        }

        // 4. User-configured online provider cascade (parallel-fetch, priority-ordered-consume, lazy Genius)
        val defaultLyricsOrder = listOf(
            "LyricsPlus",
            "Apple TTML",
            "PaxSenix",
            "Musixmatch",
            "LRCLIB",
            "YouTube Music",
            "Genius",
        )
        val sourcePrefs = runCatching {
            context.getSharedPreferences("apple_ui_source_prefs", Context.MODE_PRIVATE)
        }.getOrNull()
        val savedOrder = sourcePrefs?.getString("lyrics_source_order", null)
            ?.split("|")
            ?.filter { it.isNotBlank() && it in defaultLyricsOrder }
            ?.distinct()
            .orEmpty()
        val effectiveOrder = if (savedOrder.isEmpty()) {
            defaultLyricsOrder
        } else {
            savedOrder + defaultLyricsOrder.filter { it !in savedOrder }
        }
        val disabledProviders = sourcePrefs?.getStringSet("lyrics_source_disabled", emptySet())
            ?.toSet()
            .orEmpty()
        val enabledOrder = effectiveOrder.filter { it !in disabledProviders }

        fun LyricsDocument?.takeIfClean(): LyricsDocument? {
            if (this == null || lines.isEmpty()) return null
            if (lines.any { it.text.contains('�') }) return null
            val filtered = LyricsMetadataFilter.stripLeadingMetadataLines(lines, track.title, track.artist)
            return if (filtered.size == lines.size) this else copy(lines = filtered)
        }

        suspend fun fetchLrcLibProvider(): LyricsDocument? {
            val cleanTitle = AppleMusicMatcher.cleanTitle(track.title)
            val primaryArtist = track.artist.split(",", "&", "feat.", "ft.", ignoreCase = true)
                .firstOrNull()?.trim().orEmpty().ifBlank { track.artist }
            val durSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 }

            val lrcLib = runCatching { LrcLib.lyrics(cleanTitle, primaryArtist, durSec) }.getOrNull()
                ?: runCatching { LrcLib.lyrics(track.title, track.artist, durSec) }.getOrNull()

            val syncedDirect = lrcLib?.synced
            if (!syncedDirect.isNullOrEmpty()) {
                val lines = syncedDirect.mapIndexed { idx, l ->
                    val nextMs = syncedDirect.getOrNull(idx + 1)?.timeMs ?: (l.timeMs + 4500L)
                    SyncedLyricLine(
                        startMs = l.timeMs,
                        endMs = nextMs.coerceAtLeast(l.timeMs + 600L),
                        text = l.text.ifBlank { "• • •" },
                        romanization = LyricsRomanizer.romanizeIfNonLatin(l.text),
                    )
                }
                LyricsDocument(lines = lines, source = "LRCLIB", isSynced = true).takeIfClean()?.let { return it }
            }

            fetchLrcLibSyncedSearch(cleanTitle, primaryArtist, track.durationMs)
                .takeIfClean()?.let { return it }

            if (lrcLib != null && !lrcLib.plain.isNullOrBlank()) {
                LrcParser.parse(lrcLib.plain.orEmpty(), "LRCLIB", track.durationMs)
                    .takeIfClean()?.let { return it }
            }
            return null
        }

        suspend fun fetchYouTubeMusicProvider(): LyricsDocument? {
            val videoId = track.ytVideoId ?: return null
            val yt = runCatching { InnerTube.lyrics(videoId) }.getOrNull() ?: return null
            if (yt.plain.isNullOrBlank()) return null
            return LrcParser.parse(yt.plain.orEmpty(), "YT Music", track.durationMs).takeIfClean()
        }

        val eagerProviders = enabledOrder.filter { it != "Genius" }
        val userOrderedDoc = if (eagerProviders.isNotEmpty()) {
            coroutineScope {
                val jobs = eagerProviders.map { provider ->
                    provider to async {
                        when (provider) {
                            "LyricsPlus" -> fetchLyricsPlusWordLyrics(track).takeIfClean()
                            "Apple TTML" -> fetchAppleTtmlLyrics(track).takeIfClean()
                            "PaxSenix" -> ExtraLyricsProviders.fetchPaxSenix(track).takeIfClean()
                            "Musixmatch" -> ExtraLyricsProviders.fetchMusixmatch(track).takeIfClean()
                            "LRCLIB" -> fetchLrcLibProvider()
                            "YouTube Music" -> fetchYouTubeMusicProvider()
                            else -> null
                        }
                    }
                }
                var hit: LyricsDocument? = null
                for (i in jobs.indices) {
                    val candidate = jobs[i].second.await()
                    if (candidate != null) {
                        hit = candidate
                        for (j in (i + 1) until jobs.size) {
                            jobs[j].second.cancel()
                        }
                        break
                    }
                }
                hit
            }
        } else {
            null
        }
        if (userOrderedDoc != null) {
            val enriched = if (userOrderedDoc.isSynced) {
                userOrderedDoc.copy(lines = insertInterludeGaps(userOrderedDoc.lines))
            } else {
                userOrderedDoc
            }
            lruCache[key] = enriched
            return@withContext enriched
        }

        // 5b. Extra synced providers (NetEase, KuGou, Unison, Megalobiz) in parallel priority order
        val extraSyncedDoc = coroutineScope {
            val neJob = async { fetchNetEaseLyrics(track).takeIfClean() }
            val kgJob = async { ExtraLyricsProviders.fetchKuGou(track).takeIfClean() }
            val uniJob = async { ExtraLyricsProviders.fetchUnison(track).takeIfClean() }
            val megJob = async { ExtraLyricsProviders.fetchMegalobiz(track).takeIfClean() }
            neJob.await()?.also { kgJob.cancel(); uniJob.cancel(); megJob.cancel() }
                ?: kgJob.await()?.also { uniJob.cancel(); megJob.cancel() }
                ?: uniJob.await()?.also { megJob.cancel() }
                ?: megJob.await()
        }
        if (extraSyncedDoc != null) {
            val enriched = extraSyncedDoc.copy(lines = insertInterludeGaps(extraSyncedDoc.lines))
            lruCache[key] = enriched
            return@withContext enriched
        }

        // 6b. Genius lazy last-resort unsynced fallback (only if enabled)
        if ("Genius" in enabledOrder) {
            ExtraLyricsProviders.fetchGenius(track).takeIfClean()?.let { geniusDoc ->
                lruCache[key] = geniusDoc
                return@withContext geniusDoc
            }
        }

        // 7. Embedded sample track lyrics
        if (track.lyrics.isNotEmpty()) {
            val step = (track.durationMs.coerceAtLeast(30_000L) / track.lyrics.size).coerceAtLeast(1500L)
            val lines = track.lyrics.mapIndexed { idx, txt ->
                SyncedLyricLine(
                    startMs = idx * step,
                    endMs = (idx + 1) * step,
                    text = txt,
                    romanization = LyricsRomanizer.romanizeIfNonLatin(txt),
                )
            }
            return@withContext LyricsDocument(lines = lines, source = "Embedded")
        }

        null
    }

    private fun findLocalLrc(track: Track): LyricsDocument? {
        val dirs = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Lyrics"),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Cadence"),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        ).filter { it.exists() && it.isDirectory }

        val cleanTitle = sanitize(track.title)
        val cleanArtist = sanitize(track.artist)
        val candidates = listOf(
            "$cleanArtist - $cleanTitle.lrc",
            "$cleanTitle - $cleanArtist.lrc",
            "$cleanTitle.lrc",
        )

        for (dir in dirs) {
            for (name in candidates) {
                val f = File(dir, name)
                if (f.exists() && f.isFile && f.canRead()) {
                    val content = runCatching { f.readText() }.getOrNull() ?: continue
                    LrcParser.parse(content, "Local LRC", track.durationMs)?.let { return it }
                }
            }
        }
        return null
    }


    private fun fetchLyricsPlusWordLyrics(track: Track): LyricsDocument? = runCatching {
        val cleanTitle = AppleMusicMatcher.cleanTitle(track.title).ifBlank { track.title }
        val primaryArtist = track.artist.split(",", "&", "feat.", "ft.", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty().ifBlank { track.artist }
        val qTitle = java.net.URLEncoder.encode(cleanTitle, "UTF-8")
        val qArtist = java.net.URLEncoder.encode(primaryArtist, "UTF-8")
        val url = java.net.URL("https://lyricsplus.binimum.org/v2/lyrics/get?title=$qTitle&artist=$qArtist")
        val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36")
            setRequestProperty("Accept", "application/json")
        }
        val body = try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        val root = org.json.JSONObject(body)
        val arr = root.optJSONArray("lyrics") ?: return@runCatching null
        if (arr.length() == 0) return@runCatching null
        val sourceTag = root.optJSONObject("metadata")?.optString("source")?.takeIf { it.isNotBlank() } ?: "Apple"
        val lines = mutableListOf<SyncedLyricLine>()
        var hasWordSync = false
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val startMs = item.optLong("time", -1L)
            if (startMs < 0L) continue
            val durMs = item.optLong("duration", 3000L).coerceAtLeast(300L)
            val endMs = startMs + durMs
            val syllabus = item.optJSONArray("syllabus")
            val words = mutableListOf<WordTiming>()
            val textBuilder = StringBuilder()
            if (syllabus != null && syllabus.length() > 0) {
                for (j in 0 until syllabus.length()) {
                    val w = syllabus.optJSONObject(j) ?: continue
                    if (w.optBoolean("isBackground", false)) continue
                    val wStart = w.optLong("time", -1L)
                    if (wStart < 0L) continue
                    val wDur = w.optLong("duration", 120L).coerceAtLeast(60L)
                    val wText = w.optString("text", "")
                    if (wText.isEmpty()) continue
                    words += WordTiming(
                        startMs = wStart,
                        endMs = wStart + wDur,
                        text = wText,
                    )
                    textBuilder.append(wText)
                }
            }
            val finalText = if (words.isNotEmpty()) {
                hasWordSync = true
                textBuilder.toString().trimEnd()
            } else {
                item.optString("text", "").trim()
            }
            if (finalText.isBlank()) continue
            val normalizedWords = if (words.isNotEmpty()) {
                val last = words.last()
                if (last.text.endsWith(" ")) {
                    words.dropLast(1) + last.copy(text = last.text.trimEnd())
                } else words
            } else emptyList()
            lines += SyncedLyricLine(
                startMs = startMs,
                endMs = endMs,
                text = finalText,
                words = normalizedWords,
                romanization = LyricsRomanizer.romanizeIfNonLatin(finalText),
            )
        }
        if (lines.isEmpty()) return@runCatching null
        LyricsDocument(
            lines = lines.sortedBy { it.startMs },
            source = if (sourceTag.equals("Apple", ignoreCase = true)) "Apple Music" else sourceTag,
            offsetMs = 0L,
            isWordSynced = hasWordSync,
            isSynced = true,
        )
    }.getOrNull()

    private fun fetchAppleTtmlLyrics(track: Track): LyricsDocument? = runCatching {
        val cleanTitle = AppleMusicMatcher.cleanTitle(track.title).ifBlank { track.title }
        val primaryArtist = track.artist.split(",", "&", "feat.", "ft.", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty().ifBlank { track.artist }
        val qTitle = java.net.URLEncoder.encode(cleanTitle, "UTF-8")
        val qArtist = java.net.URLEncoder.encode(primaryArtist, "UTF-8")
        // Omit &d= duration param: boidu.dev returns HTTP 401 on uncached duration variants
        // while ?s=&a= hits cached Apple Music Word-synced TTML directly without an API key.
        val url = java.net.URL("https://lyrics-api.boidu.dev/getLyrics?s=$qTitle&a=$qArtist")
        val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 12000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36")
            setRequestProperty("Accept", "application/json")
        }
        val body = try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        val rootObj = kotlinx.serialization.json.Json.parseToJsonElement(body) as? kotlinx.serialization.json.JsonObject
            ?: return@runCatching null
        val ttml = (rootObj["ttml"] as? kotlinx.serialization.json.JsonPrimitive)?.content
            ?: return@runCatching null
        parseAppleTtml(ttml)
    }.getOrNull()

    private fun parseAppleTtml(ttml: String): LyricsDocument? {
        if (ttml.isBlank()) return null
        val pRegex = Regex("<p\\b([^>]*)>(.*?)</p>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val spanRegex = Regex("<span\\b([^>]*)>(.*?)</span>(\\s*)", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val beginAttr = Regex("\\bbegin=\"([^\"]+)\"")
        val endAttr = Regex("\\bend=\"([^\"]+)\"")
        val roleBgAttr = Regex("ttm:role=\"x-bg\"", RegexOption.IGNORE_CASE)

        val lines = mutableListOf<SyncedLyricLine>()
        var hasWordSync = false

        for (pMatch in pRegex.findAll(ttml)) {
            val pAttrs = pMatch.groupValues[1]
            val pBody = pMatch.groupValues[2]
            val pStart = beginAttr.find(pAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: continue
            val pEnd = endAttr.find(pAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: (pStart + 4000L)

            val bgRegex = Regex("<span\\b[^>]*ttm:role=\"x-bg\"[^>]*>(.*?)</span>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            val bgSnippets = bgRegex.findAll(pBody).map { it.groupValues[1] }.toList()
            val cleanedBody = pBody.replace(bgRegex, "")

            val words = mutableListOf<WordTiming>()
            val textBuilder = StringBuilder()
            for (sMatch in spanRegex.findAll(cleanedBody)) {
                val sAttrs = sMatch.groupValues[1]
                if (roleBgAttr.containsMatchIn(sAttrs)) continue
                val sStart = beginAttr.find(sAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: continue
                val sEnd = endAttr.find(sAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: (sStart + 250L)
                val rawWord = unescapeXml(sMatch.groupValues[2].replace(Regex("<[^>]+>"), ""))
                val trailingWs = if (sMatch.groupValues[3].isNotEmpty()) " " else ""
                if (rawWord.isEmpty()) continue
                val token = rawWord + trailingWs
                words += WordTiming(
                    startMs = sStart,
                    endMs = sEnd.coerceAtLeast(sStart + 60L),
                    text = token,
                )
                textBuilder.append(token)
            }

            val finalText = if (words.isNotEmpty()) {
                hasWordSync = true
                textBuilder.toString().trimEnd()
            } else {
                unescapeXml(cleanedBody.replace(Regex("<[^>]+>"), "")).trim()
            }
            if (finalText.isBlank()) continue
            val normalizedWords = if (words.isNotEmpty()) {
                val last = words.last()
                if (last.text.endsWith(" ")) {
                    words.dropLast(1) + last.copy(text = last.text.trimEnd())
                } else words
            } else emptyList()

            lines += SyncedLyricLine(
                startMs = pStart,
                endMs = pEnd.coerceAtLeast(pStart + 300L),
                text = finalText,
                words = normalizedWords,
                romanization = LyricsRomanizer.romanizeIfNonLatin(finalText),
            )
            // Extract Apple Music TTML background vocal spans (ttm:role="x-bg") as distinct lines
            for (bgRaw in bgSnippets) {
                val bgWords = mutableListOf<WordTiming>()
                val bgTextBuilder = StringBuilder()
                for (bMatch in spanRegex.findAll(bgRaw)) {
                    val bAttrs = bMatch.groupValues[1]
                    val bStart = beginAttr.find(bAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: continue
                    val bEnd = endAttr.find(bAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: (bStart + 250L)
                    val bWord = unescapeXml(bMatch.groupValues[2].replace(Regex("<[^>]+>"), ""))
                    val bWs = if (bMatch.groupValues[3].isNotEmpty()) " " else ""
                    if (bWord.isEmpty()) continue
                    val tok = bWord + bWs
                    bgWords += WordTiming(text = tok, startMs = bStart, endMs = bEnd.coerceAtLeast(bStart + 60L))
                    bgTextBuilder.append(tok)
                }
                val bgText = (if (bgWords.isNotEmpty()) bgTextBuilder.toString().trimEnd()
                    else unescapeXml(bgRaw.replace(Regex("<[^>]+>"), "")).trim())
                    .removePrefix("(").removeSuffix(")").trim()
                if (bgText.isNotBlank()) {
                    val bgStart = bgWords.firstOrNull()?.startMs ?: pStart
                    val bgEnd = bgWords.lastOrNull()?.endMs ?: pEnd
                    lines += SyncedLyricLine(
                        startMs = bgStart,
                        endMs = bgEnd.coerceAtLeast(bgStart + 250L),
                        text = bgText,
                        words = bgWords,
                        romanization = LyricsRomanizer.romanizeIfNonLatin(bgText),
                        isBackgroundVocal = true,
                    )
                }
            }
        }

        if (lines.isEmpty()) return null
        return LyricsDocument(
            lines = lines.sortedBy { it.startMs },
            source = "Apple Music TTML",
            offsetMs = 0L,
            isWordSynced = hasWordSync,
            isSynced = true,
        )
    }

    private fun insertInterludeGaps(lines: List<SyncedLyricLine>): List<SyncedLyricLine> {
        if (lines.size < 2) return lines
        val sorted = lines.sortedBy { it.startMs }
        val out = ArrayList<SyncedLyricLine>(sorted.size + 4)
        for (i in sorted.indices) {
            val cur = sorted[i]
            out += cur
            val next = sorted.getOrNull(i + 1) ?: continue
            val gapStart = cur.endMs
            val gapEnd = next.startMs
            if (!cur.isBackgroundVocal && !next.isBackgroundVocal && gapEnd - gapStart >= 5_500L && cur.text != "• • •") {
                out += SyncedLyricLine(
                    startMs = gapStart + 400L,
                    endMs = (gapEnd - 400L).coerceAtLeast(gapStart + 1000L),
                    text = "• • •",
                    isInterlude = true,
                )
            }
        }
        return out
    }

    private fun parseTtmlTimeMs(raw: String): Long? {
        val s = raw.trim().removeSuffix("s")
        val parts = s.split(":")
        return when (parts.size) {
            1 -> (parts[0].toDoubleOrNull()?.times(1000.0))?.toLong()
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val sec = parts[1].toDoubleOrNull() ?: return null
                m * 60_000L + (sec * 1000.0).toLong()
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val sec = parts[2].toDoubleOrNull() ?: return null
                h * 3_600_000L + m * 60_000L + (sec * 1000.0).toLong()
            }
            else -> null
        }
    }

    private fun unescapeXml(s: String): String = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")

    private fun fetchNetEaseLyrics(track: Track): LyricsDocument? = runCatching {
        val q = URLEncoder.encode("${track.title} ${track.artist}", "UTF-8")
        val searchUrl = URL("https://music.163.com/api/search/get/web?s=$q&type=1&limit=3")
        val searchConn = (searchUrl.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("Referer", "https://music.163.com/")
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        val searchBody = try {
            searchConn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            searchConn.disconnect()
        }
        val root = json.parseToJsonElement(searchBody).jsonObject
        val songs = root["result"]?.jsonObject?.get("songs")?.jsonArray ?: return null
        val songId = songs.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.content ?: return null

        val lrcUrl = URL("https://music.163.com/api/song/lyric?id=$songId&lv=1&kv=1&tv=-1&yv=1")
        val lrcConn = (lrcUrl.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("Referer", "https://music.163.com/")
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        val lrcBody = try {
            lrcConn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            lrcConn.disconnect()
        }
        val lrcJson = json.parseToJsonElement(lrcBody).jsonObject

        // Prefer YRC (word-by-word) if present
        val yrcRaw = lrcJson["yrc"]?.jsonObject?.get("lyric")?.jsonPrimitive?.content
        if (!yrcRaw.isNullOrBlank()) {
            parseNetEaseYrc(yrcRaw)?.let { return it }
        }
        val lrcRaw = lrcJson["lrc"]?.jsonObject?.get("lyric")?.jsonPrimitive?.content
        if (!lrcRaw.isNullOrBlank()) {
            return LrcParser.parse(lrcRaw, "NetEase", track.durationMs)
        }
        null
    }.getOrNull()

    private val YRC_LINE = Regex("""^\[(\d+),(\d+)](.+)$""")
    private val YRC_WORD = Regex("""\((\d+),(\d+),\d+\)([^(]*)""")

    private fun parseNetEaseYrc(raw: String): LyricsDocument? {
        val lines = mutableListOf<SyncedLyricLine>()
        for (rawLine in raw.lines()) {
            val m = YRC_LINE.find(rawLine.trim()) ?: continue
            val start = m.groupValues[1].toLongOrNull() ?: continue
            val dur = m.groupValues[2].toLongOrNull() ?: 3000L
            val body = m.groupValues[3]
            val words = YRC_WORD.findAll(body).mapNotNull { wm ->
                val ws = wm.groupValues[1].toLongOrNull() ?: return@mapNotNull null
                val wd = wm.groupValues[2].toLongOrNull() ?: 250L
                val wt = wm.groupValues[3]
                if (wt.isEmpty()) null else WordTiming(text = wt, startMs = ws, endMs = ws + wd)
            }.toList()
            if (words.isEmpty()) continue
            val fullText = words.joinToString("") { it.text }.trim()
            if (fullText.isEmpty()) continue
            lines += SyncedLyricLine(
                startMs = start,
                endMs = start + dur,
                text = fullText,
                words = words,
                romanization = LyricsRomanizer.romanizeIfNonLatin(fullText),
            )
        }
        if (lines.isEmpty()) return null
        return LyricsDocument(lines = lines, source = "NetEase Word", isWordSynced = true)
    }

    fun exportLrcToMusicFolder(track: Track, doc: LyricsDocument): File? = runCatching {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            "Cadence",
        ).apply { mkdirs() }
        val file = File(dir, "${sanitize(track.artist)} - ${sanitize(track.title)}.lrc")
        file.writeText(LrcParser.exportLrc(doc, track.title, track.artist))
        file
    }.getOrNull()

    private fun sanitize(input: String): String =
        input.replace(Regex("""[\\/:*?"<>|]"""), "_").trim()

    private fun fetchLrcLibSyncedSearch(cleanTitle: String, artist: String, durationMs: Long): LyricsDocument? {
        return runCatching {
            val q = java.net.URLEncoder.encode("$cleanTitle $artist".trim(), "UTF-8")
            val url = java.net.URL("https://lrclib.net/api/search?q=$q")
            val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "CadenceMusic/1.0")
            }
            val body = try {
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
            val arr = org.json.JSONArray(body)
            var bestLrc: String? = null
            var bestDiff = Long.MAX_VALUE
            val targetSec = durationMs / 1000L
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" } ?: continue
                val dur = obj.optDouble("duration", 0.0).toLong()
                val diff = if (targetSec > 0L && dur > 0L) kotlin.math.abs(targetSec - dur) else 0L
                if (diff < bestDiff) {
                    bestDiff = diff
                    bestLrc = synced
                }
            }
            bestLrc?.let { LrcParser.parse(it, "LRCLIB", durationMs) }
        }.getOrNull()
    }
}
