package com.innercom.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.innercom.core.domain.settings.FeedbackSettings
import com.innercom.core.domain.settings.FeedbackSettingsRepository
import com.innercom.core.domain.settings.ToneStyle
import com.innercom.core.logging.Logger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreFeedbackSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val logger: Logger,
) : FeedbackSettingsRepository {

    override fun observe(): Flow<FeedbackSettings> =
        dataStore.safeData(logger, TAG)
            .map(::toSettingsOrDefault)
            .distinctUntilChanged()

    override suspend fun update(settings: FeedbackSettings) {
        dataStore.edit { preferences ->
            preferences[TONE_VOLUME] = settings.toneVolumePercent
            preferences[TONE_STYLE] = settings.toneStyle.id
            preferences[VIBRATION] = settings.vibrationEnabled
        }
    }

    private fun toSettingsOrDefault(preferences: Preferences): FeedbackSettings = try {
        toSettings(preferences)
    } catch (error: IllegalArgumentException) {
        logger.warn(TAG, "Stored feedback settings are invalid, using defaults", error)
        FeedbackSettings()
    }

    private fun toSettings(preferences: Preferences) = FeedbackSettings(
        toneVolumePercent = preferences[TONE_VOLUME] ?: FeedbackSettings.DEFAULT_TONE_VOLUME_PERCENT,
        toneStyle = toneStyleOf(preferences[TONE_STYLE]),
        vibrationEnabled = preferences[VIBRATION] ?: true,
    )

    private fun toneStyleOf(id: String?): ToneStyle {
        id ?: return ToneStyle.DEFAULT
        return ToneStyle.fromId(id) ?: ToneStyle.DEFAULT.also { logger.warn(TAG, "Unknown tone style '$id'") }
    }

    private companion object {
        const val TAG = "FeedbackSettings"
        val TONE_VOLUME = intPreferencesKey("feedback_tone_volume_percent")
        val TONE_STYLE = stringPreferencesKey("feedback_tone_style")
        val VIBRATION = booleanPreferencesKey("feedback_vibration_enabled")
    }
}