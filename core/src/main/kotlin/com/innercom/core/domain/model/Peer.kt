package com.innercom.core.domain.model

/** Network location of a peer. [host] is a textual IP address so the model stays platform-neutral. */
data class PeerAddress(
    val host: String,
    val port: Int,
)

enum class PeerStatus {
    /** Just discovered, no packet received yet. */
    CONNECTING,

    /** Packets received recently. */
    REACHABLE,

    /** Visible through discovery but no packets arrive, e.g. because of AP isolation. */
    UNREACHABLE,

    /** Speaks another protocol version. */
    INCOMPATIBLE,
}

data class Peer(
    val id: DeviceId,
    val name: String,
    val capabilities: PeerCapabilities,
    val address: PeerAddress,
    val status: PeerStatus,
    val muted: Boolean = false,
) {
    /** Whether it can be chosen as a talk target; a muted peer still can (the UI explains it won't hear). */
    val canBeTalkedTo: Boolean
        get() = (status == PeerStatus.REACHABLE || status == PeerStatus.CONNECTING) && capabilities.canReceive
}
