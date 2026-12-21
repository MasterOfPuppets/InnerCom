package com.innercom.core.domain.audio

import com.innercom.core.domain.discovery.PeerDirectory
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.Peer
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.model.PeerStatus
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.domain.settings.NetworkSettings
import com.innercom.core.domain.transport.PacketTransport
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.Packet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.random.Random

class AudioTransmitter(
    private val transport: PacketTransport,
    private val codecFactory: AudioCodecFactory,
    private val capture: AudioCapture,
    private val directory: PeerDirectory,
    private val logger: Logger,
    private val dispatcher: CoroutineDispatcher,
    private val random: Random = Random.Default,
) {

    /** Streams the microphone to [target] until cancelled, then announces the end of the transmission. */
    suspend fun transmit(
        senderId: DeviceId,
        target: TalkTarget,
        audioSettings: AudioSettings,
        networkSettings: NetworkSettings,
    ) {
        withContext(dispatcher) {
            val talkId = random.nextInt()
            val repetitions = networkSettings.controlPacketRepetitions
            logRecipients(talkId, target)
            codecFactory.createEncoder(audioSettings).use { encoder ->
                try {
                    sendRepeated(Packet.TalkStart(senderId, talkId, target.scope), target, repetitions)
                    streamFrames(senderId, talkId, target, encoder)
                } finally {
                    withContext(NonCancellable) { sendRepeated(Packet.TalkEnd(senderId, talkId), target, repetitions) }
                }
            }
        }
    }

    private fun logRecipients(talkId: Int, target: TalkTarget) {
        val skippedMuted = directory.peers.value.count { it.muted }
        logger.info(TAG, "Talk $talkId to $target: ${addressesOf(target).size} recipients, $skippedMuted muted peers skipped")
    }

    private suspend fun streamFrames(senderId: DeviceId, talkId: Int, target: TalkTarget, encoder: AudioEncoder) {
        var frameIndex = 0
        capture.frames().collect { pcm ->
            sendToTargets(Packet.Audio(senderId, talkId, frameIndex++, encoder.encode(pcm)), target)
        }
    }

    private suspend fun sendRepeated(packet: Packet, target: TalkTarget, repetitions: Int) {
        repeat(repetitions) { sendToTargets(packet, target) }
    }

    private suspend fun sendToTargets(packet: Packet, target: TalkTarget) {
        addressesOf(target).forEach { transport.send(packet, it) }
    }

    /** Resolved per packet so peers that appear or move mid-transmission are handled. */
    private fun addressesOf(target: TalkTarget): List<PeerAddress> =
        directory.peers.value
            .filter(::canReceiveAudio)
            .filter { target is TalkTarget.Everyone || (target is TalkTarget.Direct && it.id == target.peerId) }
            .map { it.address }

    private fun canReceiveAudio(peer: Peer) =
        peer.status != PeerStatus.INCOMPATIBLE && peer.capabilities.canReceive && !peer.muted

    private companion object {
        const val TAG = "AudioTransmitter"
    }
}
