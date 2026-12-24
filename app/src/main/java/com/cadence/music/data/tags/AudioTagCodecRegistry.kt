package com.cadence.music.data.tags

import java.io.File

enum class AudioContainerFormat { FLAC, OGG, WAV, AIFF, MP4_ALAC, ID3_MP3, UNKNOWN }

/**
 * Pure-Kotlin magic-byte audio container sniffer & atomic file writer (zero native TagLib .so).
 */
object AudioTagCodecRegistry {
    fun sniffFormat(header: ByteArray): AudioContainerFormat {
        if (header.size < 4) return AudioContainerFormat.UNKNOWN
        val s4 = String(header, 0, 4, Charsets.US_ASCII)
        return when {
            s4 == "fLaC" -> AudioContainerFormat.FLAC
            s4 == "OggS" -> AudioContainerFormat.OGG
            s4 == "RIFF" && header.size >= 12 && String(header, 8, 4, Charsets.US_ASCII) == "WAVE" -> AudioContainerFormat.WAV
            s4 == "FORM" && header.size >= 12 && String(header, 8, 4, Charsets.US_ASCII) in setOf("AIFF", "AIFC") -> AudioContainerFormat.AIFF
            header.size >= 8 && String(header, 4, 4, Charsets.US_ASCII) == "ftyp" -> AudioContainerFormat.MP4_ALAC
            header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte() -> AudioContainerFormat.ID3_MP3
            else -> AudioContainerFormat.UNKNOWN
        }
    }

    fun atomicReplace(target: File, bytes: ByteArray) {
        val parent = target.parentFile ?: error("Missing parent dir")
        if (!parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${target.name}.cadence.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
    }
}
