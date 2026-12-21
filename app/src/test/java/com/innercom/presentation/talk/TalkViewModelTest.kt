package com.innercom.presentation.talk

import com.innercom.core.domain.audio.ApplyAudioOutputUseCase
import com.innercom.core.domain.audio.AudioCapture
import com.innercom.core.domain.audio.AudioInterruptions
import com.innercom.core.domain.audio.SkipIncomingTalkUseCase
import com.innercom.core.domain.audio.AudioOutput
import com.innercom.core.domain.audio.AudioOutputRepository
import com.innercom.core.domain.audio.AudioOutputRouter
import com.innercom.core.domain.audio.ObserveAudioOutputUseCase
import com.innercom.core.domain.audio.SelectAudioOutputUseCase
import com.innercom.core.domain.audio.AudioCodecFactory
import com.innercom.core.domain.audio.AudioDecoder
import com.innercom.core.domain.audio.AudioDeviceException
import com.innercom.core.domain.audio.AudioEncoder
import com.innercom.core.domain.audio.AudioPlayback
import com.innercom.core.domain.audio.AudioReceiver
import com.innercom.core.domain.audio.AudioTransmitter
import com.innercom.core.domain.audio.LocalAudioState
import com.innercom.core.domain.audio.ObserveActiveTalkUseCase
import com.innercom.core.domain.audio.ObserveMutedUseCase
import com.innercom.core.domain.audio.SetMutedUseCase
import com.innercom.core.domain.audio.TalkTargetSelector
import com.innercom.core.domain.audio.RunAudioReceiverUseCase
import com.innercom.core.domain.audio.RunIncomingTalkCuesUseCase
import com.innercom.core.domain.feedback.FeedbackOutput
import com.innercom.core.domain.feedback.TalkFeedback
import com.innercom.core.domain.settings.FeedbackSettings
import com.innercom.core.domain.settings.FeedbackSettingsRepository
import com.innercom.core.domain.audio.TransmitAudioUseCase
import com.innercom.core.domain.discovery.ObservePeersUseCase
import com.innercom.core.domain.discovery.PeerDiscoveryEngine
import com.innercom.core.domain.discovery.RunPeerDiscoveryUseCase
import com.innercom.core.domain.permission.LocalNetworkAccess
import com.innercom.core.domain.session.HandleAudioInterruptionsUseCase
import com.innercom.core.domain.session.IntercomRuntime
import com.innercom.core.domain.session.TalkController
import com.innercom.core.domain.discovery.PeerDirectory
import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import com.innercom.core.domain.model.Peer
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.model.PeerCapabilities
import com.innercom.core.domain.model.PeerStatus
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.domain.settings.AudioSettingsRepository
import com.innercom.core.domain.settings.NetworkSettings
import com.innercom.core.domain.settings.NetworkSettingsRepository
import com.innercom.core.domain.transport.PacketTransport
import com.innercom.core.domain.transport.ReceivedPacket
import com.innercom.core.protocol.Packet
import com.innercom.core.protocol.TalkScope
import com.innercom.data.RecordingLogger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
import kotlin.random.Random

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

    private val directory = PeerDirectory()
    private val transport = IdleTransport()
    private val localAudioState = LocalAudioState()
    private val outputRepository = InMemoryAudioOutputRepository()
    private val router = RecordingRouter()
    private var permissionGrants = 0
    private val interruptions = FakeInterruptions()
    private val feedbackOutput = GatedFeedbackOutput()
    private val alice = peer(2, "Alice")
    private val bob = peer(3, "Bob")

    @Test
    fun `nothing to talk to without peers`() {
        val viewModel = createViewModel(capture = endlessCapture())

        assertFalse(viewModel.onTalkPressed())
        assertFalse(viewModel.onTalkToEveryone())
        assertFalse(viewModel.state.value.isTransmitting)
    }

    @Test
    fun `single peer is the implicit target and pressing transmits until released`() {
        directory.publish(listOf(alice))
        val viewModel = createViewModel(capture = endlessCapture())

        assertEquals(alice.id, viewModel.state.value.target?.id)
        assertTrue(viewModel.onTalkPressed())
        assertTrue(viewModel.state.value.isTransmitting)
        assertTrue(localAudioState.transmitting.value)

        viewModel.onTalkReleased()
        assertFalse(viewModel.state.value.isTransmitting)
        assertFalse(localAudioState.transmitting.value)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `with several peers a tap chooses the target and a second tap clears it`() {
        directory.publish(listOf(alice, bob))
        val viewModel = createViewModel(capture = endlessCapture())
        assertNull(viewModel.state.value.target)
        assertFalse(viewModel.onTalkPressed())

        viewModel.onPeerClick(bob.id)
        assertEquals(bob.id, viewModel.state.value.target?.id)

        viewModel.onPeerClick(bob.id)
        assertNull(viewModel.state.value.target)
    }

    @Test
    fun `selected peer that disappears is forgotten`() {
        directory.publish(listOf(alice, bob, peer(4, "Carol")))
        val viewModel = createViewModel(capture = endlessCapture())
        viewModel.onPeerClick(bob.id)

        directory.publish(listOf(alice, peer(4, "Carol")))
        directory.publish(listOf(alice, bob, peer(4, "Carol")))

        assertNull(viewModel.state.value.target)
    }

    @Test
    fun `sliding to everyone switches a running direct talk`() {
        directory.publish(listOf(alice))
        val viewModel = createViewModel(capture = endlessCapture())
        viewModel.onTalkPressed()

        assertTrue(viewModel.onTalkToEveryone())

        assertTrue(viewModel.state.value.isTransmitting)
        assertTrue(viewModel.state.value.isTalkingToEveryone)
        viewModel.onTalkReleased()
        assertFalse(viewModel.state.value.isTransmitting)
        assertFalse(viewModel.state.value.isTalkingToEveryone)
    }

    @Test
    fun `releasing while the direct talk is still ending stops the switch to everyone`() {
        directory.publish(listOf(alice))
        val viewModel = createViewModel(capture = endlessCapture())
        viewModel.onTalkPressed()
        val endBeep = feedbackOutput.holdTones()

        viewModel.onTalkToEveryone()
        viewModel.onTalkReleased()
        endBeep.complete(Unit)

        assertFalse(viewModel.state.value.isTransmitting)
        assertFalse(viewModel.state.value.isTalkingToEveryone)
        assertFalse(localAudioState.transmitting.value)
    }

    @Test
    fun `everyone works without a selected target`() {
        directory.publish(listOf(alice, bob))
        val viewModel = createViewModel(capture = endlessCapture())

        assertTrue(viewModel.onTalkToEveryone())

        assertTrue(viewModel.state.value.isTalkingToEveryone)
    }

    @Test
    fun `muted target cannot be talked to`() {
        directory.publish(listOf(alice.copy(muted = true)))
        val viewModel = createViewModel(capture = endlessCapture())

        assertTrue(viewModel.state.value.target?.muted == true)
        assertFalse(viewModel.onTalkPressed())
    }

    @Test
    fun `incoming direct talk blocks talking and selects the speaker`() {
        directory.publish(listOf(alice, bob))
        val viewModel = createViewModel(capture = endlessCapture())

        transport.deliver(Packet.TalkStart(bob.id, 9, TalkScope.DIRECT))

        val state = viewModel.state.value
        assertEquals(IncomingTalkUi("Bob", isDirect = true), state.incoming)
        assertEquals(bob.id, state.target?.id)
        assertFalse(viewModel.onTalkPressed())
        assertFalse(viewModel.onTalkToEveryone())
    }

    @Test
    fun `muting stops listening so incoming talk no longer blocks`() {
        directory.publish(listOf(alice))
        val viewModel = createViewModel(capture = endlessCapture())

        viewModel.onMuteToggle()
        transport.deliver(Packet.TalkStart(alice.id, 9, TalkScope.GENERAL))

        assertTrue(viewModel.state.value.isMuted)
        assertTrue(localAudioState.muted.value)
        assertNull(viewModel.state.value.incoming)
        assertTrue(viewModel.onTalkPressed())
    }

    @Test
    fun `output toggle is stored and applied to the router`() {
        val viewModel = createViewModel(capture = endlessCapture())
        assertEquals(AudioOutput.SPEAKER, router.applied.last())

        viewModel.onOutputToggle()

        assertEquals(AudioOutput.EARPIECE, viewModel.state.value.output)
        assertEquals(AudioOutput.EARPIECE, router.applied.last())
    }

    @Test
    fun `a call stops the transmission and blocks talking until it ends`() {
        directory.publish(listOf(alice))
        val viewModel = createViewModel(capture = endlessCapture())
        assertTrue(viewModel.onTalkPressed())

        interruptions.callActive.value = true

        assertTrue(viewModel.state.value.isInCall)
        assertFalse(viewModel.state.value.isTransmitting)
        assertFalse(viewModel.onTalkPressed())
        assertTrue(localAudioState.isAnnouncedMuted)

        interruptions.callActive.value = false

        assertTrue(viewModel.onTalkPressed())
    }

    @Test
    fun `losing audio focus stops the transmission`() {
        directory.publish(listOf(alice))
        val viewModel = createViewModel(capture = endlessCapture())
        assertTrue(viewModel.onTalkPressed())

        interruptions.focusLosses.tryEmit(Unit)

        assertFalse(viewModel.state.value.isTransmitting)
    }

    @Test
    fun `granted microphone permission is forwarded so the service can start`() {
        createViewModel(capture = endlessCapture()).onMicrophonePermissionGranted()

        assertEquals(1, permissionGrants)
    }

    @Test
    fun `microphone failure is reported and stops transmitting`() {
        directory.publish(listOf(alice))
        val viewModel = createViewModel(capture = failingCapture())

        viewModel.onTalkPressed()

        assertFalse(viewModel.state.value.isTransmitting)
        assertEquals(TalkError.MICROPHONE_UNAVAILABLE, viewModel.state.value.error)
    }

    @Test
    fun `denied permission is reported and a new press clears it`() {
        directory.publish(listOf(alice))
        val viewModel = createViewModel(capture = endlessCapture())

        viewModel.onMicrophonePermissionDenied()
        assertEquals(TalkError.MICROPHONE_PERMISSION_DENIED, viewModel.state.value.error)

        viewModel.onTalkPressed()
        assertNull(viewModel.state.value.error)
    }

    private fun createViewModel(capture: AudioCapture): TalkViewModel {
        val identity = FixedIdentityRepository()
        val audioSettings = DefaultAudioSettingsRepository()
        val receiver = AudioReceiver(transport, NoopCodecFactory(), NoopPlayback(), { 0L }, RecordingLogger(), dispatcher)
        val transmitter = AudioTransmitter(transport, NoopCodecFactory(), capture, directory, RecordingLogger(), dispatcher)
        val feedback = TalkFeedback(DefaultFeedbackSettingsRepository(), localAudioState, feedbackOutput)
        val scope = CoroutineScope(dispatcher)
        val controller = TalkController(
            scope,
            TransmitAudioUseCase(identity, DefaultNetworkSettingsRepository(), audioSettings, transmitter, localAudioState, feedback),
            ObservePeersUseCase(directory),
            ObserveActiveTalkUseCase(receiver),
            TalkTargetSelector(),
            localAudioState,
            RecordingLogger(),
        )
        IntercomRuntime(
            scope,
            RunPeerDiscoveryUseCase(identity, DefaultNetworkSettingsRepository(), GrantedLocalNetwork, IdleDiscoveryEngine),
            RunAudioReceiverUseCase(identity, audioSettings, localAudioState, receiver),
            RunIncomingTalkCuesUseCase(receiver, feedback),
            ApplyAudioOutputUseCase(outputRepository, router),
            controller,
            HandleAudioInterruptionsUseCase(interruptions, localAudioState, controller, SkipIncomingTalkUseCase(receiver), RecordingLogger()),
            RecordingLogger(),
        ).start()
        return TalkViewModel(
            controller,
            ObserveMutedUseCase(localAudioState),
            SetMutedUseCase(localAudioState),
            ObserveAudioOutputUseCase(outputRepository),
            SelectAudioOutputUseCase(outputRepository),
            { permissionGrants++ },
        )
    }

    private fun peer(seed: Int, name: String) = Peer(
        id = DeviceId.random(Random(seed)),
        name = name,
        capabilities = PeerCapabilities.FULL,
        address = PeerAddress("10.0.0.$seed", 47820),
        status = PeerStatus.REACHABLE,
    )
    private fun endlessCapture() = object : AudioCapture {
        override fun frames(): Flow<ShortArray> = flow { awaitCancellation() }
    }

    private fun failingCapture() = object : AudioCapture {
        override fun frames(): Flow<ShortArray> = flow { throw AudioDeviceException("busy") }
    }

    private class IdleTransport : PacketTransport {
        private val packets = MutableSharedFlow<ReceivedPacket>(extraBufferCapacity = 16)

        fun deliver(packet: Packet) {
            packets.tryEmit(ReceivedPacket(packet, PeerAddress("10.0.0.9", 47820)))
        }

        override suspend fun open(preferredPort: Int) = preferredPort
        override fun incoming(): Flow<ReceivedPacket> = packets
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
        override fun abort() = Unit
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

    private class DefaultFeedbackSettingsRepository : FeedbackSettingsRepository {
        override fun observe(): Flow<FeedbackSettings> = flowOf(FeedbackSettings())
        override suspend fun update(settings: FeedbackSettings) = Unit
    }

    /** Silent; tones can be held to keep a talk busy ending, as a real end beep does for a moment. */
    private class GatedFeedbackOutput : FeedbackOutput {
        private var gate: CompletableDeferred<Unit>? = null

        fun holdTones() = CompletableDeferred<Unit>().also { gate = it }

        override suspend fun playTone(pcm: ShortArray, volume: Float) {
            gate?.await()
        }

        override fun vibrate() = Unit
    }

    private class InMemoryAudioOutputRepository : AudioOutputRepository {
        private val output = MutableStateFlow(AudioOutput.DEFAULT)
        override fun observe(): Flow<AudioOutput> = output
        override suspend fun select(output: AudioOutput) {
            this.output.value = output
        }
    }

    private class RecordingRouter : AudioOutputRouter {
        val applied = mutableListOf<AudioOutput>()
        override fun setPreferredOutput(output: AudioOutput) {
            applied += output
        }
    }

    private object GrantedLocalNetwork : LocalNetworkAccess {
        override val isGranted: StateFlow<Boolean> = MutableStateFlow(true)
        override fun refresh() = Unit
    }

    private object IdleDiscoveryEngine : PeerDiscoveryEngine {
        override suspend fun run(identity: DeviceIdentity, settings: NetworkSettings) = awaitCancellation()
    }

    private class FakeInterruptions : AudioInterruptions {
        override val callActive = MutableStateFlow(false)
        override val focusLosses = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    }
}
