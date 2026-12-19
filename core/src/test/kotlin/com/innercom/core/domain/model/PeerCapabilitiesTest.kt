package com.innercom.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PeerCapabilitiesTest {

    @Test
    fun `bitmask round trips for all combinations`() {
        listOf(true, false).forEach { transmit ->
            listOf(true, false).forEach { receive ->
                val capabilities = PeerCapabilities(transmit, receive)

                assertEquals(capabilities, PeerCapabilities.fromBitmask(capabilities.toBitmask()))
            }
        }
    }

    @Test
    fun `unknown bits are ignored`() {
        assertEquals(PeerCapabilities.RECEIVE_ONLY, PeerCapabilities.fromBitmask(0b1111_0010))
    }
}
