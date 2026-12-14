package com.cadence.music.recognition

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class RecognizedTrack(
    val title: String,
    val artist: String,
)

object SongRecognitionManager {

    private const val SAMPLE_RATE = 16_000
    private const val CAPTURE_SECONDS = 4
    private val json = Json { ignoreUnknownKeys = true }

    @SuppressLint("MissingPermission")
    suspend fun listenAndIdentify(): RecognizedTrack? = withContext(Dispatchers.IO) {
        val totalSamples = SAMPLE_RATE * CAPTURE_SECONDS
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2,
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@withContext null
        }

        val samples = ShortArray(totalSamples)
        var offset = 0
        try {
            recorder.startRecording()
            while (offset < totalSamples) {
                val read = recorder.read(samples, offset, minOf(2048, totalSamples - offset))
                if (read <= 0) break
                offset += read
            }
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }

        if (offset < SAMPLE_RATE) return@withContext null
        val trimmed = if (offset < samples.size) samples.copyOf(offset) else samples
        val sig = ShazamFingerprinter.generate(trimmed) ?: return@withContext null
        queryShazam(sig)
    }

    private fun queryShazam(sig: ShazamFingerprinter.Signature): RecognizedTrack? = runCatching {
        val u1 = UUID.randomUUID().toString().uppercase()
        val u2 = UUID.randomUUID().toString().uppercase()
        val endpoint = "https://amp.shazam.com/discovery/v5/en/US/android/-/tag/$u1/$u2" +
            "?sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&video=v3"
        val payload = buildJsonObject {
            put("geolocation", buildJsonObject {
                put("altitude", 300)
                put("latitude", 45)
                put("longitude", 2)
            })
            put("signature", buildJsonObject {
                put("samplems", sig.sampleDurationMs)
                put("timestamp", System.currentTimeMillis())
                put("uri", sig.uri)
            })
            put("timestamp", System.currentTimeMillis())
            put("timezone", "UTC")
        }.toString()

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "Dalvik/2.1.0 (Linux; U; Android 15; Pixel 8a)")
        }
        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
        val body = try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        val root = json.parseToJsonElement(body) as? JsonObject ?: return@runCatching null
        val track = root["track"] as? JsonObject ?: return@runCatching null
        val title = track["title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@runCatching null
        val artist = track["subtitle"]?.jsonPrimitive?.contentOrNull.orEmpty()
        RecognizedTrack(title = title, artist = artist)
    }.getOrNull()
}
