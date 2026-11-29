package com.openminis.app.telegram

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Decodes a Telegram voice note (Ogg/Opus) into the 16 kHz mono PCM16 WAV the
 * app's speech pipeline transcribes. MediaExtractor only understands Opus in
 * an Ogg container from API 29, so older phones get null and the bridge
 * answers with the "unsupported" copy instead of failing oddly.
 *
 * Opus always decodes to 48 kHz PCM; a linear-interpolation resampler brings
 * it down to 16 kHz, which is plenty for speech and matches what the VAD
 * hands the same transcriber from live captures.
 */
object TelegramVoiceDecoder {

    private const val OUT_SAMPLE_RATE = 16_000
    private const val TIMEOUT_US = 10_000L
    private const val MAX_NOTE_BYTES = 20 * 1024 * 1024

    /** Ogg/Opus bytes -> WAV bytes, or null when this phone cannot decode them. */
    fun oggToWav(ogg: ByteArray): ByteArray? {
        if (Build.VERSION.SDK_INT < 29) return null
        if (ogg.isEmpty() || ogg.size > MAX_NOTE_BYTES) return null
        return runCatching { decode(ogg) }.getOrNull()
    }

    private fun decode(ogg: ByteArray): ByteArray? {
        // MediaExtractor needs a seekable source, so the bytes are staged to a
        // temp file; it never survives the call.
        val tmp = File.createTempFile("tgvoice", ".ogg")
        try {
            tmp.writeBytes(ogg)
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(tmp.absolutePath)
                var trackFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val f = extractor.getTrackFormat(i)
                    val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("audio/")) {
                        extractor.selectTrack(i)
                        trackFormat = f
                        break
                    }
                }
                val format = trackFormat ?: return null
                codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
                codec.configure(format, null, null, 0)
                codec.start()
                val pcm = decodeLoop(extractor, codec)
                val outRate = codec.outputFormat
                    .getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    .takeIf { it > 0 } ?: 48_000
                if (pcm.isEmpty()) return null
                val pcm16k = resample(pcm, outRate, OUT_SAMPLE_RATE)
                return wav(pcm16k, OUT_SAMPLE_RATE)
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        } finally {
            tmp.delete()
        }
    }

    /** Pumps the extractor through the decoder; returns the raw PCM16 stream. */
    private fun decodeLoop(extractor: MediaExtractor, codec: MediaCodec): ByteArray {
        val out = ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        while (!outputDone) {
            if (!inputDone) {
                val idx = codec.dequeueInputBuffer(TIMEOUT_US)
                if (idx >= 0) {
                    val buf: ByteBuffer = codec.getInputBuffer(idx)!!
                    val n = extractor.readSampleData(buf, 0)
                    if (n < 0) {
                        codec.queueInputBuffer(idx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(idx, 0, n, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            when (val idx = codec.dequeueOutputBuffer(info, TIMEOUT_US)) {
                MediaCodec.INFO_TRY_AGAIN_LATER -> if (inputDone) outputDone = true
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { /* rate read after the loop */ }
                else -> if (idx >= 0) {
                    val buf = codec.getOutputBuffer(idx)!!
                    if (info.size > 0) {
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        val bytes = ByteArray(info.size)
                        buf.get(bytes)
                        out.write(bytes)
                    }
                    codec.releaseOutputBuffer(idx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                }
            }
        }
        return out.toByteArray()
    }

    /** Mono PCM16 linear-interpolation resample. */
    private fun resample(pcm: ByteArray, srcRate: Int, dstRate: Int): ByteArray {
        if (srcRate == dstRate) return pcm
        val src = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val srcLen = src.remaining()
        if (srcLen == 0) return ByteArray(0)
        val dstLen = (srcLen.toLong() * dstRate / srcRate).toInt().coerceAtLeast(1)
        val dst = ByteArray(dstLen * 2)
        val dstBuf = ByteBuffer.wrap(dst).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until dstLen) {
            val pos = i.toDouble() * srcRate / dstRate
            val idx = pos.toInt().coerceAtMost(srcLen - 1)
            val frac = pos - idx
            val a = src.get(idx).toInt()
            val b = if (idx + 1 < srcLen) src.get(idx + 1).toInt() else a
            dstBuf.putShort((a + ((b - a) * frac).toInt()).toShort())
        }
        return dst
    }

    /** Canonical 44-byte PCM16 mono WAV header + payload. */
    private fun wav(pcm: ByteArray, sampleRate: Int): ByteArray {
        val out = ByteBuffer.allocate(44 + pcm.size).order(ByteOrder.LITTLE_ENDIAN)
        out.put("RIFF".toByteArray())
        out.putInt(36 + pcm.size)
        out.put("WAVE".toByteArray())
        out.put("fmt ".toByteArray())
        out.putInt(16)          // PCM fmt chunk size
        out.putShort(1)         // PCM
        out.putShort(1)         // mono
        out.putInt(sampleRate)
        out.putInt(sampleRate * 2)
        out.putShort(2)         // block align
        out.putShort(16)        // bits
        out.put("data".toByteArray())
        out.putInt(pcm.size)
        out.put(pcm)
        return out.array()
    }
}
