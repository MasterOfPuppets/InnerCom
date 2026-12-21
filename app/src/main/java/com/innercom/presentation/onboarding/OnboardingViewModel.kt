package com.innercom.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.innercom.core.domain.permission.BatteryOptimization
import com.innercom.core.domain.permission.LocalNetworkAccess
import com.innercom.core.domain.settings.ObserveGeneralSettingsUseCase
import com.innercom.core.domain.settings.UpdateGeneralSettingsUseCase
import com.innercom.service.MicrophonePermissionListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface OnboardingUiState {
    data object Loading : OnboardingUiState

    data class Explaining(val step: OnboardingStep, val position: Int, val count: Int) : OnboardingUiState

    data object Done : OnboardingUiState
}

class OnboardingViewModel(
    private val observeGeneralSettings: ObserveGeneralSettingsUseCase,
    private val updateGeneralSettings: UpdateGeneralSettingsUseCase,
    private val requirements: OnboardingRequirements,
    private val localNetworkAccess: LocalNetworkAccess,
    private val batteryOptimization: BatteryOptimization,
    private val microphonePermissionListener: MicrophonePermissionListener,
) : ViewModel() {

    private val mutableState = MutableStateFlow<OnboardingUiState>(OnboardingUiState.Loading)
    val state: StateFlow<OnboardingUiState> = mutableState.asStateFlow()

    private var steps = emptyList<OnboardingStep>()
    private var index = 0

    init {
        viewModelScope.launch { start() }
    }

    /** Called with the outcome of the system request; refused permissions are asked again where they are used. */
    fun onRequestResult(granted: Boolean) {
        val step = currentStep() ?: return
        refreshAfter(step, granted)
        next()
    }

    fun onNotNow() {
        next()
    }

    private suspend fun start() {
        if (observeGeneralSettings().first().onboardingCompleted) {
            mutableState.value = OnboardingUiState.Done
            return
        }
        steps = OnboardingStep.entries.filter(requirements::isNeeded)
        show()
    }

    private fun refreshAfter(step: OnboardingStep, granted: Boolean) {
        when (step) {
            OnboardingStep.LOCAL_NETWORK -> localNetworkAccess.refresh()
            OnboardingStep.MICROPHONE -> if (granted) microphonePermissionListener.onMicrophonePermissionGranted()
            OnboardingStep.NOTIFICATIONS -> Unit
            OnboardingStep.BATTERY -> batteryOptimization.refresh()
        }
    }

    private fun next() {
        index++
        show()
    }

    private fun show() {
        val step = currentStep() ?: return finish()
        mutableState.value = OnboardingUiState.Explaining(step, position = index + 1, count = steps.size)
    }

    private fun currentStep() = steps.getOrNull(index)

    private fun finish() {
        mutableState.value = OnboardingUiState.Done
        viewModelScope.launch { updateGeneralSettings { it.copy(onboardingCompleted = true) } }
    }
}