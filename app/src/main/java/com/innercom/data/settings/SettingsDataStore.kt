package com.innercom.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.innercom.core.logging.Logger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import java.io.IOException

private const val SETTINGS_FILE_NAME = "innercom_settings"

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = SETTINGS_FILE_NAME)

/** A corrupt or unreadable settings file must not crash the app; defaults are used instead. */
internal fun DataStore<Preferences>.safeData(logger: Logger, tag: String): Flow<Preferences> =
    data.catch { error ->
        if (error !is IOException) throw error
        logger.error(tag, "Failed to read settings, using defaults", error)
        emit(emptyPreferences())
    }
