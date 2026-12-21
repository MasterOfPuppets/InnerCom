package com.innercom.core.domain.discovery

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.Peer
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.model.PeerCapabilities
import com.innercom.core.domain.model.PeerStatus
import com.innercom.core.protocol.Packet
import com.innercom.core.protocol.ProtocolSpec

/**
 * Tracks peers and derives their status from what was seen and heard.
 * Not thread-safe: must be confined to a single thread or coroutine dispatcher.
 */
class PeerRegistry(
    private val timeoutMillis: Long,
) {

    private val entries = LinkedHashMap<DeviceId, PeerEntry>()

    fun knows(id: DeviceId): Boolean = id in entries

    fun isMuted(id: DeviceId): Boolean = entries[id]?.muted ?: false

    fun onServiceFound(sighting: PeerSighting, nowMillis: Long) {
        val existing = entries[sighting.id]
        entries[sighting.id] = existing?.copy(inServiceDiscovery = true, protocolVersion = sighting.protocolVersion)
            ?: PeerEntry.fromSighting(sighting, nowMillis)
    }

    fun onServiceLost(id: DeviceId) {
        val existing = entries[id] ?: return
        entries[id] = existing.copy(inServiceDiscovery = false)
    }

    fun onAnnounce(announce: Packet.Announce, host: String, nowMillis: Long) {
        val base = entries[announce.senderId] ?: PeerEntry.firstSeen(announce.senderId, nowMillis)
        entries[announce.senderId] = base.copy(
            name = announce.deviceName,
            capabilities = announce.capabilities,
            muted = announce.muted,
            address = PeerAddress(host, announce.port),
            protocolVersion = ProtocolSpec.VERSION,
            lastPacketMillis = nowMillis,
        )
    }

    /** Packets from unknown senders are ignored: without an ANNOUNCE there is no name or port. */
    fun onPacket(id: DeviceId, nowMillis: Long) {
        val existing = entries[id] ?: return
        entries[id] = existing.copy(lastPacketMillis = nowMillis)
    }

    fun remove(id: DeviceId) {
        entries.remove(id)
    }

    fun removeExpired(nowMillis: Long) {
        entries.values.removeAll { isExpired(it, nowMillis) }
    }

    fun compatibleAddresses(): List<PeerAddress> =
        entries.values.filter(::isCompatible).map { it.address }

    fun peers(nowMillis: Long): List<Peer> =
        entries.values
            .map { it.toPeer(statusOf(it, nowMillis)) }
            .sortedBy { it.name.lowercase() }

    private fun statusOf(entry: PeerEntry, nowMillis: Long): PeerStatus = when {
        !isCompatible(entry) -> PeerStatus.INCOMPATIBLE
        wasHeardRecently(entry, nowMillis) -> PeerStatus.REACHABLE
        isNew(entry, nowMillis) -> PeerStatus.CONNECTING
        else -> PeerStatus.UNREACHABLE
    }

    private fun isExpired(entry: PeerEntry, nowMillis: Long): Boolean =
        !entry.inServiceDiscovery && !wasHeardRecently(entry, nowMillis) && !isNew(entry, nowMillis)

    private fun isCompatible(entry: PeerEntry) = entry.protocolVersion == ProtocolSpec.VERSION

    private fun wasHeardRecently(entry: PeerEntry, nowMillis: Long): Boolean {
        val lastPacket = entry.lastPacketMillis ?: return false
        return nowMillis - lastPacket <= timeoutMillis
    }

    private fun isNew(entry: PeerEntry, nowMillis: Long) = nowMillis - entry.firstSeenMillis <= timeoutMillis

    private data class PeerEntry(
        val id: DeviceId,
        val name: String,
        val capabilities: PeerCapabilities,
        val muted: Boolean = false,
        val address: PeerAddress,
        val protocolVersion: Int,
        val inServiceDiscovery: Boolean,
        val firstSeenMillis: Long,
        val lastPacketMillis: Long?,
    ) {
        fun toPeer(status: PeerStatus) = Peer(id, name, capabilities, address, status, muted)

        companion object {
            fun fromSighting(sighting: PeerSighting, nowMillis: Long) = PeerEntry(
                id = sighting.id,
                name = sighting.name,
                capabilities = sighting.capabilities,
                address = sighting.address,
                protocolVersion = sighting.protocolVersion,
                inServiceDiscovery = true,
                firstSeenMillis = nowMillis,
                lastPacketMillis = null,
            )

            /** Placeholder values are overwritten by the ANNOUNCE that created the entry. */
            fun firstSeen(id: DeviceId, nowMillis: Long) = PeerEntry(
                id = id,
                name = "",
                capabilities = PeerCapabilities.FULL,
                address = PeerAddress(host = "", port = 0),
                protocolVersion = ProtocolSpec.VERSION,
                inServiceDiscovery = false,
                firstSeenMillis = nowMillis,
                lastPacketMillis = null,
            )
        }
    }
}
