package com.innercom.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.domain.settings.AudioSettingsRepository
import com.innercom.core.logging.Logger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreAudioSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val logger: Logger,
) : AudioSettingsRepository {

    override fun observe(): Flow<AudioSettings> =
        dataStore.safeData(logger, TAG)
            .map(::toSettingsOrDefault)
            .distinctUntilChanged()

    override suspend fun update(settings: AudioSettings) {
        dataStore.edit { preferences ->
            preferences[BITRATE] = settings.bitrateBps
            preferences[PACKET_LOSS] = settings.expectedPacketLossPercent
            preferences[PLAYOUT_DELAY] = settings.playoutDelayMillis
            preferences[STREAM_TIMEOUT] = settings.streamTimeoutMillis
        }
    }

    private fun toSettingsOrDefault(preferences: Preferences): AudioSettings = try {
        toSettings(preferences)
    } catch (error: IllegalArgumentException) {
        logger.warn(TAG, "Stored audio settings are invalid, using defaults", error)
        AudioSettings()
    }

    private fun toSettings(preferences: Preferences) = AudioSettings(
        bitrateBps = preferences[BITRATE] ?: AudioSettings.DEFAULT_BITRATE_BPS,
        expectedPacketLossPercent = preferences[PACKET_LOSS] ?: AudioSettings.DEFAULT_EXPECTED_PACKET_LOSS_PERCENT,
        playoutDelayMillis = preferences[PLAYOUT_DELAY] ?: AudioSettings.DEFAULT_PLAYOUT_DELAY_MILLIS,
        streamTimeoutMillis = preferences[STREAM_TIMEOUT] ?: AudioSettings.DEFAULT_STREAM_TIMEOUT_MILLIS,
    )

    private companion object {
        const val TAG = "AudioSettings"
        val BITRATE = intPreferencesKey("audio_bitrate_bps")
        val PACKET_LOSS = intPreferencesKey("audio_expected_packet_loss_percent")
        val PLAYOUT_DELAY = intPreferencesKey("audio_playout_delay_millis")
        val STREAM_TIMEOUT = longPreferencesKey("audio_stream_timeout_millis")
    }
}
