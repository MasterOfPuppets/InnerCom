package com.innercom.core.domain.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class InMemoryGeneralSettingsRepository(initial: GeneralSettings = GeneralSettings()) : GeneralSettingsRepository {
    val current = MutableStateFlow(initial)

    override fun observe(): Flow<GeneralSettings> = current

    override suspend fun update(transform: (GeneralSettings) -> GeneralSettings) {
        current.value = transform(current.value)
    }
}