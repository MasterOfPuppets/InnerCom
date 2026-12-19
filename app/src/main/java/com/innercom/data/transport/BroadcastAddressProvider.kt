package com.innercom.data.transport

import com.innercom.core.logging.Logger
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketException

/** Limited broadcast plus each local subnet's directed broadcast, since some routers drop one or the other. */
class BroadcastAddressProvider(
    private val logger: Logger,
) {

    fun current(): Set<InetAddress> = setOf(LIMITED_BROADCAST) + subnetBroadcasts()

    private fun subnetBroadcasts(): List<InetAddress> = try {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter(::isUsable)
            .flatMap { it.interfaceAddresses }
            .mapNotNull { it.broadcast }
    } catch (error: SocketException) {
        logger.warn(TAG, "Could not list network interfaces", error)
        emptyList()
    }

    private fun isUsable(networkInterface: NetworkInterface): Boolean =
        networkInterface.isUp && !networkInterface.isLoopback

    private companion object {
        const val TAG = "BroadcastAddresses"
        val LIMITED_BROADCAST: InetAddress = InetAddress.getByName("255.255.255.255")
    }
}
