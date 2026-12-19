package com.innercom.data.transport

import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.transport.PacketTransport
import com.innercom.core.domain.transport.ReceivedPacket
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.DecodeResult
import com.innercom.core.protocol.Packet
import com.innercom.core.protocol.PacketCodec
import com.innercom.core.protocol.ProtocolSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class UdpPacketTransport(
    private val broadcastAddresses: BroadcastAddressProvider,
    private val logger: Logger,
) : PacketTransport {

    @Volatile
    private var socket: DatagramSocket? = null

    override suspend fun open(preferredPort: Int): Int = withContext(Dispatchers.IO) {
        val opened = bindPreferringPort(preferredPort)
        socket = opened
        opened.localPort
    }

    override fun incoming(): Flow<ReceivedPacket> = flow {
        val activeSocket = requireSocket()
        val buffer = ByteArray(ProtocolSpec.MAX_PACKET_SIZE_BYTES)
        while (currentCoroutineContext().isActive && !activeSocket.isClosed) {
            receiveOrNull(activeSocket, buffer)?.let { emit(it) }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun send(packet: Packet, to: PeerAddress): Boolean = withContext(Dispatchers.IO) {
        val address = resolveOrNull(to.host) ?: return@withContext false
        sendDatagram(PacketCodec.encode(packet), address, to.port)
    }

    override suspend fun broadcast(packet: Packet, port: Int): Boolean = withContext(Dispatchers.IO) {
        val bytes = PacketCodec.encode(packet)
        broadcastAddresses.current()
            .map { sendDatagram(bytes, it, port) }
            .any { it }
    }

    override fun close() {
        socket?.close()
        socket = null
    }

    private fun bindPreferringPort(preferredPort: Int): DatagramSocket = try {
        createSocket(preferredPort)
    } catch (error: SocketException) {
        logger.warn(TAG, "Port $preferredPort unavailable, using a random port", error)
        createSocket(ANY_PORT)
    }

    private fun createSocket(port: Int) = DatagramSocket(null).apply {
        reuseAddress = true
        broadcast = true
        soTimeout = RECEIVE_TIMEOUT_MILLIS
        bind(InetSocketAddress(port))
    }

    /** The timeout lets the loop notice cancellation, since a blocking receive is not cancellable. */
    private fun receiveOrNull(activeSocket: DatagramSocket, buffer: ByteArray): ReceivedPacket? {
        val datagram = DatagramPacket(buffer, buffer.size)
        try {
            activeSocket.receive(datagram)
        } catch (_: SocketTimeoutException) {
            return null
        } catch (error: SocketException) {
            if (activeSocket.isClosed) return null
            throw error
        }
        return decode(datagram)
    }

    private fun decode(datagram: DatagramPacket): ReceivedPacket? {
        val from = PeerAddress(datagram.address.hostAddress.orEmpty(), datagram.port)
        return when (val result = PacketCodec.decode(datagram.data, datagram.length)) {
            is DecodeResult.Success -> ReceivedPacket(result.packet, from)
            is DecodeResult.Failure -> null.also { logger.debug(TAG, "Dropped datagram from $from: ${result.error}") }
        }
    }

    private fun sendDatagram(bytes: ByteArray, address: InetAddress, port: Int): Boolean {
        val activeSocket = socket ?: return false
        return try {
            activeSocket.send(DatagramPacket(bytes, bytes.size, address, port))
            true
        } catch (error: IOException) {
            logger.debug(TAG, "Send to $address:$port failed: ${error.message}")
            false
        }
    }

    private fun resolveOrNull(host: String): InetAddress? {
        if (host.isEmpty()) return null
        return try {
            InetAddress.getByName(host)
        } catch (error: UnknownHostException) {
            logger.warn(TAG, "Invalid peer host $host", error)
            null
        }
    }

    private fun requireSocket(): DatagramSocket =
        checkNotNull(socket) { "Transport must be opened before receiving" }

    private companion object {
        const val TAG = "UdpTransport"
        const val ANY_PORT = 0
        const val RECEIVE_TIMEOUT_MILLIS = 500
    }
}
