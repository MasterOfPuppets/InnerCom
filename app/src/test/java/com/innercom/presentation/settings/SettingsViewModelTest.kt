package com.innercom.presentation.settings

import com.innercom.core.domain.audio.LocalAudioState
import com.innercom.core.domain.feedback.FeedbackOutput
import com.innercom.core.domain.feedback.TalkFeedback
import com.innercom.core.domain.settings.FeedbackSettings
import com.innercom.core.domain.settings.FeedbackSettingsRepository
import com.innercom.core.domain.settings.GeneralSettings
import com.innercom.core.domain.settings.GeneralSettingsRepository
import com.innercom.core.domain.settings.ObserveFeedbackSettingsUseCase
import com.innercom.core.domain.settings.ObserveGeneralSettingsUseCase
import com.innercom.core.domain.settings.PreviewToneUseCase
import com.innercom.core.domain.settings.UpdateFeedbackSettingsUseCase
import com.innercom.core.domain.settings.UpdateGeneralSettingsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val feedbackSettings = InMemoryFeedbackSettingsRepository()
    private val generalSettings = InMemoryGeneralSettingsRepository()
    private val output = CountingFeedbackOutput()
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = SettingsViewModel(
            ObserveFeedbackSettingsUseCase(feedbackSettings),
            UpdateFeedbackSettingsUseCase(feedbackSettings),
            PreviewToneUseCase(TalkFeedback(feedbackSettings, LocalAudioState(), output)),
            ObserveGeneralSettingsUseCase(generalSettings),
            UpdateGeneralSettingsUseCase(generalSettings),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `dragging the volume only shows it, letting go stores and previews it`() {
        viewModel.onToneVolumeChange(25)

        assertEquals(25, viewModel.state.value.toneVolumePercent)
        assertEquals(FeedbackSettings.DEFAULT_TONE_VOLUME_PERCENT, feedbackSettings.current.value.toneVolumePercent)
        assertEquals(0, output.tones)

        viewModel.onToneVolumeChangeFinished()

        assertEquals(25, feedbackSettings.current.value.toneVolumePercent)
        assertEquals(1, output.tones)
    }

    @Test
    fun `vibration is stored without a preview beep`() {
        viewModel.onVibrationChange(false)

        assertFalse(feedbackSettings.current.value.vibrationEnabled)
        assertFalse(viewModel.state.value.vibrationEnabled)
        assertEquals(0, output.tones)
    }

    @Test
    fun `random name on launch is stored`() {
        viewModel.onRandomNameOnLaunchChange(true)

        assertTrue(generalSettings.current.value.randomNameOnLaunch)
        assertTrue(viewModel.state.value.randomNameOnLaunch)
    }

    private class InMemoryFeedbackSettingsRepository : FeedbackSettingsRepository {
        val current = MutableStateFlow(FeedbackSettings())
        override fun observe(): Flow<FeedbackSettings> = current
        override suspend fun update(settings: FeedbackSettings) {
            current.value = settings
        }
    }

    private class InMemoryGeneralSettingsRepository : GeneralSettingsRepository {
        val current = MutableStateFlow(GeneralSettings())
        override fun observe(): Flow<GeneralSettings> = current
        override suspend fun update(transform: (GeneralSettings) -> GeneralSettings) {
            current.value = transform(current.value)
        }
    }

    private class CountingFeedbackOutput : FeedbackOutput {
        var tones = 0
        override suspend fun playTone(pcm: ShortArray, volume: Float) {
            tones++
        }
        override fun vibrate() = Unit
    }
}