package com.innercom.presentation.onboarding

import com.innercom.core.domain.permission.BatteryOptimization
import com.innercom.core.domain.permission.LocalNetworkAccess
import com.innercom.core.domain.settings.GeneralSettings
import com.innercom.core.domain.settings.GeneralSettingsRepository
import com.innercom.core.domain.settings.ObserveGeneralSettingsUseCase
import com.innercom.core.domain.settings.UpdateGeneralSettingsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private val settings = InMemoryGeneralSettingsRepository()
    private val localNetwork = CountingLocalNetworkAccess()
    private val battery = CountingBatteryOptimization()
    private var microphoneGrants = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `completed onboarding is not shown again`() {
        settings.current.value = GeneralSettings(onboardingCompleted = true)

        assertEquals(OnboardingUiState.Done, createViewModel(needed = OnboardingStep.entries.toSet()).state.value)
    }

    @Test
    fun `only needed steps are shown, in order`() {
        val viewModel = createViewModel(needed = setOf(OnboardingStep.MICROPHONE, OnboardingStep.BATTERY))

        assertEquals(OnboardingUiState.Explaining(OnboardingStep.MICROPHONE, 1, 2), viewModel.state.value)
        viewModel.onNotNow()
        assertEquals(OnboardingUiState.Explaining(OnboardingStep.BATTERY, 2, 2), viewModel.state.value)
    }

    @Test
    fun `finishing the last step completes and remembers the onboarding`() {
        val viewModel = createViewModel(needed = setOf(OnboardingStep.BATTERY))

        viewModel.onRequestResult(granted = true)

        assertEquals(OnboardingUiState.Done, viewModel.state.value)
        assertTrue(settings.current.value.onboardingCompleted)
        assertEquals(1, battery.refreshes)
    }

    @Test
    fun `nothing to ask completes at once`() {
        val viewModel = createViewModel(needed = emptySet())

        assertEquals(OnboardingUiState.Done, viewModel.state.value)
        assertTrue(settings.current.value.onboardingCompleted)
    }

    @Test
    fun `granted microphone lets the service start, refused does not`() {
        val viewModel = createViewModel(needed = setOf(OnboardingStep.MICROPHONE))

        viewModel.onRequestResult(granted = false)

        assertEquals(0, microphoneGrants)

        val granting = createViewModelAfterReset(needed = setOf(OnboardingStep.MICROPHONE))
        granting.onRequestResult(granted = true)

        assertEquals(1, microphoneGrants)
    }

    @Test
    fun `local network result refreshes the access state`() {
        createViewModel(needed = setOf(OnboardingStep.LOCAL_NETWORK)).onRequestResult(granted = true)

        assertEquals(1, localNetwork.refreshes)
    }

    private fun createViewModelAfterReset(needed: Set<OnboardingStep>): OnboardingViewModel {
        settings.current.value = GeneralSettings()
        return createViewModel(needed)
    }

    private fun createViewModel(needed: Set<OnboardingStep>) = OnboardingViewModel(
        ObserveGeneralSettingsUseCase(settings),
        UpdateGeneralSettingsUseCase(settings),
        { it in needed },
        localNetwork,
        battery,
        { microphoneGrants++ },
    )

    private class InMemoryGeneralSettingsRepository : GeneralSettingsRepository {
        val current = MutableStateFlow(GeneralSettings())
        override fun observe(): Flow<GeneralSettings> = current
        override suspend fun update(transform: (GeneralSettings) -> GeneralSettings) {
            current.value = transform(current.value)
        }
    }

    private class CountingLocalNetworkAccess : LocalNetworkAccess {
        var refreshes = 0
        override val isGranted: StateFlow<Boolean> = MutableStateFlow(false)
        override fun refresh() {
            refreshes++
        }
    }

    private class CountingBatteryOptimization : BatteryOptimization {
        var refreshes = 0
        override val isRestricting: StateFlow<Boolean> = MutableStateFlow(true)
        override fun refresh() {
            refreshes++
        }
    }
}