package com.innercom.core.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioSettingsTest {

    @Test
    fun `defaults are voice friendly`() {
        assertEquals(24_000, AudioSettings().bitrateBps)
        assertEquals(10, AudioSettings().expectedPacketLossPercent)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects bitrate below opus minimum`() {
        AudioSettings(bitrateBps = 1_000)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects loss percent above 100`() {
        AudioSettings(expectedPacketLossPercent = 101)
    }
}
