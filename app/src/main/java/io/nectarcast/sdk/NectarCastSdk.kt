package io.nectarcast.sdk

import android.content.Context
import org.json.JSONObject

data class NectarClockSample(
    val rttUs: Long,
    val offsetUs: Long,
)

data class NectarIdentityInfo(
    val deviceId: String,
    val displayName: String,
    val ed25519PubHex: String,
    val x25519PubHex: String,
    val rawJson: String,
)

/**
 * High-level pluggable entry point for integrating NectarCast v2 into any Android app.
 */
object NectarCastSdk {
    private const val PREFS_NAME = "io_nectarcast_sdk"
    private const val KEY_IDENTITY_JSON = "v2_identity_json"

    val isNativeLoaded: Boolean
        get() = NectarCastJni.isAvailable

    fun monotonicUs(): Long =
        if (NectarCastJni.isAvailable) NectarCastJni.nativeMonotonicUs()
        else System.nanoTime() / 1_000L

    fun loadOrCreateIdentity(context: Context, displayName: String): NectarIdentityInfo? {
        if (!NectarCastJni.isAvailable) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_IDENTITY_JSON, null)
            ?: runCatching { NectarCastJni.nativeGenerateIdentity(displayName) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.also { prefs.edit().putString(KEY_IDENTITY_JSON, it).apply() }
            ?: return null

        return runCatching {
            val obj = JSONObject(raw)
            NectarIdentityInfo(
                deviceId = obj.getString("deviceId"),
                displayName = obj.getString("displayName"),
                ed25519PubHex = obj.getString("ed25519PubHex"),
                x25519PubHex = obj.getString("x25519PubHex"),
                rawJson = raw,
            )
        }.getOrNull()
    }

    fun computeClockSample(t1Us: Long, t2Us: Long, t3Us: Long, t4Us: Long): NectarClockSample? {
        if (!NectarCastJni.isAvailable) return null
        return runCatching {
            val obj = JSONObject(NectarCastJni.nativeClockComputeSample(t1Us, t2Us, t3Us, t4Us))
            NectarClockSample(
                rttUs = obj.getLong("rttUs"),
                offsetUs = obj.getLong("offsetUs"),
            )
        }.getOrNull()
    }

    fun encodeFrame(epoch: Long, seq: Long, payloadJson: String): ByteArray? {
        if (!NectarCastJni.isAvailable) return null
        return runCatching { NectarCastJni.nativeEncodeFrame(epoch, seq, payloadJson) }.getOrNull()
    }

    fun decodeFrame(cborBytes: ByteArray): String? {
        if (!NectarCastJni.isAvailable) return null
        return runCatching { NectarCastJni.nativeDecodeFrame(cborBytes) }.getOrNull()
    }
}
