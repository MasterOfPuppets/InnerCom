package com.innercom.core.domain.settings

import com.innercom.core.domain.feedback.TalkFeedback
import kotlinx.coroutines.flow.Flow

class ObserveFeedbackSettingsUseCase(
    private val repository: FeedbackSettingsRepository,
) {
    operator fun invoke(): Flow<FeedbackSettings> = repository.observe()
}

class UpdateFeedbackSettingsUseCase(
    private val repository: FeedbackSettingsRepository,
) {
    suspend operator fun invoke(settings: FeedbackSettings) = repository.update(settings)
}

class PreviewToneUseCase(
    private val feedback: TalkFeedback,
) {
    suspend operator fun invoke(settings: FeedbackSettings) = feedback.preview(settings)
}

class ObserveGeneralSettingsUseCase(
    private val repository: GeneralSettingsRepository,
) {
    operator fun invoke(): Flow<GeneralSettings> = repository.observe()
}

class UpdateGeneralSettingsUseCase(
    private val repository: GeneralSettingsRepository,
) {
    suspend operator fun invoke(transform: (GeneralSettings) -> GeneralSettings) = repository.update(transform)
}