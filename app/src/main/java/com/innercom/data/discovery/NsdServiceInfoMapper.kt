package com.innercom.data.discovery

import android.net.nsd.NsdServiceInfo
import com.innercom.core.domain.discovery.LocalService
import com.innercom.core.domain.discovery.PeerSighting
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.model.PeerCapabilities
import com.innercom.core.protocol.ProtocolSpec

internal object NsdServiceInfoMapper {

    fun toServiceInfo(local: LocalService) = NsdServiceInfo().apply {
        serviceName = local.identity.name
        serviceType = ProtocolSpec.MDNS_SERVICE_TYPE
        port = local.port
        setAttribute(ProtocolSpec.TXT_KEY_DEVICE_ID, local.identity.id.toString())
        setAttribute(ProtocolSpec.TXT_KEY_PROTOCOL_VERSION, ProtocolSpec.VERSION.toString())
        setAttribute(ProtocolSpec.TXT_KEY_CAPABILITIES, local.capabilities.toBitmask().toString())
    }

    /** Returns null for services that are not valid InnerCom peers. */
    fun toSighting(info: NsdServiceInfo): PeerSighting? {
        val id = attribute(info, ProtocolSpec.TXT_KEY_DEVICE_ID)?.let(DeviceId::parse) ?: return null
        val version = attribute(info, ProtocolSpec.TXT_KEY_PROTOCOL_VERSION)?.toIntOrNull() ?: return null
        val host = hostOf(info) ?: return null
        return PeerSighting(
            id = id,
            name = info.serviceName,
            capabilities = capabilitiesOf(info),
            address = PeerAddress(host, info.port),
            protocolVersion = version,
        )
    }

    private fun capabilitiesOf(info: NsdServiceInfo): PeerCapabilities =
        attribute(info, ProtocolSpec.TXT_KEY_CAPABILITIES)?.toIntOrNull()
            ?.let(PeerCapabilities::fromBitmask)
            ?: PeerCapabilities.FULL

    private fun attribute(info: NsdServiceInfo, key: String): String? = info.attributes[key]?.decodeToString()

    /** hostAddresses needs an SDK extension absent on older devices; host works on every version. */
    @Suppress("DEPRECATION")
    private fun hostOf(info: NsdServiceInfo): String? = info.host?.hostAddress
}
