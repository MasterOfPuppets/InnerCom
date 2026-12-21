package com.innercom.core.domain.audio

import com.innercom.core.domain.audio.FakeCodecFactory.Companion.CONCEALED
import com.innercom.core.domain.audio.FakeCodecFactory.Companion.RECOVERED
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.domain.transport.ReceivedPacket
import com.innercom.core.protocol.Packet
import com.innercom.core.protocol.TalkScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class AudioReceiverTest {

    private val ownId = DeviceId.random(Random(1))
    private val alice = DeviceId.random(Random(2))
    private val bob = DeviceId.random(Random(3))
    private val transport = RecordingTransport()
    private val playback = RecordingPlayback()
    private val codecs = FakeCodecFactory()
    private lateinit var receiver: AudioReceiver
    private lateinit var receiving: Job

    @Test
    fun `plays a complete transmission in order and finishes`() = runReceiverTest {
        talk(alice, talkId = 7, frames = listOf(0 to 10, 2 to 12, 1 to 11, 3 to 13))

        advanceTimeBy(1_000)

        assertEquals(listOf(10, 11, 12, 13), playback.written)
        assertEquals(1, playback.stops)
        assertNull(receiver.activeTalk.value)
    }

    @Test
    fun `exposes the active speaker while receiving`() = runReceiverTest {
        receive(Packet.TalkStart(alice, 7, TalkScope.GENERAL))

        assertEquals(alice, receiver.activeTalk.value?.speakerId)
    }

    @Test
    fun `direct talk is exposed as direct`() = runReceiverTest {
        receive(Packet.TalkStart(alice, 7, TalkScope.DIRECT))

        assertEquals(IncomingTalk(alice, TalkScope.DIRECT), receiver.activeTalk.value)
    }

    @Test
    fun `late talk start corrects the scope of a stream started by audio`() = runReceiverTest {
        receive(Packet.Audio(alice, 7, 0, byteArrayOf(10)))
        assertEquals(TalkScope.GENERAL, receiver.activeTalk.value?.scope)

        receive(Packet.TalkStart(alice, 7, TalkScope.DIRECT))

        assertEquals(TalkScope.DIRECT, receiver.activeTalk.value?.scope)
    }

    @Test
    fun `missing frame is rebuilt from fec of the next one`() = runReceiverTest {
        talk(alice, talkId = 7, frames = listOf(0 to 10, 2 to 12))

        advanceTimeBy(1_000)

        assertEquals(listOf(10, RECOVERED, 12), playback.written)
    }

    @Test
    fun `second speaker is ignored while the first talks`() = runReceiverTest {
        receive(Packet.TalkStart(alice, 7, TalkScope.GENERAL))
        receive(Packet.TalkStart(bob, 8, TalkScope.GENERAL))
        receive(Packet.Audio(bob, 8, 0, byteArrayOf(99)))

        assertEquals(alice, receiver.activeTalk.value?.speakerId)
        assertEquals(1, codecs.decodersCreated)
    }

    @Test
    fun `silent stream without end times out with concealment`() = runReceiverTest {
        receive(Packet.Audio(alice, 7, 0, byteArrayOf(10)))

        advanceTimeBy(AudioSettings().streamTimeoutMillis + 200)

        assertEquals(10, playback.written.first())
        assertTrue(CONCEALED in playback.written)
        assertNull(receiver.activeTalk.value)
    }

    @Test
    fun `repeated control packets of a finished talk do not restart it`() = runReceiverTest {
        talk(alice, talkId = 7, frames = listOf(0 to 10))
        advanceTimeBy(1_000)

        receive(Packet.TalkStart(alice, 7, TalkScope.GENERAL))
        receive(Packet.TalkEnd(alice, 7))

        assertNull(receiver.activeTalk.value)
        assertEquals(1, codecs.decodersCreated)
    }

    @Test
    fun `talk cut short by a pause is aborted and not rejoined, the next one plays`() = runReceiverTest {
        receive(Packet.TalkStart(alice, 7, TalkScope.GENERAL))
        (0..5).forEach { receive(Packet.Audio(alice, 7, it, byteArrayOf(10))) }
        advanceTimeBy(200)

        restartReceiver()
        receive(Packet.Audio(alice, 7, 6, byteArrayOf(10)))

        assertEquals(1, playback.aborts)
        assertNull(receiver.activeTalk.value)

        receive(Packet.TalkStart(alice, 8, TalkScope.GENERAL))
        assertEquals(alice, receiver.activeTalk.value?.speakerId)
    }

    @Test
    fun `skipped talk is aborted, marked interrupted and not rejoined, the next one plays`() = runReceiverTest {
        receive(Packet.TalkStart(alice, 7, TalkScope.GENERAL))
        (0..5).forEach { receive(Packet.Audio(alice, 7, it, byteArrayOf(10))) }
        advanceTimeBy(200)

        receiver.skipCurrentTalk()
        receive(Packet.Audio(alice, 7, 6, byteArrayOf(10)))
        advanceTimeBy(40)

        assertEquals(1, playback.aborts)
        assertNull(receiver.activeTalk.value)
        assertTrue(receiver.lastTalkWasInterrupted)

        receive(Packet.TalkStart(alice, 8, TalkScope.GENERAL))
        assertEquals(alice, receiver.activeTalk.value?.speakerId)
    }

    @Test
    fun `own packets are ignored`() = runReceiverTest {
        receive(Packet.TalkStart(ownId, 7, TalkScope.GENERAL))

        assertNull(receiver.activeTalk.value)
    }

    private suspend fun TestScope.talk(sender: DeviceId, talkId: Int, frames: List<Pair<Int, Int>>) {
        receive(Packet.TalkStart(sender, talkId, TalkScope.GENERAL))
        frames.forEach { (index, value) -> receive(Packet.Audio(sender, talkId, index, byteArrayOf(value.toByte()))) }
        receive(Packet.TalkEnd(sender, talkId))
    }

    private suspend fun TestScope.receive(packet: Packet) {
        transport.incomingPackets.emit(ReceivedPacket(packet, PeerAddress("10.0.0.2", 47820)))
        runCurrent()
    }

    private fun runReceiverTest(block: suspend TestScope.() -> Unit) = runTest {
        receiver = AudioReceiver(
            transport = transport,
            codecFactory = codecs,
            playback = playback,
            clock = { testScheduler.currentTime },
            logger = SilentLogger,
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        receiving = backgroundScope.launch { receiver.run(ownId, AudioSettings()) }
        runCurrent()
        block()
    }

    private fun TestScope.restartReceiver() {
        receiving.cancel()
        runCurrent()
        receiving = backgroundScope.launch { receiver.run(ownId, AudioSettings()) }
        runCurrent()
    }
}
