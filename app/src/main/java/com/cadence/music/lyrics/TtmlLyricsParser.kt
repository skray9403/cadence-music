package com.cadence.music.lyrics

/**
 * Hardened pure-Kotlin TTML lyrics parser:
 * - Rejects <!DOCTYPE and <!ENTITY upfront (XXE / entity-expansion protection)
 * - Caps payload size (512 KB) and paragraph count (5,000)
 * - Parses <p begin="..." end="..."> and nested syllable <span begin="..." end="...">
 */
object TtmlLyricsParser {
    const val MAX_BYTES: Int = 512 * 1024
    const val MAX_PARAGRAPHS: Int = 5_000

    private val P_REGEX = Regex(
        """<p\b([^>]*)>(.*?)</p>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )
    private val SPAN_REGEX = Regex(
        """<span\b([^>]*)>(.*?)</span>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
    )
    private val BEGIN_REGEX = Regex("""begin\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
    private val END_REGEX = Regex("""end\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
    private val TAG_STRIP = Regex("""<[^>]+>""")

    fun parse(xml: String): LyricsDocument? {
        if (xml.isBlank() || xml.length > MAX_BYTES) return null
        val upper = xml.uppercase()
        if (upper.contains("<!DOCTYPE") || upper.contains("<!ENTITY")) return null

        val lines = mutableListOf<SyncedLyricLine>()
        var hasWordSync = false

        for (match in P_REGEX.findAll(xml)) {
            if (lines.size >= MAX_PARAGRAPHS) break
            val attrs = match.groupValues[1]
            val body = match.groupValues[2]
            val pBegin = BEGIN_REGEX.find(attrs)?.groupValues?.get(1)?.let(::parseTimestampMs) ?: continue
            val pEnd = END_REGEX.find(attrs)?.groupValues?.get(1)?.let(::parseTimestampMs) ?: (pBegin + 4000L)

            val spanMatches = SPAN_REGEX.findAll(body).toList()
            val words = mutableListOf<WordTiming>()
            for (i in spanMatches.indices) {
                val sp = spanMatches[i]
                val sAttrs = sp.groupValues[1]
                val rawInner = decodeEntities(TAG_STRIP.replace(sp.groupValues[2], ""))
                val trimmed = rawInner.trim()
                if (trimmed.isEmpty()) continue
                val hasTrailingSpace = if (i + 1 < spanMatches.size) {
                    val gap = body.substring(sp.range.last + 1, spanMatches[i + 1].range.first)
                    rawInner.last().isWhitespace() || gap.any { it.isWhitespace() }
                } else {
                    false
                }
                val sText = if (hasTrailingSpace) "$trimmed " else trimmed
                val sBegin = BEGIN_REGEX.find(sAttrs)?.groupValues?.get(1)?.let(::parseTimestampMs) ?: pBegin
                val sEnd = END_REGEX.find(sAttrs)?.groupValues?.get(1)?.let(::parseTimestampMs) ?: pEnd
                words.add(WordTiming(text = sText, startMs = sBegin, endMs = sEnd.coerceAtLeast(sBegin + 50L)))
            }
            if (words.isNotEmpty()) hasWordSync = true

            val fullText = if (words.isNotEmpty()) {
                words.joinToString("") { it.text }.trim()
            } else {
                decodeEntities(TAG_STRIP.replace(body, "")).replace(Regex("""\s+"""), " ").trim()
            }
            if (fullText.isEmpty()) continue

            lines.add(
                SyncedLyricLine(
                    startMs = pBegin,
                    endMs = pEnd.coerceAtLeast(pBegin + 200L),
                    text = fullText,
                    words = words,
                )
            )
        }

        if (lines.isEmpty()) return null
        return LyricsDocument(
            lines = lines.sortedBy { it.startMs },
            source = "TTML",
            isWordSynced = hasWordSync,
            isSynced = true,
        )
    }

    fun parseTimestampMs(raw: String): Long? {
        val s = raw.trim()
        if (s.endsWith("s", ignoreCase = true) && !s.contains(":")) {
            val sec = s.dropLast(1).toDoubleOrNull() ?: return null
            return (sec * 1000.0).toLong().coerceAtLeast(0L)
        }
        val parts = s.split(":")
        return when (parts.size) {
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val sec = parts[1].toDoubleOrNull() ?: return null
                (m * 60_000L + (sec * 1000.0).toLong()).coerceAtLeast(0L)
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val sec = parts[2].toDoubleOrNull() ?: return null
                (h * 3_600_000L + m * 60_000L + (sec * 1000.0).toLong()).coerceAtLeast(0L)
            }
            else -> s.toDoubleOrNull()?.let { (it * 1000.0).toLong().coerceAtLeast(0L) }
        }
    }

    private fun decodeEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
}
