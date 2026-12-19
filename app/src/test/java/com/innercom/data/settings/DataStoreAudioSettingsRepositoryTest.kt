package com.innercom.data.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.data.InMemoryPreferencesDataStore
import com.innercom.data.RecordingLogger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DataStoreAudioSettingsRepositoryTest {

    private val dataStore = InMemoryPreferencesDataStore()
    private val logger = RecordingLogger()
    private val repository = DataStoreAudioSettingsRepository(dataStore, logger)

    @Test
    fun `emits defaults when nothing is stored`() = runTest {
        assertEquals(AudioSettings(), repository.observe().first())
    }

    @Test
    fun `update persists every value`() = runTest {
        val custom = AudioSettings(
            bitrateBps = 32_000,
            expectedPacketLossPercent = 20,
            playoutDelayMillis = 80,
            streamTimeoutMillis = 700L,
        )

        repository.update(custom)

        assertEquals(custom, repository.observe().first())
    }

    @Test
    fun `falls back to defaults when stored values are inconsistent`() = runTest {
        dataStore.edit { it[longPreferencesKey("audio_stream_timeout_millis")] = 10L }

        assertEquals(AudioSettings(), repository.observe().first())
        assertEquals(1, logger.warnings.size)
    }
}
