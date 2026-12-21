package com.innercom.core.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeedbackSettingsTest {

    @Test
    fun `volume is accepted at both ends of the range`() {
        assertEquals(0f, FeedbackSettings(toneVolumePercent = 0).toneVolume)
        assertEquals(1f, FeedbackSettings(toneVolumePercent = 100).toneVolume)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative volume is rejected`() {
        FeedbackSettings(toneVolumePercent = -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `volume above 100 is rejected`() {
        FeedbackSettings(toneVolumePercent = 101)
    }

    @Test
    fun `tone styles are found by their persisted id`() {
        ToneStyle.entries.forEach { assertEquals(it, ToneStyle.fromId(it.id)) }
        assertNull(ToneStyle.fromId("unknown"))
    }
}