package com.innercom.core.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkSettingsTest {

    @Test
    fun `defaults match documented values`() {
        val settings = NetworkSettings()

        assertEquals(47820, settings.port)
        assertEquals(2_000L, settings.heartbeatIntervalMillis)
        assertEquals(6_000L, settings.peerTimeoutMillis)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects privileged port`() {
        NetworkSettings(port = 80)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects timeout shorter than heartbeat`() {
        NetworkSettings(heartbeatIntervalMillis = 5_000L, peerTimeoutMillis = 4_000L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects zero control repetitions`() {
        NetworkSettings(controlPacketRepetitions = 0)
    }
}
