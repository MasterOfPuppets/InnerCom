package com.innercom.core.domain.audio

import com.innercom.core.domain.discovery.PeerDirectory
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.Peer
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.model.PeerCapabilities
import com.innercom.core.domain.model.PeerStatus
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.domain.settings.NetworkSettings
import com.innercom.core.protocol.Packet
import com.innercom.core.protocol.TalkScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class AudioTransmitterTest {

    private val senderId = DeviceId.random(Random(1))
    private val listener = peer(2, PeerStatus.REACHABLE)
    private val otherListener = peer(3, PeerStatus.CONNECTING)
    private val incompatible = peer(4, PeerStatus.INCOMPATIBLE)
    private val tv = peer(5, PeerStatus.REACHABLE, PeerCapabilities.RECEIVE_ONLY)
    private val mute = peer(6, PeerStatus.REACHABLE, PeerCapabilities(canTransmit = true, canReceive = false))
    private val muted = peer(7, PeerStatus.REACHABLE).copy(muted = true)
    private val transport = RecordingTransport()
    private val directory = PeerDirectory().apply { publish(listOf(listener, otherListener, incompatible, tv, mute, muted)) }

    @Test
    fun `general talk reaches every compatible receiver`() = runTest {
        transmit(TalkTarget.Everyone)

        val recipients = transport.sent.map { it.second }.toSet()
        assertEquals(setOf(listener.address, otherListener.address, tv.address), recipients)
    }

    @Test
    fun `sends repeated start, numbered frames and repeated end`() = runTest {
        transmit(TalkTarget.Direct(listener.id))

        val packets = transport.sent.map { it.first }
        val repetitions = NetworkSettings().controlPacketRepetitions
        assertEquals(repetitions, packets.count { it is Packet.TalkStart && it.scope == TalkScope.DIRECT })
        assertEquals(listOf(0, 1, 2), packets.filterIsInstance<Packet.Audio>().map { it.frameIndex })
        assertEquals(repetitions, packets.count { it is Packet.TalkEnd })
        assertTrue(packets.last() is Packet.TalkEnd)
    }

    @Test
    fun `direct talk reaches only the selected peer`() = runTest {
        transmit(TalkTarget.Direct(listener.id))

        assertEquals(setOf(listener.address), transport.sent.map { it.second }.toSet())
    }

    @Test
    fun `all packets of one transmission share a talk id`() = runTest {
        transmit(TalkTarget.Everyone)

        val talkIds = transport.sent.map { it.first }.map {
            when (it) {
                is Packet.TalkStart -> it.talkId
                is Packet.Audio -> it.talkId
                is Packet.TalkEnd -> it.talkId
                else -> error("Unexpected $it")
            }
        }
        assertEquals(1, talkIds.toSet().size)
    }

    private suspend fun kotlinx.coroutines.test.TestScope.transmit(target: TalkTarget) {
        AudioTransmitter(
            transport = transport,
            codecFactory = FakeCodecFactory(),
            capture = FakeCapture(listOf(10, 11, 12)),
            directory = directory,
            logger = SilentLogger,
            dispatcher = UnconfinedTestDispatcher(testScheduler),
        ).transmit(senderId, target, AudioSettings(), NetworkSettings())
    }

    private fun peer(seed: Int, status: PeerStatus, capabilities: PeerCapabilities = PeerCapabilities.FULL) = Peer(
        id = DeviceId.random(Random(seed)),
        name = "peer$seed",
        capabilities = capabilities,
        address = PeerAddress("10.0.0.$seed", 47820),
        status = status,
    )
}
