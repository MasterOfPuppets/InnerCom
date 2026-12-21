package com.innercom.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.innercom.core.domain.audio.AudioOutput
import com.innercom.core.domain.audio.AudioOutputRepository
import com.innercom.core.logging.Logger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreAudioOutputRepository(
    private val dataStore: DataStore<Preferences>,
    private val logger: Logger,
) : AudioOutputRepository {

    override fun observe(): Flow<AudioOutput> =
        dataStore.safeData(logger, TAG)
            .map { outputOf(it[OUTPUT]) }
            .distinctUntilChanged()

    override suspend fun select(output: AudioOutput) {
        dataStore.edit { it[OUTPUT] = output.id }
    }

    private fun outputOf(id: String?): AudioOutput {
        id ?: return AudioOutput.DEFAULT
        return AudioOutput.fromId(id) ?: AudioOutput.DEFAULT.also { logger.warn(TAG, "Unknown audio output '$id'") }
    }

    private companion object {
        const val TAG = "AudioOutput"
        val OUTPUT = stringPreferencesKey("audio_output")
    }
}