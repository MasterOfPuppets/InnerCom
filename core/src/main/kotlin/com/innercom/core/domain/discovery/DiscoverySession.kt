package com.innercom.core.domain.discovery

import com.innercom.core.domain.audio.LocalAudioState
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.settings.NetworkSettings
import com.innercom.core.domain.time.Clock
import com.innercom.core.domain.transport.PacketTransport
import com.innercom.core.domain.transport.ReceivedPacket
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.Packet
import com.innercom.core.protocol.ProtocolSpec
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** One discovery run for a fixed identity and settings. Confined to a single thread. */
internal class DiscoverySession(
    private val local: LocalService,
    private val settings: NetworkSettings,
    private val localAudioState: LocalAudioState,
    private val transport: PacketTransport,
    private val serviceDiscovery: ServiceDiscovery,
    private val directory: PeerDirectory,
    private val clock: Clock,
    private val logger: Logger,
) {

    private val registry = PeerRegistry(settings.peerTimeoutMillis)
    private val ownId = local.identity.id

    suspend fun run() {
        try {
            coroutineScope {
                launch { transport.incoming().collect(::onReceived) }
                launch { serviceDiscovery.advertiseAndBrowse(local).collect(::onServiceEvent) }
                launch { repeatEvery(settings.announceIntervalMillis, ::broadcastAnnounce) }
                launch { repeatEvery(settings.heartbeatIntervalMillis, ::onHeartbeatTick) }
                launch { localAudioState.announcedMuted.drop(1).collect(::onMuteChanged) }
            }
        } finally {
            withContext(NonCancellable) { sayGoodbye() }
        }
    }

    private suspend fun onReceived(received: ReceivedPacket) {
        val packet = received.packet
        if (packet.senderId == ownId) return
        when (packet) {
            is Packet.Announce -> onAnnounce(packet, received.from)
            is Packet.Goodbye -> onGoodbye(packet)
            else -> registry.onPacket(packet.senderId, now())
        }
        publish()
    }

    private suspend fun onAnnounce(announce: Packet.Announce, from: PeerAddress) {
        val isNewPeer = !registry.knows(announce.senderId)
        logMuteChange(announce, isNewPeer)
        registry.onAnnounce(announce, from.host, now())
        if (isNewPeer) sendAnnounce(PeerAddress(from.host, announce.port))
    }

    private fun onGoodbye(goodbye: Packet.Goodbye) {
        if (!registry.knows(goodbye.senderId)) return
        logger.info(TAG, "Peer ${goodbye.senderId} left")
        registry.remove(goodbye.senderId)
    }

    /** Bounded so a stuck send can never delay shutting down; peers fall back to the timeout anyway. */
    private suspend fun sayGoodbye() {
        val goodbye = Packet.Goodbye(ownId)
        val addresses = registry.compatibleAddresses()
        logger.info(TAG, "Saying goodbye to ${addresses.size} peers")
        withTimeoutOrNull(GOODBYE_TIMEOUT_MILLIS) {
            repeat(settings.controlPacketRepetitions) {
                transport.broadcast(goodbye, settings.port)
                addresses.forEach { send(goodbye, it) }
            }
        }
    }

    private fun logMuteChange(announce: Packet.Announce, isNewPeer: Boolean) {
        if (isNewPeer || registry.isMuted(announce.senderId) != announce.muted) {
            logger.info(TAG, "Peer ${announce.deviceName} (${announce.senderId}) muted=${announce.muted}")
        }
    }

    private suspend fun onServiceEvent(event: ServiceEvent) {
        when (event) {
            is ServiceEvent.Found -> onServiceFound(event.sighting)
            is ServiceEvent.Lost -> registry.onServiceLost(event.id)
        }
        publish()
    }

    /** Announcing by unicast lets the peer learn our name and proves reachability both ways. */
    private suspend fun onServiceFound(sighting: PeerSighting) {
        if (sighting.id == ownId) return
        val isNewPeer = !registry.knows(sighting.id)
        registry.onServiceFound(sighting, now())
        if (isNewPeer && sighting.protocolVersion == ProtocolSpec.VERSION) sendAnnounce(sighting.address)
    }

    /**
     * Peers learn about a mute change right away instead of at the next periodic announce. Repeated like
     * TALK_START: a lost unmute would leave a peer believing we are muted, so it would send us nothing.
     */
    private suspend fun onMuteChanged(muted: Boolean) {
        val addresses = registry.compatibleAddresses()
        logger.info(TAG, "Announcing muted=$muted to ${addresses.size} peers")
        repeat(settings.controlPacketRepetitions) {
            broadcastAnnounce()
            addresses.forEach { sendAnnounce(it) }
        }
    }

    private suspend fun broadcastAnnounce() {
        if (!transport.broadcast(ownAnnounce(), settings.port)) {
            logger.warn(TAG, "Broadcast announce failed")
        }
    }

    private suspend fun onHeartbeatTick() {
        val heartbeat = Packet.Heartbeat(ownId)
        registry.compatibleAddresses().forEach { send(heartbeat, it) }
        registry.removeExpired(now())
        publish()
    }

    private suspend fun sendAnnounce(to: PeerAddress) {
        send(ownAnnounce(), to)
    }

    private suspend fun send(packet: Packet, to: PeerAddress) {
        if (!transport.send(packet, to)) logger.debug(TAG, "Failed to send ${packet::class.simpleName} to $to")
    }

    private fun ownAnnounce() =
        Packet.Announce(ownId, local.identity.name, local.capabilities, local.port, localAudioState.isAnnouncedMuted)

    private fun publish() {
        directory.publish(registry.peers(now()))
    }

    private fun now() = clock.nowMillis()

    private suspend fun repeatEvery(intervalMillis: Long, action: suspend () -> Unit) {
        while (currentCoroutineContext().isActive) {
            action()
            delay(intervalMillis)
        }
    }

    private companion object {
        const val TAG = "Discovery"
        const val GOODBYE_TIMEOUT_MILLIS = 500L
    }
}
