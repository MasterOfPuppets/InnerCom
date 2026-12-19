package com.innercom.presentation.talk

import com.innercom.core.domain.audio.AudioCapture
import com.innercom.core.domain.audio.AudioCodecFactory
import com.innercom.core.domain.audio.AudioDecoder
import com.innercom.core.domain.audio.AudioDeviceException
import com.innercom.core.domain.audio.AudioEncoder
import com.innercom.core.domain.audio.AudioPlayback
import com.innercom.core.domain.audio.AudioReceiver
import com.innercom.core.domain.audio.AudioTransmitter
import com.innercom.core.domain.audio.ObserveActiveSpeakerUseCase
import com.innercom.core.domain.audio.RunAudioReceiverUseCase
import com.innercom.core.domain.audio.TransmitAudioUseCase
import com.innercom.core.domain.discovery.ObservePeersUseCase
import com.innercom.core.domain.discovery.PeerDirectory
import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.domain.settings.AudioSettingsRepository
import com.innercom.core.domain.settings.NetworkSettings
import com.innercom.core.domain.settings.NetworkSettingsRepository
import com.innercom.core.domain.transport.PacketTransport
import com.innercom.core.domain.transport.ReceivedPacket
import com.innercom.core.protocol.Packet
import com.innercom.data.RecordingLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TalkViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `pressing transmits until released`() {
        val viewModel = createViewModel(capture = endlessCapture())

        viewModel.onTalkPressed()
        assertTrue(viewModel.state.value.isTransmitting)

        viewModel.onTalkReleased()
        assertFalse(viewModel.state.value.isTransmitting)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `microphone failure is reported and stops transmitting`() {
        val viewModel = createViewModel(capture = failingCapture())

        viewModel.onTalkPressed()

        assertFalse(viewModel.state.value.isTransmitting)
        assertEquals(TalkError.MICROPHONE_UNAVAILABLE, viewModel.state.value.error)
    }

    @Test
    fun `denied permission is reported`() {
        val viewModel = createViewModel(capture = endlessCapture())

        viewModel.onMicrophonePermissionDenied()

        assertEquals(TalkError.MICROPHONE_PERMISSION_DENIED, viewModel.state.value.error)
    }

    @Test
    fun `new press clears a previous error`() {
        val viewModel = createViewModel(capture = endlessCapture())
        viewModel.onMicrophonePermissionDenied()

        viewModel.onTalkPressed()

        assertNull(viewModel.state.value.error)
    }

    private fun createViewModel(capture: AudioCapture): TalkViewModel {
        val transport = IdleTransport()
        val identity = FixedIdentityRepository()
        val audioSettings = DefaultAudioSettingsRepository()
        val directory = PeerDirectory()
        val receiver = AudioReceiver(transport, NoopCodecFactory(), NoopPlayback(), { 0L }, RecordingLogger(), dispatcher)
        val transmitter = AudioTransmitter(transport, NoopCodecFactory(), capture, directory, dispatcher)
        return TalkViewModel(
            TransmitAudioUseCase(identity, DefaultNetworkSettingsRepository(), audioSettings, transmitter),
            RunAudioReceiverUseCase(identity, audioSettings, receiver),
            ObserveActiveSpeakerUseCase(receiver),
            ObservePeersUseCase(directory),
            RecordingLogger(),
        )
    }

    private fun endlessCapture() = object : AudioCapture {
        override fun frames(): Flow<ShortArray> = flow { awaitCancellation() }
    }

    private fun failingCapture() = object : AudioCapture {
        override fun frames(): Flow<ShortArray> = flow { throw AudioDeviceException("busy") }
    }

    private class IdleTransport : PacketTransport {
        override suspend fun open(preferredPort: Int) = preferredPort
        override fun incoming(): Flow<ReceivedPacket> = emptyFlow()
        override suspend fun send(packet: Packet, to: PeerAddress) = true
        override suspend fun broadcast(packet: Packet, port: Int) = true
        override fun close() = Unit
    }

    private class NoopCodecFactory : AudioCodecFactory {
        override fun createEncoder(settings: AudioSettings) = object : AudioEncoder {
            override fun encode(pcm: ShortArray) = byteArrayOf(0)
            override fun close() = Unit
        }

        override fun createDecoder() = object : AudioDecoder {
            override fun decode(frame: ByteArray) = ShortArray(0)
            override fun conceal() = ShortArray(0)
            override fun recover(nextFrame: ByteArray) = ShortArray(0)
            override fun close() = Unit
        }
    }

    private class NoopPlayback : AudioPlayback {
        override fun start() = Unit
        override suspend fun write(pcm: ShortArray) = Unit
        override fun stop() = Unit
        override fun close() = Unit
    }

    private class FixedIdentityRepository : DeviceIdentityRepository {
        override fun observe(): Flow<DeviceIdentity> = flowOf(DeviceIdentity(DeviceId.random(), "Brave Marconi"))
        override suspend fun initialize(newId: () -> DeviceId, newName: () -> String) = Unit
        override suspend fun rename(name: String) = Unit
    }

    private class DefaultNetworkSettingsRepository : NetworkSettingsRepository {
        override fun observe(): Flow<NetworkSettings> = flowOf(NetworkSettings())
        override suspend fun update(settings: NetworkSettings) = Unit
    }

    private class DefaultAudioSettingsRepository : AudioSettingsRepository {
        override fun observe(): Flow<AudioSettings> = flowOf(AudioSettings())
        override suspend fun update(settings: AudioSettings) = Unit
    }
}
