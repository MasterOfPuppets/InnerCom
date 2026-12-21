package com.innercom.core.domain.settings

import kotlinx.coroutines.flow.Flow

interface GeneralSettingsRepository {

    /** Emits the defaults until the user changes any value. */
    fun observe(): Flow<GeneralSettings>

    /** Read-modify-write in one step, so concurrent changes to different fields are not lost. */
    suspend fun update(transform: (GeneralSettings) -> GeneralSettings)
}