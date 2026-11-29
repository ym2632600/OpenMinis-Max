package com.openminis.app.telegram

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Turns the reply's spoken form (a WAV rendered by the system TTS engine)
 * into something Telegram shows as a voice note.
 *
 * The owner-facing format is Ogg/Opus, because sendVoice draws the round
 * voice-note player only for that. Android's MediaCodec encodes Opus and
 * MediaMuxer writes Ogg only from API 29, so older phones fall back to AAC
 * in M4A sent as a regular audio attachment - same spoken reply, plainer
 * bubble. A phone with no Opus encoder at any level takes the same fallback.
 *
 * The WAV parse, the text trim and the resampler are pure JVM for unit
 * tests; only the codec path runs on-device.
 */
object TelegramVoiceSynth {

    /** PCM16 mono payload + its rate, lifted out of a WAV wrapper. */
    data class Pcm(val samples: ByteArray, val sampleRate: Int)

    /**
     * The most text one voice note carries. Longer replies stay readable in
     * their text bubbles; the voice note speaks the opening instead of
     * rambling for minutes.
     */
    const val MAX_VOICE_CHARS = 1_200

    private const val OPUS_SAMPLE_RATE = 48_000
    private const val TIMEOUT_US = 10_000L

    /**
     * Trims [text] to what is worth speaking: at most [MAX_VOICE_CHARS] cut
     * at the last sentence boundary when one is past the midpoint. Null when
     * there is nothing to say.
     */
    fun voiceText(text: String, max: Int = MAX_VOICE_CHARS): String? {
        val t = text.trim()
        if (t.isEmpty()) return null
        if (t.length <= max) return t
        val cut = t.substring(0, max)
        val end = cut.indexOfLast { it == '.' || it == '!' || it == '?' || it == '؟' || it == '。' }
        return (if (end > max / 2) cut.substring(0, end + 1) else cut).trim().ifEmpty { null }
    }

    /** WAV bytes -> PCM, or null unless this is a 16-bit mono PCM WAV. */
    fun wavToPcm(wav: ByteArray): Pcm? {
        if (wav.size < 44) return null
        val b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        if (b.int != 0x46464952) return null // "RIFF"
        b.int // total size
        if (b.int != 0x45564157) return null // "WAVE"
        var format = -1
        var channels = -1
        var rate = -1
        var bits = -1
        while (b.remaining() >= 8) {
            val id = b.int
            val size = b.int
            if (size < 0 || size > b.remaining()) return null
            when (id) {
                0x20746d66 -> { // "fmt "
                    if (size < 16) return null
                    format = b.short.toInt() and 0xffff
                    channels = b.short.toInt() and 0xffff
                    rate = b.int
                    b.int // byte rate
                    b.short // block align
                    bits = b.short.toInt() and 0xffff
                    if (size > 16) b.position(b.position() + size - 16)
                }
                0x61746164 -> { // "data"
                    if (format != 1 || channels != 1 || bits != 16 || rate <= 0) return null
                    val out = ByteArray(size)
                    b.get(out)
                    return Pcm(out, rate)
                }
                else -> b.position(b.position() + size + (size and 1))
            }
        }
        return null
    }

    /** PCM -> Ogg/Opus for sendVoice, or null below API 29 / with no Opus encoder. */
    fun pcmToOggOpus(pcm: Pcm): ByteArray? {
        if (Build.VERSION.SDK_INT < 29) return null
        // The platform Opus encoder only accepts 48 kHz input.
        val at48 = Pcm(resample(pcm.samples, pcm.sampleRate, OPUS_SAMPLE_RATE), OPUS_SAMPLE_RATE)
        return encode(at48, MediaFormat.MIMETYPE_AUDIO_OPUS, MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG, ".ogg", 24_000)
    }

    /** PCM -> AAC in M4A for the sendAudio fallback, or null when encoding fails. */
    fun pcmToM4a(pcm: Pcm): ByteArray? =
        encode(pcm, MediaFormat.MIMETYPE_AUDIO_AAC, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4, ".m4a", 64_000)

    /**
     * Linear-interpolation resample of PCM16 mono - the same approach the
     * voice-note decoder uses in reverse. Plenty for speech.
     */
    fun resample(pcm: ByteArray, fromRate: Int, toRate: Int): ByteArray {
        if (fromRate == toRate || fromRate <= 0) return pcm
        val inCount = pcm.size / 2
        if (inCount == 0) return pcm
        val outCount = (inCount.toLong() * toRate / fromRate).toInt().coerceAtLeast(1)
        val inBuf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        val out = ByteBuffer.allocate(outCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until outCount) {
            val pos = i.toDouble() * fromRate / toRate
            val i0 = pos.toInt().coerceAtMost(inCount - 1)
            val i1 = (i0 + 1).coerceAtMost(inCount - 1)
            val frac = pos - i0
            val s0 = inBuf.getShort(i0 * 2).toInt()
            val s1 = inBuf.getShort(i1 * 2).toInt()
            out.putShort((s0 + ((s1 - s0) * frac).toInt()).toShort())
        }
        return out.array()
    }

    /** One MediaCodec encode into a muxed container file, read back as bytes. */
    private fun encode(pcm: Pcm, mime: String, muxerFormat: Int, extension: String, bitRate: Int): ByteArray? =
        runCatching {
            val format = MediaFormat.createAudioFormat(mime, pcm.sampleRate, 1).apply {
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                if (mime == MediaFormat.MIMETYPE_AUDIO_AAC) {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                }
            }
            if (MediaCodecList(MediaCodecList.REGULAR_CODECS).findEncoderForFormat(format) == null) return null
            val codec = MediaCodec.createEncoderByType(mime)
            val tmp = File.createTempFile("tgvoiceout", extension)
            var muxer: MediaMuxer? = null
            try {
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                codec.start()
                muxer = MediaMuxer(tmp.absolutePath, muxerFormat)
                pump(codec, muxer, pcm)
                tmp.readBytes()
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
                runCatching { muxer?.release() }
                tmp.delete()
            }
        }.getOrNull()

    /** Feeds the PCM through the encoder and drains the muxer, then stops it. */
    private fun pump(codec: MediaCodec, muxer: MediaMuxer, pcm: Pcm) {
        val info = MediaCodec.BufferInfo()
        var track = -1
        var muxerStarted = false
        var inOff = 0
        var inputDone = false
        var framesDone = 0L
        // Stall guard: a healthy encoder always makes progress; never hang the bridge.
        var idleRounds = 0
        while (true) {
            var progressed = false
            if (!inputDone) {
                val idx = codec.dequeueInputBuffer(TIMEOUT_US)
                if (idx >= 0) {
                    progressed = true
                    val buf = codec.getInputBuffer(idx)!!
                    val n = minOf(buf.remaining(), pcm.samples.size - inOff)
                    if (n > 0) {
                        buf.put(pcm.samples, inOff, n)
                        inOff += n
                    }
                    val pts = framesDone * 1_000_000L / pcm.sampleRate
                    framesDone += n / 2
                    val done = inOff >= pcm.samples.size
                    codec.queueInputBuffer(idx, 0, n, pts, if (done) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                    inputDone = done
                }
            }
            val out = codec.dequeueOutputBuffer(info, TIMEOUT_US)
            when {
                out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    progressed = true
                    track = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxerStarted = true
                }
                out >= 0 -> {
                    progressed = true
                    if (info.size > 0 && muxerStarted) {
                        val buf = codec.getOutputBuffer(out)!!
                        muxer.writeSampleData(track, buf, info)
                    }
                    codec.releaseOutputBuffer(out, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        muxer.stop()
                        return
                    }
                }
            }
            idleRounds = if (progressed) 0 else idleRounds + 1
            if (idleRounds > 2_000) throw IllegalStateException("audio encoder stalled")
        }
    }
}
