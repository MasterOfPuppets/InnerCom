package com.innercom.data.settings

import com.innercom.core.domain.settings.GeneralSettings
import com.innercom.data.InMemoryPreferencesDataStore
import com.innercom.data.RecordingLogger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DataStoreGeneralSettingsRepositoryTest {

    private val repository = DataStoreGeneralSettingsRepository(InMemoryPreferencesDataStore(), RecordingLogger())

    @Test
    fun `emits defaults when nothing is stored`() = runTest {
        assertEquals(GeneralSettings(), repository.observe().first())
    }

    @Test
    fun `update transforms the stored values and keeps the others`() = runTest {
        repository.update { it.copy(onboardingCompleted = true) }
        repository.update { it.copy(randomNameOnLaunch = true) }
        repository.update { it.copy(batteryWarningDismissed = true) }

        assertEquals(GeneralSettings(true, true, true), repository.observe().first())
    }
}