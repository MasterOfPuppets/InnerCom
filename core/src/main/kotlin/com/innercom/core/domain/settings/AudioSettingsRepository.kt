package com.innercom.core.domain.settings

import kotlinx.coroutines.flow.Flow

interface AudioSettingsRepository {

    /** Emits the defaults until the user changes any value. */
    fun observe(): Flow<AudioSettings>

    suspend fun update(settings: AudioSettings)
}
