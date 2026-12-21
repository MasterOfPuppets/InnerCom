package com.innercom.core.domain.discovery

import com.innercom.core.domain.audio.LocalAudioState
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.model.PeerCapabilities
import com.innercom.core.domain.model.PeerStatus
import com.innercom.core.domain.settings.NetworkSettings
import com.innercom.core.domain.transport.PacketTransport
import com.innercom.core.domain.transport.ReceivedPacket
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.Packet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoveryEngineTest {

    private val identity = DeviceIdentity(DeviceId.random(Random(1)), "Brave Marconi")
    private val peerId = DeviceId.random(Random(2))
    private val peerAddress = PeerAddress("10.0.0.2", 47820)
    private val settings = NetworkSettings()
    private val transport = FakeTransport()
    private val serviceDiscovery = FakeServiceDiscovery()
    private val directory = PeerDirectory()
    private val localAudioState = LocalAudioState()

    @Test
    fun `broadcasts own announce periodically`() = runEngineTest {
        advanceTimeBy(settings.announceIntervalMillis * 2 + 1)

        assertEquals(3, transport.broadcasts.size)
        assertEquals(identity.name, (transport.broadcasts.first() as Packet.Announce).deviceName)
    }

    @Test
    fun `advertises bound port and identity`() = runEngineTest {
        assertEquals(LocalService(identity, settings.port, PeerCapabilities.FULL), serviceDiscovery.advertised)
    }

    @Test
    fun `announce from new peer is answered and listed`() = runEngineTest {
        receive(Packet.Announce(peerId, "Groovy Lamarr", PeerCapabilities.FULL, 47820), peerAddress)

        val peer = directory.peers.value.single()
        assertEquals("Groovy Lamarr", peer.name)
        assertEquals(PeerStatus.REACHABLE, peer.status)
        assertTrue(transport.sentTo(peerAddress).any { it is Packet.Announce })
    }

    @Test
    fun `muting is announced right away and repeatedly to known peers and by broadcast`() = runEngineTest {
        receive(Packet.Announce(peerId, "Groovy Lamarr", PeerCapabilities.FULL, 47820), peerAddress)
        val broadcastsBefore = transport.broadcasts.size
        val unicastsBefore = transport.sentTo(peerAddress).count { it is Packet.Announce }

        localAudioState.setMuted(true)
        runCurrent()

        val repetitions = settings.controlPacketRepetitions
        val newBroadcasts = transport.broadcasts.drop(broadcastsBefore).filterIsInstance<Packet.Announce>()
        val newUnicasts = transport.sentTo(peerAddress).filterIsInstance<Packet.Announce>().drop(unicastsBefore)
        assertEquals(repetitions, newBroadcasts.count { it.muted })
        assertEquals(repetitions, newUnicasts.count { it.muted })
    }

    @Test
    fun `muted peer is listed as muted`() = runEngineTest {
        receive(Packet.Announce(peerId, "Groovy Lamarr", PeerCapabilities.FULL, 47820, muted = true), peerAddress)

        assertTrue(directory.peers.value.single().muted)
    }

    @Test
    fun `own packets are ignored`() = runEngineTest {
        receive(Packet.Announce(identity.id, identity.name, PeerCapabilities.FULL, 47820), peerAddress)

        assertTrue(directory.peers.value.isEmpty())
    }

    @Test
    fun `service sighting triggers unicast announce`() = runEngineTest {
        serviceDiscovery.events.emit(ServiceEvent.Found(sighting()))
        runCurrent()

        assertTrue(transport.sentTo(peerAddress).any { it is Packet.Announce })
        assertEquals(PeerStatus.CONNECTING, directory.peers.value.single().status)
    }

    @Test
    fun `heartbeats are sent to known peers`() = runEngineTest {
        serviceDiscovery.events.emit(ServiceEvent.Found(sighting()))
        runCurrent()

        advanceTimeBy(settings.heartbeatIntervalMillis + 1)

        assertTrue(transport.sentTo(peerAddress).any { it is Packet.Heartbeat })
    }

    @Test
    fun `silent sighted peer turns unreachable`() = runEngineTest {
        serviceDiscovery.events.emit(ServiceEvent.Found(sighting()))
        runCurrent()

        advanceTimeBy(settings.peerTimeoutMillis + settings.heartbeatIntervalMillis * 2)

        assertEquals(PeerStatus.UNREACHABLE, directory.peers.value.single().status)
    }

    @Test
    fun `stopping clears peers and closes transport`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val job = launch { createEngine(this@runTest, dispatcher).run(identity, settings) }
        runCurrent()
        receive(Packet.Announce(peerId, "Groovy Lamarr", PeerCapabilities.FULL, 47820), peerAddress)

        job.cancel()
        runCurrent()

        assertTrue(directory.peers.value.isEmpty())
        assertTrue(transport.closed)
    }

    @Test
    fun `a call is announced as muted`() = runEngineTest {
        receive(Packet.Announce(peerId, "Groovy Lamarr", PeerCapabilities.FULL, 47820), peerAddress)

        localAudioState.setInCall(true)
        runCurrent()

        assertTrue(transport.sentTo(peerAddress).filterIsInstance<Packet.Announce>().last().muted)
    }

    @Test
    fun `goodbye removes the peer at once`() = runEngineTest {
        receive(Packet.Announce(peerId, "Groovy Lamarr", PeerCapabilities.FULL, 47820), peerAddress)

        receive(Packet.Goodbye(peerId), peerAddress)

        assertTrue(directory.peers.value.isEmpty())
    }

    @Test
    fun `stopping says goodbye by broadcast and to known peers`() = runTest {
        val engine = createEngine(this, StandardTestDispatcher(testScheduler))
        val job = launch { engine.run(identity, settings) }
        runCurrent()
        receive(Packet.Announce(peerId, "Groovy Lamarr", PeerCapabilities.FULL, 47820), peerAddress)

        job.cancel()
        runCurrent()

        assertTrue(transport.broadcasts.any { it is Packet.Goodbye })
        assertTrue(transport.sentTo(peerAddress).any { it is Packet.Goodbye })
    }

    private fun sighting() = PeerSighting(peerId, "mdns", PeerCapabilities.FULL, peerAddress, 1)

    private fun runEngineTest(block: suspend TestScope.() -> Unit) = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        backgroundScope.launch { createEngine(this@runTest, dispatcher).run(identity, settings) }
        runCurrent()
        block()
    }

    private fun createEngine(scope: TestScope, dispatcher: CoroutineDispatcher) = DiscoveryEngine(
        transport = transport,
        serviceDiscovery = serviceDiscovery,
        directory = directory,
        clock = { scope.testScheduler.currentTime },
        logger = SilentLogger,
        localAudioState = localAudioState,
        dispatcher = dispatcher,
    )

    private suspend fun TestScope.receive(packet: Packet, from: PeerAddress) {
        transport.incomingPackets.emit(ReceivedPacket(packet, from))
        runCurrent()
    }

    private class FakeTransport : PacketTransport {
        val incomingPackets = MutableSharedFlow<ReceivedPacket>()
        val sent = mutableListOf<Pair<Packet, PeerAddress>>()
        val broadcasts = mutableListOf<Packet>()
        var closed = false

        fun sentTo(address: PeerAddress) = sent.filter { it.second == address }.map { it.first }

        override suspend fun open(preferredPort: Int) = preferredPort
        override fun incoming(): Flow<ReceivedPacket> = incomingPackets
        override suspend fun send(packet: Packet, to: PeerAddress) = sent.add(packet to to)
        override suspend fun broadcast(packet: Packet, port: Int) = broadcasts.add(packet)
        override fun close() {
            closed = true
        }
    }

    private class FakeServiceDiscovery : ServiceDiscovery {
        val events = MutableSharedFlow<ServiceEvent>()
        var advertised: LocalService? = null

        override fun advertiseAndBrowse(local: LocalService): Flow<ServiceEvent> {
            advertised = local
            return events
        }
    }

    private object SilentLogger : Logger {
        override fun debug(tag: String, message: String) = Unit
        override fun info(tag: String, message: String) = Unit
        override fun warn(tag: String, message: String, error: Throwable?) = Unit
        override fun error(tag: String, message: String, error: Throwable?) = Unit
    }
}
