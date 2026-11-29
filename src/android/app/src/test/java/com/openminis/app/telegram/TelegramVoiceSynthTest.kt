package com.openminis.app.telegram

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The pure parts of the voice-reply encoder: the text trim, the WAV parse,
 * and the resampler. The codec path (MediaCodec/MediaMuxer) runs on-device
 * only.
 */
class TelegramVoiceSynthTest {

    /** Builds a minimal 16-bit PCM WAV around [samples]. */
    private fun wav(samples: ShortArray, rate: Int = 22050, channels: Int = 1, bits: Int = 16): ByteArray {
        val data = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { data.putShort(it) }
        val dataBytes = data.array()
        val out = ByteBuffer.allocate(44 + dataBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(0x46464952) // "RIFF"
        out.putInt(36 + dataBytes.size)
        out.putInt(0x45564157) // "WAVE"
        out.putInt(0x20746d66) // "fmt "
        out.putInt(16)
        out.putShort(1) // PCM
        out.putShort(channels.toShort())
        out.putInt(rate)
        out.putInt(rate * channels * bits / 8)
        out.putShort((channels * bits / 8).toShort())
        out.putShort(bits.toShort())
        out.putInt(0x61746164) // "data"
        out.putInt(dataBytes.size)
        out.put(dataBytes)
        return out.array()
    }

    @Test
    fun `voiceText returns null on blanks and the text itself when short`() {
        assertNull(TelegramVoiceSynth.voiceText(""))
        assertNull(TelegramVoiceSynth.voiceText("   \n "))
        assertEquals("hello back", TelegramVoiceSynth.voiceText("  hello back  "))
    }

    @Test
    fun `voiceText cuts a long reply at the last sentence boundary`() {
        val long = "a".repeat(800) + ". " + "b".repeat(800)
        val cut = TelegramVoiceSynth.voiceText(long)!!
        assertTrue(cut.length <= TelegramVoiceSynth.MAX_VOICE_CHARS)
        assertTrue("kept the full first sentence", cut.endsWith("."))
        assertEquals(801, cut.length)
    }

    @Test
    fun `voiceText without a boundary past the midpoint cuts at the cap`() {
        val cut = TelegramVoiceSynth.voiceText("a".repeat(3_000))!!
        assertEquals(TelegramVoiceSynth.MAX_VOICE_CHARS, cut.length)
    }

    @Test
    fun `wavToPcm reads a 16-bit mono PCM wav`() {
        val samples = shortArrayOf(0, 100, -100, 32767, -32768)
        val pcm = TelegramVoiceSynth.wavToPcm(wav(samples, rate = 22050))!!
        assertEquals(22050, pcm.sampleRate)
        val back = ByteBuffer.wrap(pcm.samples).order(ByteOrder.LITTLE_ENDIAN)
        assertArrayEquals(samples, ShortArray(samples.size) { back.short })
    }

    @Test
    fun `wavToPcm rejects what it cannot play back`() {
        assertNull("truncated", TelegramVoiceSynth.wavToPcm(ByteArray(20)))
        assertNull("not RIFF", TelegramVoiceSynth.wavToPcm("not a wav at all, but long enough to pass the size check!!".toByteArray()))
        assertNull("stereo", TelegramVoiceSynth.wavToPcm(wav(shortArrayOf(1, 2), channels = 2)))
        assertNull("8-bit", TelegramVoiceSynth.wavToPcm(wav(shortArrayOf(1, 2), bits = 8)))
    }

    @Test
    fun `resample keeps the endpoints and the rate ratio`() {
        val pcm = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .apply { shortArrayOf(1000, 2000, 3000, 4000).forEach { putShort(it) } }
            .array()
        val up = TelegramVoiceSynth.resample(pcm, 4, 8)
        assertEquals("double the rate doubles the samples", 8, up.size / 2)
        val s = ByteBuffer.wrap(up).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(1000, s.short.toInt()) // first sample preserved
        val same = TelegramVoiceSynth.resample(pcm, 4, 4)
        assertArrayEquals(pcm, same)
    }
}
