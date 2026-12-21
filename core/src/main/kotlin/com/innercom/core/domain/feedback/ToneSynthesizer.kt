package com.innercom.core.domain.feedback

import com.innercom.core.domain.settings.ToneStyle
import com.innercom.core.protocol.AudioFormat
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** One tone of a beep; a frequency of 0 is a pause. */
internal data class ToneSegment(val frequencyHz: Int, val durationMillis: Int)

/** Generates beeps as PCM so every platform sounds the same without bundled audio files. */
object ToneSynthesizer {

    private const val AMPLITUDE = 0.6 * Short.MAX_VALUE

    /** Short fades avoid the click of a sine wave starting or stopping abruptly. */
    private const val FADE_MILLIS = 5

    fun synthesize(style: ToneStyle, event: FeedbackEvent): ShortArray =
        render(segmentsOf(style, event))

    private fun segmentsOf(style: ToneStyle, event: FeedbackEvent): List<ToneSegment> = when (style) {
        ToneStyle.CLASSIC -> classic(event)
    }

    private fun classic(event: FeedbackEvent): List<ToneSegment> = when (event) {
        FeedbackEvent.OWN_TALK_START -> listOf(ToneSegment(880, 60), ToneSegment(1320, 60))
        FeedbackEvent.OWN_TALK_END -> listOf(ToneSegment(1320, 60), ToneSegment(880, 60))
        FeedbackEvent.INCOMING_TALK_START -> listOf(ToneSegment(1047, 80))
        FeedbackEvent.INCOMING_TALK_END -> listOf(ToneSegment(1047, 60), ToneSegment(0, 30), ToneSegment(784, 90))
    }

    private fun render(segments: List<ToneSegment>): ShortArray =
        segments.map(::renderSegment).reduce(ShortArray::plus)

    private fun renderSegment(segment: ToneSegment): ShortArray {
        val sampleCount = samplesFor(segment.durationMillis)
        if (segment.frequencyHz == 0) return ShortArray(sampleCount)
        val fadeSamples = samplesFor(FADE_MILLIS)
        return ShortArray(sampleCount) { index ->
            val phase = 2 * PI * segment.frequencyHz * index / AudioFormat.SAMPLE_RATE_HZ
            (sin(phase) * AMPLITUDE * envelope(index, sampleCount, fadeSamples)).toInt().toShort()
        }
    }

    private fun envelope(index: Int, sampleCount: Int, fadeSamples: Int): Double {
        val distanceToEdge = min(index, sampleCount - 1 - index)
        return if (distanceToEdge >= fadeSamples) 1.0 else distanceToEdge.toDouble() / fadeSamples
    }

    private fun samplesFor(millis: Int) = AudioFormat.SAMPLE_RATE_HZ / 1000 * millis
}