package com.innercom.presentation.talk

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.innercom.core.domain.audio.ApplyAudioOutputUseCase
import com.innercom.core.domain.audio.AudioCodecException
import com.innercom.core.domain.audio.AudioOutput
import com.innercom.core.domain.audio.ObserveAudioOutputUseCase
import com.innercom.core.domain.audio.SelectAudioOutputUseCase
import com.innercom.core.domain.audio.AudioDeviceException
import com.innercom.core.domain.audio.IncomingTalk
import com.innercom.core.domain.audio.ObserveActiveTalkUseCase
import com.innercom.core.domain.audio.ObserveMutedUseCase
import com.innercom.core.domain.audio.RunAudioReceiverUseCase
import com.innercom.core.domain.audio.RunIncomingTalkCuesUseCase
import com.innercom.core.domain.audio.SetMutedUseCase
import com.innercom.core.domain.audio.TalkTarget
import com.innercom.core.domain.audio.TalkTargetSelector
import com.innercom.core.domain.audio.TransmitAudioUseCase
import com.innercom.core.domain.discovery.ObservePeersUseCase
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.Peer
import com.innercom.core.logging.Logger
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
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
) {
    /** Half-duplex: nobody may start talking over a transmission being received. */
    val isChannelBusy: Boolean
        get() = incoming != null

    val canTalkToTarget: Boolean
        get() = !isChannelBusy && target != null && !target.muted

    val canTalkToEveryone: Boolean
        get() = !isChannelBusy && hasPeers
}

class TalkViewModel(
    private val transmitAudio: TransmitAudioUseCase,
    private val runAudioReceiver: RunAudioReceiverUseCase,
    private val runIncomingTalkCues: RunIncomingTalkCuesUseCase,
    private val observeActiveTalk: ObserveActiveTalkUseCase,
    private val observePeers: ObservePeersUseCase,
    private val observeMuted: ObserveMutedUseCase,
    private val setMuted: SetMutedUseCase,
    private val targetSelector: TalkTargetSelector,
    private val observeAudioOutput: ObserveAudioOutputUseCase,
    private val selectAudioOutput: SelectAudioOutputUseCase,
    private val applyAudioOutput: ApplyAudioOutputUseCase,
    private val logger: Logger,
) : ViewModel() {

    private val mutableState = MutableStateFlow(TalkUiState())
    val state: StateFlow<TalkUiState> = mutableState.asStateFlow()

    private var transmission: Job? = null

    init {
        viewModelScope.launch { runAudioReceiver() }
        viewModelScope.launch { runIncomingTalkCues() }
        viewModelScope.launch { collectTargetAndPeers() }
        viewModelScope.launch { collectActiveTalk() }
        viewModelScope.launch { collectMuted() }
        viewModelScope.launch { applyAudioOutput() }
        viewModelScope.launch { observeAudioOutput().collect { output -> mutableState.update { it.copy(output = output) } } }
    }

    fun onPeerClick(peerId: DeviceId) {
        targetSelector.toggle(peerId)
    }

    /** Returns whether a transmission started, so the UI knows whether a release must stop it. */
    fun onTalkPressed(): Boolean {
        val target = state.value.target
        if (!state.value.canTalkToTarget || target == null || isTransmitting()) return false
        startTransmission(TalkTarget.Direct(target.id), toEveryone = false)
        return true
    }

    /** Switches a running direct talk to everyone, or starts one. Returns whether it is now talking to everyone. */
    fun onTalkToEveryone(): Boolean {
        if (state.value.isTalkingToEveryone) return true
        if (!isTransmitting() && !state.value.canTalkToEveryone) return false
        startTransmission(TalkTarget.Everyone, toEveryone = true)
        return true
    }

    fun onTalkReleased() {
        transmission?.cancel()
    }

    fun onMuteToggle() {
        setMuted(!state.value.isMuted)
    }

    fun onOutputToggle() {
        val next = state.value.output.toggled()
        viewModelScope.launch { selectAudioOutput(next) }
    }

    fun onMicrophonePermissionDenied() {
        mutableState.update { it.copy(error = TalkError.MICROPHONE_PERMISSION_DENIED) }
    }

    private fun isTransmitting() = transmission?.isActive == true

    /**
     * The previous talk must end first so its TALK_END and microphone release never overlap the new one.
     * Started lazily so [transmission] already points to the new job when the old one completes.
     */
    private fun startTransmission(target: TalkTarget, toEveryone: Boolean) {
        val previous = transmission
        mutableState.update { it.copy(isTransmitting = true, isTalkingToEveryone = toEveryone, error = null) }
        val next = viewModelScope.launch(start = CoroutineStart.LAZY) {
            previous?.cancelAndJoin()
            transmit(target)
        }
        transmission = next
        next.start()
    }

    private suspend fun transmit(target: TalkTarget) {
        try {
            transmitAudio(target)
        } catch (error: AudioDeviceException) {
            onTransmissionFailed(error)
        } catch (error: AudioCodecException) {
            onTransmissionFailed(error)
        } finally {
            if (isLatestTransmission()) {
                mutableState.update { it.copy(isTransmitting = false, isTalkingToEveryone = false) }
            }
        }
    }

    /** A talk replaced by a switch to everyone must not clear the state of its successor. */
    private suspend fun isLatestTransmission() = transmission === currentCoroutineContext()[Job]

    private fun onTransmissionFailed(error: RuntimeException) {
        logger.error(TAG, "Transmission failed", error)
        mutableState.update { it.copy(error = TalkError.MICROPHONE_UNAVAILABLE) }
    }

    private suspend fun collectTargetAndPeers() {
        combine(observePeers(), targetSelector.selectedId) { peers, _ -> peers }.collect { peers ->
            targetSelector.onPeersChanged(peers)
            val target = targetSelector.resolve(peers)?.let { TargetUi(it.id, it.name, it.muted) }
            mutableState.update { it.copy(target = target, hasPeers = peers.any(Peer::canBeTalkedTo)) }
        }
    }

    private suspend fun collectActiveTalk() {
        combine(observeActiveTalk(), observePeers(), ::Pair).collect { (talk, peers) ->
            if (talk?.isDirect == true) targetSelector.onDirectTalkReceived(talk.speakerId)
            mutableState.update { it.copy(incoming = toIncomingUi(talk, peers)) }
        }
    }

    private fun toIncomingUi(talk: IncomingTalk?, peers: List<Peer>): IncomingTalkUi? {
        talk ?: return null
        return IncomingTalkUi(peers.firstOrNull { it.id == talk.speakerId }?.name, talk.isDirect)
    }

    private suspend fun collectMuted() {
        observeMuted().collect { muted -> mutableState.update { it.copy(isMuted = muted) } }
    }

    private companion object {
        const val TAG = "Talk"
    }
}
