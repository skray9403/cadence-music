package com.cadence.music.applemusic

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets

/**
 * Buffers one HLS resource so that FairPlay-protected CMAF fragments can be
 * transformed before Media3's extractor sees them.
 *
 * Ordinary files, playlists and AES-128 HLS resources pass through unchanged.
 * Only SAMPLE-AES playlists carrying an SKD URI activate the native path.
 */
class AppleMusicDataSource(
    private val upstreamFactory: DataSource.Factory,
    private val runtime: AppleMusicPlaybackRuntime,
) : DataSource {
    private val listeners = mutableListOf<TransferListener>()
    private var upstream: DataSource? = null
    private var currentUri: Uri? = null
    private var responseHeaders: Map<String, List<String>> = emptyMap()
    private var payload: ByteArray? = null
    private var passThrough = false
    private var offset = 0

    override fun addTransferListener(transferListener: TransferListener) {
        listeners += transferListener
        upstream?.addTransferListener(transferListener)
    }

    @Throws(IOException::class)
    override fun open(dataSpec: DataSpec): Long {
        close()
        val source = upstreamFactory.createDataSource()
        listeners.forEach(source::addTransferListener)
        upstream = source
        try {
            val openedLength = source.open(dataSpec)
            currentUri = source.uri ?: dataSpec.uri
            responseHeaders = source.responseHeaders
            if (runtime.shouldBuffer(currentUri ?: dataSpec.uri)) {
                val raw = readFully(source)
                payload = runtime.transform(currentUri ?: dataSpec.uri, raw)
                passThrough = false
                offset = 0
                source.close()
                upstream = null
                return payload!!.size.toLong()
            }
            passThrough = true
            offset = 0
            return openedLength
        } catch (error: Exception) {
            runCatching { source.close() }
            upstream = null
            if (error is IOException) throw error
            throw IOException(error.message ?: "Apple Music media transformation failed", error)
        }
    }

    @Throws(IOException::class)
    override fun read(buffer: ByteArray, bufferOffset: Int, length: Int): Int {
        require(bufferOffset >= 0 && length >= 0 && bufferOffset + length <= buffer.size)
        if (length == 0) return 0
        if (passThrough) {
            return upstream?.read(buffer, bufferOffset, length) ?: C.RESULT_END_OF_INPUT
        }
        val data = payload ?: return C.RESULT_END_OF_INPUT
        if (offset >= data.size) return C.RESULT_END_OF_INPUT
        val count = minOf(length, data.size - offset)
        data.copyInto(buffer, bufferOffset, offset, offset + count)
        offset += count
        return count
    }

    override fun getUri(): Uri? = currentUri

    override fun getResponseHeaders(): Map<String, List<String>> = responseHeaders

    @Throws(IOException::class)
    override fun close() {
        runCatching { upstream?.close() }
        upstream = null
        payload = null
        passThrough = false
        offset = 0
    }

    private fun readFully(source: DataSource): ByteArray {
        val output = ByteArrayOutputStream()
        val chunk = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = source.read(chunk, 0, chunk.size)
            if (count == C.RESULT_END_OF_INPUT) break
            if (count == 0) throw IOException("Media source returned no data while a read was pending")
            if (count < 0) throw IOException("Media source returned an unexpected negative read result")
            if (output.size() + count > MAX_BUFFERED_RESOURCE_BYTES) {
                throw IOException("Apple Music HLS resource exceeds the 32 MiB safety limit")
            }
            output.write(chunk, 0, count)
        }
        return output.toByteArray()
    }

    class Factory(
        private val upstreamFactory: DataSource.Factory,
        private val runtime: AppleMusicPlaybackRuntime,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            AppleMusicDataSource(upstreamFactory, runtime)
    }

    companion object {
        private const val MAX_BUFFERED_RESOURCE_BYTES = 32 * 1024 * 1024
    }
}

/**
 * Shared state for the currently loaded Apple Music item. Cadence's player is
 * single-item-at-a-time, so one active session is enough. The lock serializes
 * init-map and fragment work even when Media3 has multiple loader threads.
 */
class AppleMusicPlaybackRuntime(
    private val playbackRepository: AppleMusicPlaybackRepository,
) {
    private val lock = Any()
    private var activeAdamId: String? = null
    private var keyUri: String? = null
    private var contextJson: String? = null
    private var fixedPrefetch = false
    private var enhancedHls = false
    private var originalInitSegment: ByteArray? = null

    fun begin(adamId: String) = synchronized(lock) {
        activeAdamId = adamId
        keyUri = null
        contextJson = null
        fixedPrefetch = false
        enhancedHls = false
        originalInitSegment = null
    }

    fun clear() = synchronized(lock) {
        activeAdamId = null
        keyUri = null
        contextJson = null
        fixedPrefetch = false
        enhancedHls = false
        originalInitSegment = null
    }

    fun shouldBuffer(uri: Uri): Boolean = synchronized(lock) {
        val extension = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
        extension == "m3u8" || keyUri != null
    }

    fun transform(uri: Uri, raw: ByteArray): ByteArray = synchronized(lock) {
        if (isPlaylist(raw)) {
            rewritePlaylist(raw)
        } else if (keyUri != null && isFragmentedMp4(raw)) {
            decryptMp4Resource(raw)
        } else if (keyUri != null) {
            throw IOException("Unsupported Apple Music FairPlay media container at " +
                (uri.lastPathSegment ?: "unknown resource"))
        } else {
            raw
        }
    }

    private fun rewritePlaylist(raw: ByteArray): ByteArray {
        val text = raw.toString(StandardCharsets.UTF_8).removePrefix("\uFEFF")
        if (!text.startsWith("#EXTM3U")) return raw

        if (text.lineSequence().any { it.startsWith("#EXT-X-STREAM-INF:") && it.contains("AUDIO=") }) {
            enhancedHls = true
        }

        val keyLines = text.lineSequence()
            .filter { it.startsWith("#EXT-X-KEY:") || it.startsWith("#EXT-X-SESSION-KEY:") }
            .toList()
        val sampleAes = keyLines.filter { keyMethod(it) == "SAMPLE-AES" }
        if (keyLines.any { keyMethod(it)?.startsWith("SAMPLE-AES-") == true }) {
            throw IOException("Unsupported Apple Music SAMPLE-AES variant")
        }
        if (sampleAes.isEmpty()) return raw
        if (sampleAes.size > 1) {
            val uris = sampleAes.mapNotNull(::extractKeyUri).distinct()
            if (uris.size > 1) {
                throw IOException("Apple Music key rotation is not supported in this playback adapter")
            }
        }

        val skd = extractKeyUri(sampleAes.first())
            ?: throw IOException("Apple Music SAMPLE-AES playlist has no SKD key URI")
        if (!skd.startsWith("skd://")) {
            throw IOException("Unsupported Apple Music SAMPLE-AES key format")
        }
        if (keyUri != null && keyUri != skd) {
            throw IOException("Apple Music changed FairPlay keys inside one media playlist")
        }

        if (keyUri == null) {
            val adamId = activeAdamId
                ?: throw IOException("Apple Music playback session was not initialized")
            keyUri = skd
            fixedPrefetch = skd == GENERIC_PREFETCH_URI
            contextJson = if (fixedPrefetch) {
                null
            } else {
                runBlocking(Dispatchers.IO) {
                    playbackRepository.getFairPlayContext(adamId, skd)
                }
            }
        }

        val rewritten = text.lineSequence().map { line ->
            if ((line.startsWith("#EXT-X-KEY:") || line.startsWith("#EXT-X-SESSION-KEY:")) &&
                keyMethod(line) == "SAMPLE-AES"
            ) {
                "#EXT-X-KEY:METHOD=NONE"
            } else {
                line
            }
        }.joinToString("\n")
        return rewritten.toByteArray(StandardCharsets.UTF_8)
    }

    private fun decryptMp4Resource(raw: ByteArray): ByteArray {
        if (isInitializationSegment(raw)) {
            originalInitSegment = raw.copyOf()
            return decodeWithFreshHandle(raw, includeInit = false)
        }
        if (isMediaFragment(raw)) {
            val init = originalInitSegment
                ?: throw IOException("Apple Music FairPlay media arrived before its CMAF init segment")
            return decodeWithFreshHandle(raw, includeInit = true, initSegment = init)
        }
        throw IOException("Unsupported FairPlay resource. Expected fragmented MP4/CMAF data.")
    }

    private fun decodeWithFreshHandle(
        input: ByteArray,
        includeInit: Boolean,
        initSegment: ByteArray? = null,
    ): ByteArray {
        val handle = try {
            NativeAppleMusicDecoder.create(contextJson, fixedPrefetch, enhancedHls)
        } catch (error: Throwable) {
            throw IOException(error.message ?: "Native Apple Music decoder unavailable", error)
        }
        try {
            if (includeInit) {
                val init = initSegment ?: throw IOException("Missing CMAF initialization section")
                NativeAppleMusicDecoder.process(handle, init)
            }
            return NativeAppleMusicDecoder.process(handle, input)
        } catch (error: Throwable) {
            throw IOException(error.message ?: "FairPlay media decryption failed", error)
        } finally {
            NativeAppleMusicDecoder.release(handle)
        }
    }

    private fun extractKeyUri(line: String): String? {
        val marker = "URI=\""
        val start = line.indexOf(marker)
        if (start < 0) return null
        val valueStart = start + marker.length
        val end = line.indexOf('"', valueStart)
        return line.substring(valueStart, end.takeIf { it > valueStart } ?: return null)
    }

    private fun keyMethod(line: String): String? =
        Regex("""METHOD=([^,]+)""").find(line)?.groupValues?.getOrNull(1)

    private fun isMediaSegmentUri(uri: Uri): Boolean =
        uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase() in
            setOf("ts", "aac", "mp4", "m4s", "m4v", "cmfv")

    private fun isPlaylist(bytes: ByteArray): Boolean =
        bytes.size >= 7 && bytes.toString(StandardCharsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r').startsWith("#EXTM3U")

    private fun isInitializationSegment(bytes: ByteArray): Boolean =
        hasBox(bytes, "ftyp") || hasBox(bytes, "moov")

    private fun isMediaFragment(bytes: ByteArray): Boolean =
        hasBox(bytes, "moof") && hasBox(bytes, "mdat")

    private fun isFragmentedMp4(bytes: ByteArray): Boolean =
        isInitializationSegment(bytes) || isMediaFragment(bytes)

    private fun hasBox(bytes: ByteArray, type: String): Boolean {
        if (bytes.size < 8) return false
        val target = type.toByteArray(StandardCharsets.US_ASCII)
        for (index in 4..(bytes.size - 4)) {
            if (bytes[index] == target[0] && bytes[index + 1] == target[1] &&
                bytes[index + 2] == target[2] && bytes[index + 3] == target[3]
            ) return true
        }
        return false
    }

    companion object {
        private const val GENERIC_PREFETCH_URI =
            "skd://itunes.apple.com/P000000000/s1/e1"
    }
}
