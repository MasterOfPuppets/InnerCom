package com.innercom.core.domain.session

import com.innercom.core.domain.audio.AudioCodecException
import com.innercom.core.domain.audio.AudioDeviceException
import com.innercom.core.domain.audio.IncomingTalk
import com.innercom.core.domain.audio.LocalAudioState
import com.innercom.core.domain.audio.ObserveActiveTalkUseCase
import com.innercom.core.domain.audio.TalkTarget
import com.innercom.core.domain.audio.TalkTargetSelector
import com.innercom.core.domain.audio.TransmitAudioUseCase
import com.innercom.core.domain.discovery.ObservePeersUseCase
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.Peer
import com.innercom.core.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TalkFailure {
    MICROPHONE_UNAVAILABLE,
}

/** Everything the screen and the notification need to show and decide about talking. */
data class TalkState(
    val target: Peer? = null,
    val hasPeers: Boolean = false,
    val incoming: IncomingTalk? = null,
    val incomingSpeakerName: String? = null,
    val isTransmitting: Boolean = false,
    val isTalkingToEveryone: Boolean = false,
    val failure: TalkFailure? = null,
    val inCall: Boolean = false,
) {
    /** Half-duplex: nobody may start talking over a transmission being received. */
    val isChannelBusy: Boolean
        get() = incoming != null

    val canTalkToTarget: Boolean
        get() = canTalk && target != null && !target.muted

    val canTalkToEveryone: Boolean
        get() = canTalk && hasPeers

    private val canTalk: Boolean
        get() = !isChannelBusy && !inCall
}

/**
 * Owns the current transmission so the screen and the notification drive the same talk. Commands are
 * expected on the [scope]'s single (main) thread.
 */
class TalkController(
    private val scope: CoroutineScope,
    private val transmitAudio: TransmitAudioUseCase,
    private val observePeers: ObservePeersUseCase,
    private val observeActiveTalk: ObserveActiveTalkUseCase,
    private val targetSelector: TalkTargetSelector,
    private val localAudioState: LocalAudioState,
    private val logger: Logger,
) {

    private val mutableState = MutableStateFlow(TalkState())
    val state: StateFlow<TalkState> = mutableState.asStateFlow()

    private var transmission: Job? = null

    /** Keeps target, peers and incoming talk up to date; runs until cancelled. */
    suspend fun run() {
        combine(observePeers(), targetSelector.selectedId, observeActiveTalk(), localAudioState.inCall) { peers, _, talk, inCall ->
            onChange(peers, talk, inCall)
        }.collect()
    }

    fun toggleTarget(peerId: DeviceId) {
        targetSelector.toggle(peerId)
    }

    /** Returns whether a transmission started. */
    fun talkToTarget(): Boolean {
        val current = state.value
        val target = current.target
        if (!current.canTalkToTarget || target == null || isTransmitting()) return false
        start(TalkTarget.Direct(target.id), toEveryone = false)
        return true
    }

    /** Switches a running direct talk to everyone, or starts one. Returns whether it is now talking to everyone. */
    fun talkToEveryone(): Boolean {
        if (state.value.isTalkingToEveryone) return true
        if (!isTransmitting() && !state.value.canTalkToEveryone) return false
        start(TalkTarget.Everyone, toEveryone = true)
        return true
    }

    fun stopTalking() {
        transmission?.cancel()
    }

    private fun onChange(peers: List<Peer>, talk: IncomingTalk?, inCall: Boolean) {
        targetSelector.onPeersChanged(peers)
        if (talk?.isDirect == true) targetSelector.onDirectTalkReceived(talk.speakerId)
        mutableState.update {
            it.copy(
                target = targetSelector.resolve(peers),
                hasPeers = peers.any(Peer::canBeTalkedTo),
                incoming = talk,
                incomingSpeakerName = talk?.let { incoming -> peers.firstOrNull { p -> p.id == incoming.speakerId }?.name },
                inCall = inCall,
            )
        }
    }

    private fun isTransmitting() = transmission?.isActive == true

    /**
     * The previous talk must end first so its TALK_END and microphone release never overlap the new one.
     * Started lazily so [transmission] already points to the new job when the old one completes.
     */
    private fun start(target: TalkTarget, toEveryone: Boolean) {
        val previous = transmission
        mutableState.update { it.copy(isTransmitting = true, isTalkingToEveryone = toEveryone, failure = null) }
        val next = scope.launch(start = CoroutineStart.LAZY) {
            try {
                previous?.cancelAndJoin()
                transmit(target)
            } finally {
                if (isLatestTransmission()) clearTransmitting()
            }
        }
        transmission = next
        next.start()
    }

    private suspend fun transmit(target: TalkTarget) {
        try {
            transmitAudio(target)
        } catch (error: AudioDeviceException) {
            onFailed(error)
        } catch (error: AudioCodecException) {
            onFailed(error)
        }
    }

    private fun clearTransmitting() {
        mutableState.update { it.copy(isTransmitting = false, isTalkingToEveryone = false) }
    }

    /**
     * A talk replaced by a switch to everyone must not clear the state of its successor. Checked around the
     * whole job, since a release while the previous talk is still ending cancels it before it transmits.
     */
    private suspend fun isLatestTransmission() = transmission === currentCoroutineContext()[Job]

    private fun onFailed(error: RuntimeException) {
        logger.error(TAG, "Transmission failed", error)
        mutableState.update { it.copy(failure = TalkFailure.MICROPHONE_UNAVAILABLE) }
    }

    private companion object {
        const val TAG = "Talk"
    }
}