package com.innercom.core.domain.settings

/**
 * Tunable network behaviour. Unlike the wire format in ProtocolSpec, these values may be
 * changed per device; the defaults are the ones documented in docs/protocol.md.
 */
data class NetworkSettings(
    val port: Int = DEFAULT_PORT,
    val announceIntervalMillis: Long = DEFAULT_ANNOUNCE_INTERVAL_MILLIS,
    val heartbeatIntervalMillis: Long = DEFAULT_HEARTBEAT_INTERVAL_MILLIS,
    val peerTimeoutMillis: Long = DEFAULT_PEER_TIMEOUT_MILLIS,
    val controlPacketRepetitions: Int = DEFAULT_CONTROL_PACKET_REPETITIONS,
) {
    init {
        require(port in VALID_PORTS) { "Port out of range: $port" }
        require(announceIntervalMillis > 0) { "Announce interval must be positive" }
        require(heartbeatIntervalMillis > 0) { "Heartbeat interval must be positive" }
        require(peerTimeoutMillis > heartbeatIntervalMillis) {
            "Peer timeout must be longer than the heartbeat interval"
        }
        require(controlPacketRepetitions >= 1) { "At least one control packet must be sent" }
    }

    companion object {
        const val DEFAULT_PORT = 47820
        const val DEFAULT_ANNOUNCE_INTERVAL_MILLIS = 2_000L
        const val DEFAULT_HEARTBEAT_INTERVAL_MILLIS = 2_000L
        const val DEFAULT_PEER_TIMEOUT_MILLIS = 6_000L
        const val DEFAULT_CONTROL_PACKET_REPETITIONS = 3

        private val VALID_PORTS = 1024..65535
    }
}
