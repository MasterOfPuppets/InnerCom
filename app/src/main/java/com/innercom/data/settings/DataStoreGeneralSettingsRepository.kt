package com.innercom.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.innercom.core.domain.settings.GeneralSettings
import com.innercom.core.domain.settings.GeneralSettingsRepository
import com.innercom.core.logging.Logger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreGeneralSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val logger: Logger,
) : GeneralSettingsRepository {

    override fun observe(): Flow<GeneralSettings> =
        dataStore.safeData(logger, TAG)
            .map(::toSettings)
            .distinctUntilChanged()

    override suspend fun update(transform: (GeneralSettings) -> GeneralSettings) {
        dataStore.edit { preferences ->
            val updated = transform(toSettings(preferences))
            preferences[ONBOARDING_COMPLETED] = updated.onboardingCompleted
            preferences[RANDOM_NAME_ON_LAUNCH] = updated.randomNameOnLaunch
            preferences[BATTERY_WARNING_DISMISSED] = updated.batteryWarningDismissed
        }
    }

    private fun toSettings(preferences: Preferences) = GeneralSettings(
        onboardingCompleted = preferences[ONBOARDING_COMPLETED] ?: false,
        randomNameOnLaunch = preferences[RANDOM_NAME_ON_LAUNCH] ?: false,
        batteryWarningDismissed = preferences[BATTERY_WARNING_DISMISSED] ?: false,
    )

    private companion object {
        const val TAG = "GeneralSettings"
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val RANDOM_NAME_ON_LAUNCH = booleanPreferencesKey("random_name_on_launch")
        val BATTERY_WARNING_DISMISSED = booleanPreferencesKey("battery_warning_dismissed")
    }
}