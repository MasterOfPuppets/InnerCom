package com.innercom.core.domain.network

import kotlinx.coroutines.flow.StateFlow

/** Whether the device is on a local network (Wi-Fi or Ethernet) where peers can be found, internet or not. */
interface LocalNetworkConnection {
    val isConnected: StateFlow<Boolean>
}