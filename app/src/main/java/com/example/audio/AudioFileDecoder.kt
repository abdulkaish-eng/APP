package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Decodes local audio files (MP3, WAV, FLAC, M4A, OGG) from a SAF content Uri
 * into interleaved stereo 44.1 kHz PCM16 for low-latency mixing and BPM analysis.
 * Uses Android's zero-permission OpenDocument flow.
 */
object AudioFileDecoder {

    private const val TARGET_SAMPLE_RATE = 44100
    // Cap decoded length at ~4.5 minutes stereo to stay comfortably within mobile RAM.
    private const val MAX_FRAMES = TARGET_SAMPLE_RATE * 270

    fun decodeUri(context: Context, uri: Uri): Result<LoadedAudio> = runCatching {
        val displayName = queryDisplayName(context, uri) ?: "Local Track"
        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { "Local Track" }

        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)

        var audioTrackIdx = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                audioTrackIdx = i
                format = f
                break
            }
        }
        require(audioTrackIdx >= 0 && format != null) { "No audio stream found in file" }

        extractor.selectTrack(audioTrackIdx)
        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val srcSampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        } else {
            TARGET_SAMPLE_RATE
        }
        val srcChannels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
        } else {
            2
        }

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val maxSrcSamples = (MAX_FRAMES.toLong() * srcSampleRate / TARGET_SAMPLE_RATE * srcChannels)
            .coerceAtMost(Int.MAX_VALUE.toLong() / 2)
            .toInt()
        val rawBytes = ByteArrayOutputStream(minOf(4 * 1024 * 1024, maxSrcSamples * 2))
        val info = MediaCodec.BufferInfo()
        var inputEos = false
        var outputEos = false
        var totalRawBytes = 0

        try {
            while (!outputEos && totalRawBytes < maxSrcSamples * 2) {
                if (!inputEos) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val chunk = ByteArray(info.size)
                        outBuf.get(chunk)
                        val remaining = (maxSrcSamples * 2) - totalRawBytes
                        val toWrite = minOf(chunk.size, remaining)
                        if (toWrite > 0) {
                            rawBytes.write(chunk, 0, toWrite)
                            totalRawBytes += toWrite
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputEos = true
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { extractor.release() }
        }

        val byteArray = rawBytes.toByteArray()
        require(byteArray.size >= 4096) { "Decoded audio is empty or too short" }

        val shortBuf = java.nio.ByteBuffer.wrap(byteArray).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val srcSamples = shortBuf.remaining()
        val srcFrames = srcSamples / srcChannels
        require(srcFrames > 1024) { "Track is too short to mix" }

        // Convert to stereo interleaved 44.1kHz PCM16
        val dstFrames = ((srcFrames.toLong() * TARGET_SAMPLE_RATE) / srcSampleRate)
            .toInt()
            .coerceIn(1, MAX_FRAMES)
        val stereoPcm = ShortArray(dstFrames * 2)
        val ratio = srcSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()

        for (i in 0 until dstFrames) {
            val srcPos = i * ratio
            val f0 = srcPos.toInt().coerceIn(0, srcFrames - 1)
            val f1 = (f0 + 1).coerceIn(0, srcFrames - 1)
            val frac = (srcPos - f0).toFloat()

            val l0 = shortBuf.get(f0 * srcChannels).toFloat()
            val l1 = shortBuf.get(f1 * srcChannels).toFloat()
            val r0 = if (srcChannels >= 2) shortBuf.get(f0 * srcChannels + 1).toFloat() else l0
            val r1 = if (srcChannels >= 2) shortBuf.get(f1 * srcChannels + 1).toFloat() else l1

            stereoPcm[i * 2] = (l0 + (l1 - l0) * frac).toInt().coerceIn(-32767, 32767).toShort()
            stereoPcm[i * 2 + 1] = (r0 + (r1 - r0) * frac).toInt().coerceIn(-32767, 32767).toShort()
        }

        val analysis = BpmDetector.analyze(stereoPcm, TARGET_SAMPLE_RATE)
        val (key, camelot) = BpmDetector.estimateKeyFromIndex(abs(cleanTitle.hashCode()))
        val durationMs = (dstFrames * 1000L) / TARGET_SAMPLE_RATE

        val track = DjTrack(
            id = "local_${abs(uri.toString().hashCode())}_${System.currentTimeMillis()}",
            title = cleanTitle,
            artist = "Local Audio",
            genre = mime.substringAfter('/').uppercase().take(6),
            bpm = analysis.bpm,
            musicalKey = key,
            camelotKey = camelot,
            durationMs = durationMs,
            source = TrackSource.LOCAL_FILE,
            uriString = uri.toString(),
        )

        LoadedAudio(
            track = track,
            pcm = stereoPcm,
            sampleRate = TARGET_SAMPLE_RATE,
            waveform = analysis.waveform,
            beatOffsetFrame = analysis.beatOffsetFrame,
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
