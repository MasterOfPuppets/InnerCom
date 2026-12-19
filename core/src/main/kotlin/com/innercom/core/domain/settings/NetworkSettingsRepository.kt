package com.innercom.core.domain.settings

import kotlinx.coroutines.flow.Flow

interface NetworkSettingsRepository {

    /** Emits the defaults until the user changes any value. */
    fun observe(): Flow<NetworkSettings>

    suspend fun update(settings: NetworkSettings)
}
