package com.innercom.data.identity

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import com.innercom.core.logging.Logger
import com.innercom.data.settings.safeData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull

class DataStoreDeviceIdentityRepository(
    private val dataStore: DataStore<Preferences>,
    private val logger: Logger,
) : DeviceIdentityRepository {

    override fun observe(): Flow<DeviceIdentity> =
        dataStore.safeData(logger, TAG)
            .mapNotNull(::toIdentity)
            .distinctUntilChanged()

    override suspend fun initialize(newId: () -> DeviceId, newName: () -> String) {
        dataStore.edit { preferences ->
            if (!hasValidId(preferences)) preferences[DEVICE_ID] = newId().toString()
            if (preferences[DEVICE_NAME] == null) preferences[DEVICE_NAME] = newName()
        }
    }

    override suspend fun rename(name: String) {
        dataStore.edit { it[DEVICE_NAME] = name }
    }

    private fun toIdentity(preferences: Preferences): DeviceIdentity? {
        val id = preferences[DEVICE_ID]?.let(DeviceId::parse) ?: return null
        val name = preferences[DEVICE_NAME] ?: return null
        return DeviceIdentity(id, name)
    }

    /** An unparsable id would leave the device without identity, so it is replaced. */
    private fun hasValidId(preferences: MutablePreferences): Boolean {
        val storedId = preferences[DEVICE_ID] ?: return false
        if (DeviceId.parse(storedId) != null) return true
        logger.warn(TAG, "Stored device id is invalid, generating a new one")
        return false
    }

    private companion object {
        const val TAG = "DeviceIdentity"
        val DEVICE_ID = stringPreferencesKey("device_id")
        val DEVICE_NAME = stringPreferencesKey("device_name")
    }
}
