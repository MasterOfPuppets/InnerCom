package com.innercom.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.innercom.core.domain.network.LocalNetworkConnection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks Wi-Fi and Ethernet networks even without internet (a router or hotspot used offline), which the
 * default network would hide behind mobile data.
 */
class AndroidLocalNetworkConnection(context: Context) : LocalNetworkConnection {

    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val networks = mutableSetOf<Network>()
    private val connected = MutableStateFlow(hasLocalNetworkNow())
    override val isConnected: StateFlow<Boolean> = connected.asStateFlow()

    init {
        val request = NetworkRequest.Builder()
            .apply { LOCAL_TRANSPORTS.forEach(::addTransportType) }
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivity.registerNetworkCallback(request, Callback())
    }

    /** The callback reports asynchronously; this avoids flashing a no-Wi-Fi warning at start-up. */
    @Suppress("DEPRECATION")
    private fun hasLocalNetworkNow(): Boolean = connectivity.allNetworks.any { network ->
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return@any false
        LOCAL_TRANSPORTS.any(capabilities::hasTransport)
    }

    private fun update(change: MutableSet<Network>.() -> Unit) {
        synchronized(networks) {
            networks.change()
            connected.value = networks.isNotEmpty()
        }
    }

    private inner class Callback : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = update { add(network) }

        override fun onLost(network: Network) = update { remove(network) }
    }

    private companion object {
        val LOCAL_TRANSPORTS = listOf(NetworkCapabilities.TRANSPORT_WIFI, NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
