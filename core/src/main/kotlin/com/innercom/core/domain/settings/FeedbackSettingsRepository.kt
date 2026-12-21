package com.innercom.core.domain.settings

import kotlinx.coroutines.flow.Flow

interface FeedbackSettingsRepository {

    /** Emits the defaults until the user changes any value. */
    fun observe(): Flow<FeedbackSettings>

    suspend fun update(settings: FeedbackSettings)
}