package com.innercom.core.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioSettingsTest {

    @Test
    fun `defaults are voice friendly`() {
        val settings = AudioSettings()

        assertEquals(24_000, settings.bitrateBps)
        assertEquals(10, settings.expectedPacketLossPercent)
        assertEquals(60, settings.playoutDelayMillis)
        assertEquals(3, settings.playoutDelayFrames)
    }

    @Test
    fun `playout delay rounds up to whole frames`() {
        assertEquals(2, AudioSettings(playoutDelayMillis = 30).playoutDelayFrames)
        assertEquals(0, AudioSettings(playoutDelayMillis = 0).playoutDelayFrames)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects bitrate below opus minimum`() {
        AudioSettings(bitrateBps = 1_000)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects loss percent above 100`() {
        AudioSettings(expectedPacketLossPercent = 101)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects stream timeout shorter than playout delay`() {
        AudioSettings(playoutDelayMillis = 200, streamTimeoutMillis = 100)
    }
}
