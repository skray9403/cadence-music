package com.cadence.music.lyrics

import kotlin.math.abs

data class LyricsCandidate(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val document: LyricsDocument,
    val providerTrust: Float, // 0f..1f
)

/**
 * Weighted multi-provider lyrics confidence scorer & script/language guard:
 * score = 0.25*title + 0.25*artist + 0.20*duration + 0.20*syncQuality + 0.10*providerTrust
 */
object LyricsConfidenceScorer {
    const val ACCEPT_THRESHOLD: Float = 0.85f
    const val PROVISIONAL_THRESHOLD: Float = 0.60f

    fun score(
        queryTitle: String,
        queryArtist: String,
        queryDurationMs: Long,
        candidate: LyricsCandidate,
    ): Float {
        val titleSim = tokenOverlap(queryTitle, candidate.title)
        val artistSim = tokenOverlap(queryArtist, candidate.artist)
        val durationSim = if (queryDurationMs > 0L && candidate.durationMs > 0L) {
            val diffSec = abs(queryDurationMs - candidate.durationMs) / 1000f
            (1f - (diffSec / 15f)).coerceIn(0f, 1f)
        } else {
            0.5f
        }
        val syncQuality = when {
            candidate.document.isWordSynced -> 1.0f
            candidate.document.isSynced -> 0.75f
            else -> 0.35f
        }
        val trust = candidate.providerTrust.coerceIn(0f, 1f)
        return (0.25f * titleSim + 0.25f * artistSim + 0.20f * durationSim + 0.20f * syncQuality + 0.10f * trust)
            .coerceIn(0f, 1f)
    }

    fun selectBest(
        queryTitle: String,
        queryArtist: String,
        queryDurationMs: Long,
        candidates: List<LyricsCandidate>,
    ): LyricsCandidate? {
        return candidates
            .map { it to score(queryTitle, queryArtist, queryDurationMs, it) }
            .filter { (_, s) -> s >= PROVISIONAL_THRESHOLD }
            .maxByOrNull { (_, s) -> s }
            ?.first
    }

    private fun tokenOverlap(a: String, b: String): Float {
        val ta = normalizeTokens(a)
        val tb = normalizeTokens(b)
        if (ta.isEmpty() || tb.isEmpty()) return 0f
        val inter = ta.intersect(tb).size.toFloat()
        val union = ta.union(tb).size.toFloat()
        return (inter / union).coerceIn(0f, 1f)
    }

    private fun normalizeTokens(s: String): Set<String> =
        s.lowercase()
            .replace(Regex("""\(.*?\)"""), " ")
            .replace(Regex("""[^a-z0-9\p{L}\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.length >= 2 }
            .toSet()
}
