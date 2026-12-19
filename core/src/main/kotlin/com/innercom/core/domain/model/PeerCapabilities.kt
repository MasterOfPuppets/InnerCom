package com.innercom.core.domain.model

data class PeerCapabilities(
    val canTransmit: Boolean,
    val canReceive: Boolean,
) {

    fun toBitmask(): Int = bitIf(canTransmit, TRANSMIT_BIT) or bitIf(canReceive, RECEIVE_BIT)

    companion object {
        private const val TRANSMIT_BIT = 0b01
        private const val RECEIVE_BIT = 0b10

        val FULL = PeerCapabilities(canTransmit = true, canReceive = true)
        val RECEIVE_ONLY = PeerCapabilities(canTransmit = false, canReceive = true)

        /** Unknown bits are ignored so newer peers can announce capabilities older ones lack. */
        fun fromBitmask(bitmask: Int) = PeerCapabilities(
            canTransmit = bitmask and TRANSMIT_BIT != 0,
            canReceive = bitmask and RECEIVE_BIT != 0,
        )

        private fun bitIf(condition: Boolean, bit: Int) = if (condition) bit else 0
    }
}
