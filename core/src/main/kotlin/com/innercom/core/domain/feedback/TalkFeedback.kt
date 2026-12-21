package com.innercom.core.domain.feedback

import com.innercom.core.domain.audio.IncomingTalk
import com.innercom.core.domain.audio.LocalAudioState
import com.innercom.core.domain.settings.FeedbackSettings
import com.innercom.core.domain.settings.FeedbackSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Local beeps and vibration around talks. Muting silences the beeps but keeps vibration. */
class TalkFeedback(
    private val settingsRepository: FeedbackSettingsRepository,
    private val localAudioState: LocalAudioState,
    private val output: FeedbackOutput,
) {

    suspend fun onOwnTalkStarting() {
        val settings = settingsRepository.observe().first()
        vibrateIfEnabled(settings)
        playIfAudible(FeedbackEvent.OWN_TALK_START, settings)
    }

    suspend fun onOwnTalkFinished() {
        val settings = settingsRepository.observe().first()
        vibrateIfEnabled(settings)
        playIfAudible(FeedbackEvent.OWN_TALK_END, settings)
    }

    /** Lets the user hear a volume or style change; plays even when muted, since it was asked for explicitly. */
    suspend fun preview(settings: FeedbackSettings) {
        if (settings.toneVolumePercent == 0) return
        output.playTone(ToneSynthesizer.synthesize(settings.toneStyle, FeedbackEvent.INCOMING_TALK_START), settings.toneVolume)
    }

    /** Runs until cancelled, beeping when an incoming talk starts and when it ends. */
    suspend fun signalIncomingTalks(activeTalk: Flow<IncomingTalk?>, wasInterrupted: () -> Boolean = { false }) {
        var previous: IncomingTalk? = null
        activeTalk.collect { talk ->
            if (previous == null && talk != null) play(FeedbackEvent.INCOMING_TALK_START)
            if (previous != null && talk == null && !wasCutShort(wasInterrupted)) play(FeedbackEvent.INCOMING_TALK_END)
            previous = talk
        }
    }

    /** A talk stopped by muting, our own transmission or a skip did not really end, so it gets no end beep. */
    private fun wasCutShort(wasInterrupted: () -> Boolean) =
        wasInterrupted() || localAudioState.muted.value || localAudioState.transmitting.value

    private suspend fun play(event: FeedbackEvent) {
        playIfAudible(event, settingsRepository.observe().first())
    }

    private suspend fun playIfAudible(event: FeedbackEvent, settings: FeedbackSettings) {
        if (localAudioState.muted.value || localAudioState.inCall.value || settings.toneVolumePercent == 0) return
        output.playTone(ToneSynthesizer.synthesize(settings.toneStyle, event), settings.toneVolume)
    }

    private fun vibrateIfEnabled(settings: FeedbackSettings) {
        if (settings.vibrationEnabled) output.vibrate()
    }
}