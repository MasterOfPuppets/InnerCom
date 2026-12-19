package com.innercom.data.codec

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innercom.core.domain.audio.AudioCodecException
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.protocol.AudioFormat
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

@RunWith(AndroidJUnit4::class)
class OpusCodecTest {

    private val factory = OpusCodecFactory()
    private val encoder = factory.createEncoder(AudioSettings())
    private val decoder = factory.createDecoder()

    @After
    fun tearDown() {
        encoder.close()
        decoder.close()
    }

    @Test
    fun linkedLibraryIsOpus16() {
        assertTrue(OpusNative.version(), OpusNative.version().contains("1.6"))
    }

    @Test
    fun encodedFrameFitsProtocolLimits() {
        val frame = encoder.encode(tone(frameIndex = 0))

        assertTrue(frame.isNotEmpty())
        assertTrue(frame.size <= AudioFormat.MAX_OPUS_FRAME_BYTES)
    }

    @Test
    fun roundTripPreservesSignalEnergy() {
        val frames = (0 until FRAMES).map { tone(it) }
        val decoded = frames.map { decoder.decode(encoder.encode(it)) }

        decoded.forEach { assertEquals(AudioFormat.SAMPLES_PER_FRAME, it.size) }
        val originalRms = rms(frames.drop(WARM_UP_FRAMES))
        val decodedRms = rms(decoded.drop(WARM_UP_FRAMES))
        assertTrue("rms $decodedRms vs $originalRms", decodedRms in originalRms * 0.5..originalRms * 1.5)
    }

    @Test
    fun concealmentProducesAFullFrame() {
        decoder.decode(encoder.encode(tone(0)))

        assertEquals(AudioFormat.SAMPLES_PER_FRAME, decoder.conceal().size)
    }

    @Test
    fun recoveryUsesForwardErrorCorrection() {
        repeat(WARM_UP_FRAMES) { decoder.decode(encoder.encode(tone(it))) }
        encoder.encode(tone(WARM_UP_FRAMES))
        val next = encoder.encode(tone(WARM_UP_FRAMES + 1))

        assertEquals(AudioFormat.SAMPLES_PER_FRAME, decoder.recover(next).size)
    }

    @Test(expected = AudioCodecException::class)
    fun corruptFrameIsReportedAsCodecError() {
        decoder.decode(ByteArray(3) { 0xFF.toByte() })
    }

    @Test(expected = IllegalArgumentException::class)
    fun wrongFrameSizeIsRejected() {
        encoder.encode(ShortArray(100))
    }

    @Test
    fun closeIsIdempotent() {
        encoder.close()
        encoder.close()
        decoder.close()
        decoder.close()
    }

    @Test(expected = IllegalStateException::class)
    fun useAfterCloseFails() {
        encoder.close()
        encoder.encode(tone(0))
    }

    private fun tone(frameIndex: Int): ShortArray {
        val offset = frameIndex * AudioFormat.SAMPLES_PER_FRAME
        return ShortArray(AudioFormat.SAMPLES_PER_FRAME) { i ->
            val t = (offset + i).toDouble() / AudioFormat.SAMPLE_RATE_HZ
            (sin(2 * PI * TONE_HZ * t) * AMPLITUDE).toInt().toShort()
        }
    }

    private fun rms(frames: List<ShortArray>): Double {
        val samples = frames.flatMap { it.asList() }
        return sqrt(samples.sumOf { it.toDouble() * it } / samples.size)
    }

    private companion object {
        const val FRAMES = 50
        const val WARM_UP_FRAMES = 5
        const val TONE_HZ = 440.0
        const val AMPLITUDE = 8_000.0
    }
}
