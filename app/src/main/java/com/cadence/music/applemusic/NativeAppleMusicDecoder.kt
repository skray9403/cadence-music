package com.cadence.music.applemusic

/**
 * JNI adapter for the pinned Temari / fragmented-MP4 decoder.
 *
 * Build app/src/main/jniLibs/arm64-v8a/libcadence_applemusic_native.so with
 * tools/build-applemusic-native.sh before attempting FairPlay HLS playback.
 */
object NativeAppleMusicDecoder {
    private val libraryLoaded: Boolean = runCatching {
        System.loadLibrary("cadence_applemusic_native")
    }.isSuccess

    val isAvailable: Boolean
        get() = libraryLoaded

    fun create(contextJson: String?, fixedPrefetch: Boolean, enhancedHls: Boolean): Long {
        check(libraryLoaded) {
            "Apple Music FairPlay support is not packaged. Build the arm64 native library first."
        }
        return nativeCreate(contextJson.orEmpty(), fixedPrefetch, enhancedHls).also {
            check(it != 0L) { "Could not initialize the Apple Music FairPlay decoder" }
        }
    }

    fun process(handle: Long, bytes: ByteArray): ByteArray {
        check(handle != 0L) { "Apple Music decoder handle is invalid" }
        return nativeProcess(handle, bytes)
    }

    fun release(handle: Long) {
        if (libraryLoaded && handle != 0L) nativeRelease(handle)
    }

    private external fun nativeCreate(contextJson: String, fixedPrefetch: Boolean, enhancedHls: Boolean): Long
    private external fun nativeProcess(handle: Long, input: ByteArray): ByteArray
    private external fun nativeRelease(handle: Long)
}
