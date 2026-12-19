package com.innercom.core.domain.discovery

import com.innercom.core.domain.model.Peer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Latest known peers, shared between discovery and its consumers (UI, talking). */
class PeerDirectory {

    private val mutablePeers = MutableStateFlow<List<Peer>>(emptyList())
    val peers: StateFlow<List<Peer>> = mutablePeers.asStateFlow()

    fun publish(peers: List<Peer>) {
        mutablePeers.value = peers
    }
}
