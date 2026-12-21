package com.innercom.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.innercom.core.domain.settings.FeedbackSettings
import com.innercom.core.domain.settings.GeneralSettings
import com.innercom.core.domain.settings.ObserveFeedbackSettingsUseCase
import com.innercom.core.domain.settings.ObserveGeneralSettingsUseCase
import com.innercom.core.domain.settings.PreviewToneUseCase
import com.innercom.core.domain.settings.ToneStyle
import com.innercom.core.domain.settings.UpdateFeedbackSettingsUseCase
import com.innercom.core.domain.settings.UpdateGeneralSettingsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val toneVolumePercent: Int = FeedbackSettings.DEFAULT_TONE_VOLUME_PERCENT,
    val toneStyle: ToneStyle = ToneStyle.DEFAULT,
    val vibrationEnabled: Boolean = true,
    val randomNameOnLaunch: Boolean = false,
)

class SettingsViewModel(
    observeFeedbackSettings: ObserveFeedbackSettingsUseCase,
    private val updateFeedbackSettings: UpdateFeedbackSettingsUseCase,
    private val previewTone: PreviewToneUseCase,
    observeGeneralSettings: ObserveGeneralSettingsUseCase,
    private val updateGeneralSettings: UpdateGeneralSettingsUseCase,
) : ViewModel() {

    /** The slider moves continuously; the value is only stored, and previewed, when the user lets go. */
    private val draftVolume = MutableStateFlow<Int?>(null)

    private val feedback = observeFeedbackSettings()

    val state: StateFlow<SettingsUiState> = combine(feedback, observeGeneralSettings(), draftVolume, ::toUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

    fun onToneVolumeChange(percent: Int) {
        draftVolume.value = percent.coerceIn(0, MAX_VOLUME_PERCENT)
    }

    fun onToneVolumeChangeFinished() {
        val percent = draftVolume.value ?: return
        updateFeedback(preview = true) { it.copy(toneVolumePercent = percent) }
    }

    fun onVibrationChange(enabled: Boolean) {
        updateFeedback(preview = false) { it.copy(vibrationEnabled = enabled) }
    }

    fun onRandomNameOnLaunchChange(enabled: Boolean) {
        viewModelScope.launch { updateGeneralSettings { it.copy(randomNameOnLaunch = enabled) } }
    }

    private fun updateFeedback(preview: Boolean, transform: (FeedbackSettings) -> FeedbackSettings) {
        viewModelScope.launch {
            val updated = transform(feedback.first())
            updateFeedbackSettings(updated)
            draftVolume.value = null
            if (preview) previewTone(updated)
        }
    }

    private fun toUiState(feedback: FeedbackSettings, general: GeneralSettings, draft: Int?) = SettingsUiState(
        toneVolumePercent = draft ?: feedback.toneVolumePercent,
        toneStyle = feedback.toneStyle,
        vibrationEnabled = feedback.vibrationEnabled,
        randomNameOnLaunch = general.randomNameOnLaunch,
    )

    private companion object {
        const val MAX_VOLUME_PERCENT = 100
    }
}