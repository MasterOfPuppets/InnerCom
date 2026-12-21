package com.innercom.data.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.innercom.core.domain.settings.FeedbackSettings
import com.innercom.data.InMemoryPreferencesDataStore
import com.innercom.data.RecordingLogger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DataStoreFeedbackSettingsRepositoryTest {

    private val dataStore = InMemoryPreferencesDataStore()
    private val logger = RecordingLogger()
    private val repository = DataStoreFeedbackSettingsRepository(dataStore, logger)

    @Test
    fun `emits defaults when nothing is stored`() = runTest {
        assertEquals(FeedbackSettings(), repository.observe().first())
    }

    @Test
    fun `update persists every value`() = runTest {
        val custom = FeedbackSettings(toneVolumePercent = 25, vibrationEnabled = false)

        repository.update(custom)

        assertEquals(custom, repository.observe().first())
    }

    @Test
    fun `falls back to defaults when the stored volume is out of range`() = runTest {
        dataStore.edit { it[intPreferencesKey("feedback_tone_volume_percent")] = 150 }

        assertEquals(FeedbackSettings(), repository.observe().first())
        assertEquals(1, logger.warnings.size)
    }

    @Test
    fun `unknown tone style falls back to the default style only`() = runTest {
        dataStore.edit {
            it[stringPreferencesKey("feedback_tone_style")] = "retro"
            it[intPreferencesKey("feedback_tone_volume_percent")] = 30
        }

        assertEquals(FeedbackSettings(toneVolumePercent = 30), repository.observe().first())
        assertEquals(1, logger.warnings.size)
    }
}