package io.nectarcast.sdk

/**
 * App-agnostic JNI bridge to the cross-platform Rust NectarCast v2 core (`libnectarcast.so`).
 * Drop `jniLibs/<abi>/libnectarcast.so` and `io/nectarcast/sdk/*.kt` into any Android app.
 */
object NectarCastJni {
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
