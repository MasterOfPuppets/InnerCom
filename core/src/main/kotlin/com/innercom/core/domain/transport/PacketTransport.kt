package com.innercom.core.domain.transport

import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.protocol.Packet
import kotlinx.coroutines.flow.Flow

data class ReceivedPacket(
    val packet: Packet,
    val from: PeerAddress,
)

/** Datagram transport for protocol packets. Implementations must not throw on send failures. */
interface PacketTransport {

    /** Binds to [preferredPort], falling back to any free port. Returns the bound port. */
    suspend fun open(preferredPort: Int): Int

    /**
     * Hot stream of valid InnerCom packets received while open, shared by all collectors
     * (discovery and audio). Undecodable datagrams are dropped.
     */
    fun incoming(): Flow<ReceivedPacket>

    /** Returns false when the datagram could not be sent. */
    suspend fun send(packet: Packet, to: PeerAddress): Boolean

    /** Sends to every broadcast address of the local networks. Returns false if none succeeded. */
    suspend fun broadcast(packet: Packet, port: Int): Boolean

    fun close()
}
