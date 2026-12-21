package com.innercom.presentation.talk

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.innercom.core.domain.audio.AudioOutput
import com.innercom.core.domain.audio.ObserveAudioOutputUseCase
import com.innercom.core.domain.audio.ObserveMutedUseCase
import com.innercom.core.domain.audio.SelectAudioOutputUseCase
import com.innercom.core.domain.audio.SetMutedUseCase
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.session.TalkController
import com.innercom.core.domain.session.TalkFailure
import com.innercom.core.domain.session.TalkState
import com.innercom.service.MicrophonePermissionListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TalkError {
    MICROPHONE_PERMISSION_DENIED,
    MICROPHONE_UNAVAILABLE,
}

data class TargetUi(
    val id: DeviceId,
    val name: String,
    val muted: Boolean,
)

data class IncomingTalkUi(
    val speakerName: String?,
    val isDirect: Boolean,
)

data class TalkUiState(
    val isTransmitting: Boolean = false,
    val isTalkingToEveryone: Boolean = false,
    val target: TargetUi? = null,
    val hasPeers: Boolean = false,
    val incoming: IncomingTalkUi? = null,
    val isMuted: Boolean = false,
    val output: AudioOutput = AudioOutput.DEFAULT,
    val error: TalkError? = null,
    val canTalkToTarget: Boolean = false,
    val canTalkToEveryone: Boolean = false,
    val isInCall: Boolean = false,
) {
    val isChannelBusy: Boolean
        get() = incoming != null
}

class TalkViewModel(
    private val talkController: TalkController,
    observeMuted: ObserveMutedUseCase,
    private val setMuted: SetMutedUseCase,
    observeAudioOutput: ObserveAudioOutputUseCase,
    private val selectAudioOutput: SelectAudioOutputUseCase,
    private val microphonePermissionListener: MicrophonePermissionListener,
) : ViewModel() {

    private val permissionDenied = MutableStateFlow(false)

    val state: StateFlow<TalkUiState> = combine(
        talkController.state,
        observeMuted(),
        observeAudioOutput(),
        permissionDenied,
        ::toUiState,
    ).stateIn(viewModelScope, SharingStarted.Eagerly, TalkUiState())

    fun onPeerClick(peerId: DeviceId) {
        talkController.toggleTarget(peerId)
    }

    /** Returns whether a transmission started, so the UI knows whether a release must stop it. */
    fun onTalkPressed(): Boolean {
        permissionDenied.value = false
        return talkController.talkToTarget()
    }

    fun onTalkToEveryone(): Boolean {
        permissionDenied.value = false
        return talkController.talkToEveryone()
    }

    fun onTalkReleased() {
        talkController.stopTalking()
    }

    fun onMuteToggle() {
        setMuted(!state.value.isMuted)
    }

    fun onOutputToggle() {
        val next = state.value.output.toggled()
        viewModelScope.launch { selectAudioOutput(next) }
    }

    fun onMicrophonePermissionDenied() {
        permissionDenied.value = true
    }

    fun onMicrophonePermissionGranted() {
        microphonePermissionListener.onMicrophonePermissionGranted()
    }

    private fun toUiState(talk: TalkState, muted: Boolean, output: AudioOutput, denied: Boolean) = TalkUiState(
        isTransmitting = talk.isTransmitting,
        isTalkingToEveryone = talk.isTalkingToEveryone,
        target = talk.target?.let { TargetUi(it.id, it.name, it.muted) },
        hasPeers = talk.hasPeers,
        incoming = talk.incoming?.let { IncomingTalkUi(talk.incomingSpeakerName, it.isDirect) },
        isMuted = muted,
        output = output,
        error = errorOf(talk, denied),
        canTalkToTarget = talk.canTalkToTarget,
        canTalkToEveryone = talk.canTalkToEveryone,
        isInCall = talk.inCall,
    )

    private fun errorOf(talk: TalkState, denied: Boolean): TalkError? = when {
        denied -> TalkError.MICROPHONE_PERMISSION_DENIED
        talk.failure == TalkFailure.MICROPHONE_UNAVAILABLE -> TalkError.MICROPHONE_UNAVAILABLE
        else -> null
    }
}