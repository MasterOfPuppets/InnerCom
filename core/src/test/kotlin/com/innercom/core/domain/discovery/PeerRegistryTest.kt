package com.innercom.core.domain.discovery

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.model.PeerCapabilities
import com.innercom.core.domain.model.PeerStatus
import com.innercom.core.protocol.Packet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PeerRegistryTest {

    private val timeout = 6_000L
    private val registry = PeerRegistry(timeout)
    private val peerId = DeviceId.random(Random(1))
    private val sighting = PeerSighting(peerId, "mdns-name", PeerCapabilities.FULL, PeerAddress("10.0.0.2", 47820), 1)
    private val announce = Packet.Announce(peerId, "Brave Marconi", PeerCapabilities.RECEIVE_ONLY, 47821)

    @Test
    fun `service sighting starts as connecting with provisional name`() {
        registry.onServiceFound(sighting, nowMillis = 0)

        val peer = registry.peers(nowMillis = 0).single()
        assertEquals(PeerStatus.CONNECTING, peer.status)
        assertEquals("mdns-name", peer.name)
    }

    @Test
    fun `announce makes peer reachable and sets name, capabilities and address`() {
        registry.onServiceFound(sighting, nowMillis = 0)
        registry.onAnnounce(announce, host = "10.0.0.9", nowMillis = 100)

        val peer = registry.peers(nowMillis = 100).single()
        assertEquals(PeerStatus.REACHABLE, peer.status)
        assertEquals("Brave Marconi", peer.name)
        assertEquals(PeerCapabilities.RECEIVE_ONLY, peer.capabilities)
        assertEquals(PeerAddress("10.0.0.9", 47821), peer.address)
    }

    @Test
    fun `seen but never heard becomes unreachable after timeout`() {
        registry.onServiceFound(sighting, nowMillis = 0)

        assertEquals(PeerStatus.UNREACHABLE, registry.peers(nowMillis = timeout + 1).single().status)
    }

    @Test
    fun `heartbeat keeps peer reachable`() {
        registry.onAnnounce(announce, "10.0.0.2", nowMillis = 0)
        registry.onPacket(peerId, nowMillis = 5_000)

        assertEquals(PeerStatus.REACHABLE, registry.peers(nowMillis = 10_000).single().status)
    }

    @Test
    fun `packets from unknown senders are ignored`() {
        registry.onPacket(peerId, nowMillis = 0)

        assertTrue(registry.peers(nowMillis = 0).isEmpty())
    }

    @Test
    fun `silent peer outside service discovery expires`() {
        registry.onAnnounce(announce, "10.0.0.2", nowMillis = 0)

        registry.removeExpired(nowMillis = timeout + 1)

        assertTrue(registry.peers(nowMillis = timeout + 1).isEmpty())
    }

    @Test
    fun `silent peer still advertised is kept as unreachable`() {
        registry.onServiceFound(sighting, nowMillis = 0)

        registry.removeExpired(nowMillis = timeout + 1)

        assertEquals(PeerStatus.UNREACHABLE, registry.peers(nowMillis = timeout + 1).single().status)
    }

    @Test
    fun `lost service expires once silent`() {
        registry.onServiceFound(sighting, nowMillis = 0)
        registry.onServiceLost(peerId)

        registry.removeExpired(nowMillis = timeout + 1)

        assertTrue(registry.peers(nowMillis = timeout + 1).isEmpty())
    }

    @Test
    fun `other protocol version is incompatible and gets no heartbeats`() {
        registry.onServiceFound(sighting.copy(protocolVersion = 2), nowMillis = 0)

        assertEquals(PeerStatus.INCOMPATIBLE, registry.peers(nowMillis = 0).single().status)
        assertTrue(registry.compatibleAddresses().isEmpty())
    }

    @Test
    fun `peers are sorted by name ignoring case`() {
        registry.onAnnounce(announce.copy(deviceName = "zulu"), "10.0.0.2", nowMillis = 0)
        registry.onAnnounce(
            Packet.Announce(DeviceId.random(Random(2)), "Alpha", PeerCapabilities.FULL, 1),
            "10.0.0.3",
            nowMillis = 0,
        )

        assertEquals(listOf("Alpha", "zulu"), registry.peers(nowMillis = 0).map { it.name })
    }
}
