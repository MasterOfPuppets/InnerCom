package com.innercom.core.domain.feedback

import com.innercom.core.domain.audio.IncomingTalk
import com.innercom.core.domain.audio.LocalAudioState
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.settings.FeedbackSettings
import com.innercom.core.domain.settings.FeedbackSettingsRepository
import com.innercom.core.protocol.TalkScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class TalkFeedbackTest {

    private val output = RecordingFeedbackOutput()
    private val localAudioState = LocalAudioState()
    private val talk = IncomingTalk(DeviceId.random(Random(1)), TalkScope.GENERAL)

    @Test
    fun `own talk beeps and vibrates at start and end`() = runTest {
        val feedback = feedback()

        feedback.onOwnTalkStarting()
        feedback.onOwnTalkFinished()

        assertEquals(listOf(FeedbackEvent.OWN_TALK_START, FeedbackEvent.OWN_TALK_END), output.tones)
        assertEquals(2, output.vibrations)
    }

    @Test
    fun `muting silences beeps but keeps vibration`() = runTest {
        localAudioState.setMuted(true)

        feedback().onOwnTalkStarting()

        assertEquals(emptyList<FeedbackEvent>(), output.tones)
        assertEquals(1, output.vibrations)
    }

    @Test
    fun `preview plays even when muted, at the given settings`() = runTest {
        localAudioState.setMuted(true)

        feedback().preview(FeedbackSettings(toneVolumePercent = 30))

        assertEquals(listOf(FeedbackEvent.INCOMING_TALK_START), output.tones)
    }

    @Test
    fun `no beeps during a call`() = runTest {
        localAudioState.setInCall(true)

        feedback().onOwnTalkStarting()

        assertEquals(emptyList<FeedbackEvent>(), output.tones)
    }

    @Test
    fun `settings can disable vibration and beeps`() = runTest {
        feedback(FeedbackSettings(toneVolumePercent = 0, vibrationEnabled = false)).onOwnTalkStarting()

        assertEquals(emptyList<FeedbackEvent>(), output.tones)
        assertEquals(0, output.vibrations)
    }

    @Test
    fun `incoming talk beeps when it starts and ends`() = runTest {
        val activeTalk = MutableStateFlow<IncomingTalk?>(null)
        backgroundScope.launch { feedback().signalIncomingTalks(activeTalk) }
        runCurrent()

        activeTalk.value = talk
        runCurrent()
        activeTalk.value = null
        runCurrent()

        assertEquals(listOf(FeedbackEvent.INCOMING_TALK_START, FeedbackEvent.INCOMING_TALK_END), output.tones)
    }

    @Test
    fun `talk cut short by muting gets no end beep`() = runTest {
        val activeTalk = MutableStateFlow<IncomingTalk?>(null)
        backgroundScope.launch { feedback().signalIncomingTalks(activeTalk) }
        activeTalk.value = talk
        runCurrent()

        localAudioState.setMuted(true)
        activeTalk.value = null
        runCurrent()

        assertEquals(listOf(FeedbackEvent.INCOMING_TALK_START), output.tones)
    }

    private fun feedback(settings: FeedbackSettings = FeedbackSettings()) =
        TalkFeedback(FixedFeedbackSettings(settings), localAudioState, output)

    private class FixedFeedbackSettings(private val settings: FeedbackSettings) : FeedbackSettingsRepository {
        override fun observe(): Flow<FeedbackSettings> = flowOf(settings)
        override suspend fun update(settings: FeedbackSettings) = Unit
    }

    /** Identifies tones by matching them against the synthesizer output. */
    private class RecordingFeedbackOutput : FeedbackOutput {
        val tones = mutableListOf<FeedbackEvent>()
        var vibrations = 0

        override suspend fun playTone(pcm: ShortArray, volume: Float) {
            tones += FeedbackEvent.entries.first { ToneSynthesizer.synthesize(FeedbackSettings().toneStyle, it).contentEquals(pcm) }
        }

        override fun vibrate() {
            vibrations++
        }
    }
}