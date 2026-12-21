package com.innercom.core.domain.feedback

import com.innercom.core.domain.settings.ToneStyle
import com.innercom.core.protocol.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ToneSynthesizerTest {

    @Test
    fun `every event of every style produces a short audible tone`() {
        ToneStyle.entries.forEach { style ->
            FeedbackEvent.entries.forEach { event ->
                val pcm = ToneSynthesizer.synthesize(style, event)
                val millis = pcm.size * 1000 / AudioFormat.SAMPLE_RATE_HZ
                assertTrue("$style $event lasts $millis ms", millis in 50..300)
                assertTrue("$style $event is silent", pcm.any { abs(it.toInt()) > 1000 })
            }
        }
    }

    @Test
    fun `tones fade in and out to avoid clicks`() {
        val pcm = ToneSynthesizer.synthesize(ToneStyle.CLASSIC, FeedbackEvent.OWN_TALK_START)

        assertEquals(0, pcm.first().toInt())
        assertTrue(abs(pcm.last().toInt()) < 100)
    }

    @Test
    fun `start and end of own talk sound different`() {
        val start = ToneSynthesizer.synthesize(ToneStyle.CLASSIC, FeedbackEvent.OWN_TALK_START)
        val end = ToneSynthesizer.synthesize(ToneStyle.CLASSIC, FeedbackEvent.OWN_TALK_END)

        assertNotEquals(start.toList(), end.toList())
    }
}