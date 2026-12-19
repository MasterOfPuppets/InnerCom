package com.innercom.presentation.talk

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.innercom.core.domain.audio.AudioCodecException
import com.innercom.core.domain.audio.AudioDeviceException
import com.innercom.core.domain.audio.ObserveActiveSpeakerUseCase
import com.innercom.core.domain.audio.RunAudioReceiverUseCase
import com.innercom.core.domain.audio.TalkTarget
import com.innercom.core.domain.audio.TransmitAudioUseCase
import com.innercom.core.domain.discovery.ObservePeersUseCase
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.Peer
import com.innercom.core.logging.Logger
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TalkError {
    MICROPHONE_PERMISSION_DENIED,
    MICROPHONE_UNAVAILABLE,
}

data class TalkUiState(
    val isTransmitting: Boolean = false,
    val isReceiving: Boolean = false,
    val activeSpeakerName: String? = null,
    val error: TalkError? = null,
)

class TalkViewModel(
    private val transmitAudio: TransmitAudioUseCase,
    private val runAudioReceiver: RunAudioReceiverUseCase,
    private val observeActiveSpeaker: ObserveActiveSpeakerUseCase,
    private val observePeers: ObservePeersUseCase,
    private val logger: Logger,
) : ViewModel() {

    private val mutableState = MutableStateFlow(TalkUiState())
    val state: StateFlow<TalkUiState> = mutableState.asStateFlow()

    private var transmission: Job? = null

    init {
        viewModelScope.launch { runAudioReceiver() }
        viewModelScope.launch { collectActiveSpeaker() }
    }

    fun onTalkPressed() {
        if (transmission?.isActive == true) return
        mutableState.update { it.copy(isTransmitting = true, error = null) }
        transmission = viewModelScope.launch { transmit() }
    }

    fun onTalkReleased() {
        transmission?.cancel()
    }

    fun onMicrophonePermissionDenied() {
        mutableState.update { it.copy(error = TalkError.MICROPHONE_PERMISSION_DENIED) }
    }

    private suspend fun transmit() {
        try {
            transmitAudio(TalkTarget.Everyone)
        } catch (error: AudioDeviceException) {
            onTransmissionFailed(error)
        } catch (error: AudioCodecException) {
            onTransmissionFailed(error)
        } finally {
            mutableState.update { it.copy(isTransmitting = false) }
        }
    }

    private fun onTransmissionFailed(error: RuntimeException) {
        logger.error(TAG, "Transmission failed", error)
        mutableState.update { it.copy(error = TalkError.MICROPHONE_UNAVAILABLE) }
    }

    private suspend fun collectActiveSpeaker() {
        combine(observeActiveSpeaker(), observePeers(), ::nameOf).collect { (receiving, name) ->
            mutableState.update { it.copy(isReceiving = receiving, activeSpeakerName = name) }
        }
    }

    private fun nameOf(speaker: DeviceId?, peers: List<Peer>): Pair<Boolean, String?> =
        (speaker != null) to peers.firstOrNull { it.id == speaker }?.name

    private companion object {
        const val TAG = "Talk"
    }
}
