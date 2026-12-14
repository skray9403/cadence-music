package com.cadence.music.nectar

/**
 * JNI bridge to the cross-platform Rust `libnectarcast` core (`libnectarcast.so`).
 *
 * Gracefully degrades when the native `.so` is not bundled for the current ABI
 * so JVM unit tests and pure-Kotlin fallbacks remain unaffected.
 */
object NectarCoreJni {
    val isAvailable: Boolean by lazy {
        try {
            System.loadLibrary("nectarcast")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    external fun nativeMonotonicUs(): Long

    external fun nativeGenerateIdentity(displayName: String): String

    external fun nativeClockComputeSample(
        t1Us: Long,
        t2Us: Long,
        t3Us: Long,
        t4Us: Long,
    ): String

    external fun nativeEncodeFrame(
        epoch: Long,
        seq: Long,
        payloadJson: String,
    ): ByteArray

    external fun nativeDecodeFrame(cborBytes: ByteArray): String

    external fun nativeSpake2DeriveSas(
        pin: String,
        isInitiator: Boolean,
        peerMsg: ByteArray,
    ): String
}
