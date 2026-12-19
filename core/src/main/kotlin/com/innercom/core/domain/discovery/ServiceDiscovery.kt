package com.innercom.core.domain.discovery

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.model.PeerCapabilities
import kotlinx.coroutines.flow.Flow

data class LocalService(
    val identity: DeviceIdentity,
    val port: Int,
    val capabilities: PeerCapabilities,
)

/** A peer seen through service discovery. [name] is provisional until its ANNOUNCE arrives. */
data class PeerSighting(
    val id: DeviceId,
    val name: String,
    val capabilities: PeerCapabilities,
    val address: PeerAddress,
    val protocolVersion: Int,
)

sealed interface ServiceEvent {
    data class Found(val sighting: PeerSighting) : ServiceEvent
    data class Lost(val id: DeviceId) : ServiceEvent
}

/** mDNS / DNS-SD. Collecting the flow advertises [LocalService] and browses; cancelling stops both. */
interface ServiceDiscovery {
    fun advertiseAndBrowse(local: LocalService): Flow<ServiceEvent>
}
