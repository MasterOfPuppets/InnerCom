package com.innercom.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.innercom.core.domain.settings.NetworkSettings
import com.innercom.core.domain.settings.NetworkSettingsRepository
import com.innercom.core.logging.Logger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreNetworkSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val logger: Logger,
) : NetworkSettingsRepository {

    override fun observe(): Flow<NetworkSettings> =
        dataStore.safeData(logger, TAG)
            .map(::toSettingsOrDefault)
            .distinctUntilChanged()

    override suspend fun update(settings: NetworkSettings) {
        dataStore.edit { preferences ->
            preferences[PORT] = settings.port
            preferences[ANNOUNCE_INTERVAL] = settings.announceIntervalMillis
            preferences[HEARTBEAT_INTERVAL] = settings.heartbeatIntervalMillis
            preferences[PEER_TIMEOUT] = settings.peerTimeoutMillis
            preferences[CONTROL_REPETITIONS] = settings.controlPacketRepetitions
        }
    }

    private fun toSettingsOrDefault(preferences: Preferences): NetworkSettings = try {
        toSettings(preferences)
    } catch (error: IllegalArgumentException) {
        logger.warn(TAG, "Stored network settings are invalid, using defaults", error)
        NetworkSettings()
    }

    private fun toSettings(preferences: Preferences) = NetworkSettings(
        port = preferences[PORT] ?: NetworkSettings.DEFAULT_PORT,
        announceIntervalMillis = preferences[ANNOUNCE_INTERVAL] ?: NetworkSettings.DEFAULT_ANNOUNCE_INTERVAL_MILLIS,
        heartbeatIntervalMillis = preferences[HEARTBEAT_INTERVAL] ?: NetworkSettings.DEFAULT_HEARTBEAT_INTERVAL_MILLIS,
        peerTimeoutMillis = preferences[PEER_TIMEOUT] ?: NetworkSettings.DEFAULT_PEER_TIMEOUT_MILLIS,
        controlPacketRepetitions = preferences[CONTROL_REPETITIONS]
            ?: NetworkSettings.DEFAULT_CONTROL_PACKET_REPETITIONS,
    )

    private companion object {
        const val TAG = "NetworkSettings"
        val PORT = intPreferencesKey("network_port")
        val ANNOUNCE_INTERVAL = longPreferencesKey("network_announce_interval_millis")
        val HEARTBEAT_INTERVAL = longPreferencesKey("network_heartbeat_interval_millis")
        val PEER_TIMEOUT = longPreferencesKey("network_peer_timeout_millis")
        val CONTROL_REPETITIONS = intPreferencesKey("network_control_packet_repetitions")
    }
}
