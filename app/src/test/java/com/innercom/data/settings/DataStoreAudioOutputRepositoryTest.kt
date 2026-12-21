package com.innercom.data.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.innercom.core.domain.audio.AudioOutput
import com.innercom.data.InMemoryPreferencesDataStore
import com.innercom.data.RecordingLogger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DataStoreAudioOutputRepositoryTest {

    private val dataStore = InMemoryPreferencesDataStore()
    private val logger = RecordingLogger()
    private val repository = DataStoreAudioOutputRepository(dataStore, logger)

    @Test
    fun `emits the default output when nothing is stored`() = runTest {
        assertEquals(AudioOutput.DEFAULT, repository.observe().first())
    }

    @Test
    fun `selected output is persisted`() = runTest {
        val other = AudioOutput.entries.first { it != AudioOutput.DEFAULT }

        repository.select(other)

        assertEquals(other, repository.observe().first())
    }

    @Test
    fun `unknown stored output falls back to the default`() = runTest {
        dataStore.edit { it[stringPreferencesKey("audio_output")] = "bone-conduction" }

        assertEquals(AudioOutput.DEFAULT, repository.observe().first())
        assertEquals(1, logger.warnings.size)
    }
}