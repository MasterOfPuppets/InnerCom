package com.innercom.data.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.innercom.core.domain.settings.NetworkSettings
import com.innercom.data.InMemoryPreferencesDataStore
import com.innercom.data.RecordingLogger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DataStoreNetworkSettingsRepositoryTest {

    private val dataStore = InMemoryPreferencesDataStore()
    private val logger = RecordingLogger()
    private val repository = DataStoreNetworkSettingsRepository(dataStore, logger)

    @Test
    fun `emits defaults when nothing is stored`() = runTest {
        assertEquals(NetworkSettings(), repository.observe().first())
    }

    @Test
    fun `update persists every value`() = runTest {
        val custom = NetworkSettings(
            port = 50000,
            announceIntervalMillis = 1_000L,
            heartbeatIntervalMillis = 1_500L,
            peerTimeoutMillis = 5_000L,
            controlPacketRepetitions = 5,
        )

        repository.update(custom)

        assertEquals(custom, repository.observe().first())
    }

    @Test
    fun `falls back to defaults when stored values are inconsistent`() = runTest {
        dataStore.edit { it[longPreferencesKey("network_peer_timeout_millis")] = 100L }

        assertEquals(NetworkSettings(), repository.observe().first())
        assertEquals(1, logger.warnings.size)
    }
}
