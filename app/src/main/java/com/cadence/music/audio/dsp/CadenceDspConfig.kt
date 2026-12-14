package com.cadence.music.audio.dsp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

@Serializable
enum class PeqFilterType { PK, LSC, HSC }

@Serializable
enum class ReverbPreset(
    val label: String,
    val decaySec: Float,
    val preDelayMs: Float,
    val dampingHz: Float,
) {
    ROOM("Room", 0.6f, 5f, 6000f),
    HALL("Hall", 2.2f, 20f, 4500f),
    PLATE("Plate", 1.5f, 0f, 9000f),
    CATHEDRAL("Cathedral", 4.0f, 30f, 3000f),
}

@Serializable
data class PeqFilter(
    val type: PeqFilterType = PeqFilterType.PK,
    val freqHz: Double = 1000.0,
    val gainDb: Double = 0.0,
    val q: Double = 1.41,
    val enabled: Boolean = true,
)

@Serializable
data class CadenceDspConfig(
    val enabled: Boolean = false,
    val bypassOnBitPerfectUsb: Boolean = true,
    val bassDb: Float = 0f,
    val trebleDb: Float = 0f,
    val clarityEnabled: Boolean = false,
    val clarityStrength: Float = 0.45f,
    val crossfeedEnabled: Boolean = false,
    val crossfeedStrength: Float = 0.45f,
    val equalLoudnessEnabled: Boolean = false,
    val equalLoudnessStrength: Float = 0.65f,
    val autoPreampEnabled: Boolean = true,
    val manualPreampDb: Float = 0f,
    val limiterEnabled: Boolean = true,
    val channelBalance: Float = 0f,
    val vocalReductionAmount: Float = 0f,
    val graphicBandsDb: List<Float> = List(9) { 0f },
    val peqProfileName: String? = null,
    val peqPreampDb: Float = 0f,
    val peqFilters: List<PeqFilter> = emptyList(),
    val reverbEnabled: Boolean = false,
    val reverbPreset: ReverbPreset = ReverbPreset.HALL,
    val reverbDecaySec: Float = 2.2f,
    val reverbPreDelayMs: Float = 20f,
    val reverbDampingHz: Float = 4500f,
    val reverbMix: Float = 0.35f,
    val reverbWidth: Float = 1.0f,
) {
    val activePeqCount: Int get() = peqFilters.count { it.enabled && kotlin.math.abs(it.gainDb) > 0.05 }

    fun effectivePreampDb(): Float {
        if (!autoPreampEnabled) return manualPreampDb + peqPreampDb
        var maxBoost = 0.0
        if (bassDb > 0f) maxBoost += bassDb.toDouble()
        if (trebleDb > 0f) maxBoost = max(maxBoost, trebleDb.toDouble())
        val geqPeak = graphicBandsDb.maxOrNull()?.toDouble()?.coerceAtLeast(0.0) ?: 0.0
        maxBoost = max(maxBoost, geqPeak)
        if (clarityEnabled) maxBoost += clarityStrength * 3.0
        if (equalLoudnessEnabled) maxBoost += equalLoudnessStrength * 4.5
        val peqBoost = peqFilters
            .filter { it.enabled && it.gainDb > 0.0 }
            .maxOfOrNull { it.gainDb } ?: 0.0
        val autoHeadroom = -(maxBoost + peqBoost * 0.65).coerceIn(0.0, 14.0)
        return (autoHeadroom + manualPreampDb + peqPreampDb).toFloat().coerceIn(-18f, 6f)
    }
}

/**
 * Genuine ISO 226:2003 Equal-Loudness Contour table ported from SquigNative.
 */
object Iso226 {
    private val FREQS = doubleArrayOf(
        20.0, 25.0, 31.5, 40.0, 50.0, 63.0, 80.0, 100.0, 125.0, 160.0,
        200.0, 250.0, 315.0, 400.0, 500.0, 630.0, 800.0, 1000.0, 1250.0,
        1600.0, 2000.0, 2500.0, 3150.0, 4000.0, 5000.0, 6300.0, 8000.0,
        10000.0, 12500.0,
    )
    private val ALPHA_F = doubleArrayOf(
        0.532, 0.506, 0.480, 0.455, 0.432, 0.409, 0.387, 0.367, 0.349, 0.330,
        0.315, 0.301, 0.288, 0.276, 0.267, 0.259, 0.253, 0.250, 0.246,
        0.244, 0.243, 0.243, 0.243, 0.242, 0.242, 0.245, 0.254, 0.271, 0.301,
    )
    private val L_U = doubleArrayOf(
        -31.6, -27.2, -23.0, -19.1, -15.9, -13.0, -10.3, -8.1, -6.2, -4.5,
        -3.1, -2.0, -1.1, -0.4, 0.0, 0.3, 0.5, 0.0, -2.7,
        -4.1, -1.0, 1.7, 2.5, 1.2, -2.1, -7.1, -11.2, -10.7, -3.1,
    )
    private val T_F = doubleArrayOf(
        78.5, 68.7, 59.5, 51.1, 44.0, 37.5, 31.5, 26.5, 22.1, 17.9,
        14.4, 11.4, 8.6, 6.2, 4.4, 3.0, 2.2, 2.4, 3.5,
        1.7, -1.3, -4.2, -6.0, -5.4, -1.5, 6.0, 12.6, 13.9, 12.3,
    )
    private val LOG_FREQS = DoubleArray(FREQS.size) { ln(FREQS[it]) }

    private fun splAtIndex(idx: Int, phon: Double): Double {
        val af = ALPHA_F[idx]
        val lu = L_U[idx]
        val tf = T_F[idx]
        val bf = 0.4 * 10.0.pow(((tf + lu) / 10.0) - 9.0)
        val afTerm = 4.47e-3 * (10.0.pow(0.025 * phon) - 1.15) + bf.pow(af)
        return (10.0 / af) * kotlin.math.log10(afTerm) - lu + 94.0
    }

    fun compensationDb(freqHz: Double, referencePhon: Double = 80.0, currentPhon: Double = 55.0): Double {
        val f = freqHz.coerceIn(FREQS.first(), FREQS.last())
        val logF = ln(f)
        val idx1k = 17
        val ref1k = splAtIndex(idx1k, referencePhon)
        val cur1k = splAtIndex(idx1k, currentPhon)
        fun deltaAt(idx: Int): Double {
            val dRef = splAtIndex(idx, referencePhon) - ref1k
            val dCur = splAtIndex(idx, currentPhon) - cur1k
            return dCur - dRef
        }
        for (i in 0 until FREQS.size - 1) {
            if (logF >= LOG_FREQS[i] && logF <= LOG_FREQS[i + 1]) {
                val t = (logF - LOG_FREQS[i]) / (LOG_FREQS[i + 1] - LOG_FREQS[i])
                return deltaAt(i) * (1.0 - t) + deltaAt(i + 1) * t
            }
        }
        return deltaAt(FREQS.lastIndex)
    }
}

object AutoEqParser {
    private val PREAMP_REGEX = Regex("""Preamp:\s*([+-]?\d+(?:\.\d+)?)\s*dB""", RegexOption.IGNORE_CASE)
    private val FILTER_REGEX = Regex(
        """Filter\s+\d+:\s*(ON|OFF)\s+(PK|LSC|HSC|LS|HS)\s+Fc\s+(\d+(?:\.\d+)?)\s*Hz\s+Gain\s+([+-]?\d+(?:\.\d+)?)\s*dB(?:\s+Q\s+(\d+(?:\.\d+)?))?""",
        RegexOption.IGNORE_CASE,
    )

    data class ParsedProfile(
        val name: String,
        val preampDb: Float,
        val filters: List<PeqFilter>,
    )

    fun parse(rawText: String, fallbackName: String = "Imported AutoEQ"): ParsedProfile? {
        val preamp = PREAMP_REGEX.find(rawText)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
        val filters = FILTER_REGEX.findAll(rawText).mapNotNull { m ->
            val enabled = m.groupValues[1].equals("ON", ignoreCase = true)
            val type = when (m.groupValues[2].uppercase()) {
                "LSC", "LS" -> PeqFilterType.LSC
                "HSC", "HS" -> PeqFilterType.HSC
                else -> PeqFilterType.PK
            }
            val freq = m.groupValues[3].toDoubleOrNull()?.coerceIn(20.0, 20000.0) ?: return@mapNotNull null
            val gain = m.groupValues[4].toDoubleOrNull()?.coerceIn(-24.0, 24.0) ?: return@mapNotNull null
            val q = m.groupValues[5].toDoubleOrNull()?.coerceIn(0.1, 20.0) ?: 0.707
            PeqFilter(type = type, freqHz = freq, gainDb = gain, q = q, enabled = enabled)
        }.toList()
        if (filters.isEmpty()) return null
        val firstLine = rawText.lineSequence().firstOrNull { it.trim().startsWith("#") }
            ?.removePrefix("#")?.trim()?.takeIf { it.isNotBlank() }
        return ParsedProfile(
            name = firstLine ?: fallbackName,
            preampDb = preamp.coerceIn(-18f, 6f),
            filters = filters,
        )
    }
}

object CadenceDspStore {
    @Volatile var lastRmsDb: Float = -60f
    val GRAPHIC_FREQS = doubleArrayOf(63.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
    val GRAPHIC_LABELS = listOf("63", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _config = MutableStateFlow(CadenceDspConfig())
    val config: StateFlow<CadenceDspConfig> = _config.asStateFlow()

    private val atomicConfig = AtomicReference(CadenceDspConfig())
    private val usbBitPerfectActive = AtomicBoolean(false)

    @Volatile
    var version: Long = 1L
        private set

    fun current(): CadenceDspConfig = atomicConfig.get()

    fun isUsbBitPerfectActive(): Boolean = usbBitPerfectActive.get()

    fun setUsbBitPerfectActive(active: Boolean) {
        if (usbBitPerfectActive.getAndSet(active) != active) {
            version++
        }
    }

    fun update(newConfig: CadenceDspConfig) {
        atomicConfig.set(newConfig)
        _config.value = newConfig
        version++
    }

    fun serialize(config: CadenceDspConfig): String = json.encodeToString(config)

    fun deserialize(raw: String): CadenceDspConfig? = runCatching {
        if (raw.isBlank()) null else json.decodeFromString<CadenceDspConfig>(raw)
    }.getOrNull()
}
