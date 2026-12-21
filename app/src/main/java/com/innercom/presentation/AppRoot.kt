package com.innercom.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.innercom.presentation.main.MainScreen
import com.innercom.presentation.onboarding.OnboardingScreen
import com.innercom.presentation.onboarding.OnboardingUiState
import com.innercom.presentation.onboarding.OnboardingViewModel
import org.koin.androidx.compose.koinViewModel

/** Shows the onboarding until it is completed once, then the single main screen. */
@Composable
fun AppRoot(onboardingViewModel: OnboardingViewModel = koinViewModel()) {
    val state by onboardingViewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        OnboardingUiState.Loading -> Unit
        is OnboardingUiState.Explaining ->
            OnboardingScreen(current, onboardingViewModel::onRequestResult, onboardingViewModel::onNotNow)
        OnboardingUiState.Done -> MainScreen()
    }
}