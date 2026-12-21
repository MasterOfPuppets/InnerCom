package com.innercom.core.domain.session

import com.innercom.core.domain.audio.AudioInterruptions
import com.innercom.core.domain.audio.LocalAudioState
import com.innercom.core.domain.audio.SkipIncomingTalkUseCase
import com.innercom.core.logging.Logger
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Gives way to calls and to other apps that take the audio: talks stop, and calls also pause listening. */
class HandleAudioInterruptionsUseCase(
    private val interruptions: AudioInterruptions,
    private val localAudioState: LocalAudioState,
    private val talkController: TalkController,
    private val skipIncomingTalk: SkipIncomingTalkUseCase,
    private val logger: Logger,
) {
    suspend operator fun invoke() = coroutineScope {
        launch { interruptions.callActive.collect(::onCallActiveChanged) }
        launch { interruptions.focusLosses.collect { onFocusLost() } }
    }

    private fun onCallActiveChanged(active: Boolean) {
        logger.info(TAG, if (active) "Call started, pausing" else "Call ended, resuming")
        localAudioState.setInCall(active)
        if (active) talkController.stopTalking()
    }

    private fun onFocusLost() {
        logger.info(TAG, "Audio focus lost, stopping talks")
        talkController.stopTalking()
        skipIncomingTalk()
    }

    private companion object {
        const val TAG = "Interruptions"
    }
}