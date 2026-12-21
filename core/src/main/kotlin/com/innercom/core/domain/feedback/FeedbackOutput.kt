package com.innercom.core.domain.feedback

enum class FeedbackEvent {
    /** Played before the microphone opens, so the beep is not transmitted. */
    OWN_TALK_START,

    /** Played after the microphone closes. */
    OWN_TALK_END,
    INCOMING_TALK_START,
    INCOMING_TALK_END,
}

/** Platform output for local cues. */
interface FeedbackOutput {

    /** Suspends until the tone has been played. [volume] is 0..1. */
    suspend fun playTone(pcm: ShortArray, volume: Float)

    fun vibrate()
}