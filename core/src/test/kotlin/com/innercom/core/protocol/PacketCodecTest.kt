package com.innercom.core.protocol

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.PeerCapabilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PacketCodecTest {

    private val sender = DeviceId.parse("123e4567-e89b-42d3-a456-426614174000")!!

    @Test
    fun `announce round trips with unicode name`() {
        assertRoundTrip(Packet.Announce(sender, "Rádio Ção 📻", PeerCapabilities.FULL, 47820))
    }

    @Test
    fun `announce round trips the muted flag alongside capabilities`() {
        val muted = Packet.Announce(sender, "ab", PeerCapabilities.RECEIVE_ONLY, 47820, muted = true)

        assertRoundTrip(muted)
    }

    @Test
    fun `heartbeat round trips`() {
        assertRoundTrip(Packet.Heartbeat(sender))
    }

    @Test
    fun `goodbye round trips`() {
        assertRoundTrip(Packet.Goodbye(sender))
    }

    @Test
    fun `talk start round trips for every scope`() {
        TalkScope.entries.forEach { assertRoundTrip(Packet.TalkStart(sender, talkId = -7, scope = it)) }
    }

    @Test
    fun `audio round trips with unsigned counters`() {
        assertRoundTrip(Packet.Audio(sender, talkId = Int.MIN_VALUE, frameIndex = -1, opusFrame = byteArrayOf(1, 2, 3)))
    }

    @Test
    fun `talk end round trips`() {
        assertRoundTrip(Packet.TalkEnd(sender, talkId = 42))
    }

    @Test
    fun `header matches documented layout`() {
        val bytes = PacketCodec.encode(Packet.Heartbeat(sender))

        assertEquals(ProtocolSpec.HEADER_SIZE_BYTES, bytes.size)
        assertEquals(listOf(0x49, 0x43, 1, 2, 0, 0), bytes.take(6).map { it.toInt() and 0xFF })
        assertEquals(0x12, bytes[6].toInt() and 0xFF)
        assertEquals(0x00, bytes[21].toInt() and 0xFF)
    }

    @Test
    fun `audio packet fits in max packet size`() {
        val frame = ByteArray(AudioFormat.MAX_OPUS_FRAME_BYTES)
        val bytes = PacketCodec.encode(Packet.Audio(sender, 1, 1, frame))

        assertTrue(bytes.size <= ProtocolSpec.MAX_PACKET_SIZE_BYTES)
    }

    @Test
    fun `decode ignores trailing bytes for forward compatibility`() {
        val packet = Packet.TalkEnd(sender, 9)
        val bytes = PacketCodec.encode(packet) + byteArrayOf(9, 9, 9)

        assertEquals(DecodeResult.Success(packet), PacketCodec.decode(bytes))
    }

    @Test
    fun `decode honours explicit length`() {
        val packet = Packet.Heartbeat(sender)
        val buffer = PacketCodec.encode(packet).copyOf(ProtocolSpec.MAX_PACKET_SIZE_BYTES)

        assertEquals(DecodeResult.Success(packet), PacketCodec.decode(buffer, ProtocolSpec.HEADER_SIZE_BYTES))
    }

    @Test
    fun `decode rejects foreign magic`() {
        val bytes = heartbeatBytes().also { it[0] = 0x00 }

        assertFailure(DecodeError.NOT_INNERCOM, bytes)
    }

    @Test
    fun `decode rejects other versions`() {
        val bytes = heartbeatBytes().also { it[2] = 2 }

        assertFailure(DecodeError.UNSUPPORTED_VERSION, bytes)
    }

    @Test
    fun `decode rejects unknown type`() {
        val bytes = heartbeatBytes().also { it[3] = 99 }

        assertFailure(DecodeError.UNKNOWN_TYPE, bytes)
    }

    @Test
    fun `decode rejects flags it does not understand`() {
        val bytes = heartbeatBytes().also { it[4] = 1 }

        assertFailure(DecodeError.UNSUPPORTED_FLAGS, bytes)
    }

    @Test
    fun `decode reports truncated packets`() {
        val bytes = PacketCodec.encode(Packet.TalkEnd(sender, 1))

        assertFailure(DecodeError.TRUNCATED, bytes.copyOf(bytes.size - 1))
        assertFailure(DecodeError.TRUNCATED, ByteArray(0))
    }

    @Test
    fun `decode rejects invalid utf8 names`() {
        val bytes = PacketCodec.encode(Packet.Announce(sender, "ab", PeerCapabilities.FULL, 1))
        bytes[bytes.size - 1] = 0xFF.toByte()

        assertFailure(DecodeError.MALFORMED, bytes)
    }

    @Test
    fun `decode rejects unknown talk scope`() {
        val bytes = PacketCodec.encode(Packet.TalkStart(sender, 1, TalkScope.GENERAL))
        bytes[bytes.size - 1] = 7

        assertFailure(DecodeError.MALFORMED, bytes)
    }

    @Test
    fun `decode rejects empty audio frame`() {
        val bytes = PacketCodec.encode(Packet.Audio(sender, 1, 1, byteArrayOf(5)))
        val withoutFrame = bytes.copyOf(bytes.size - 1).also {
            it[it.size - 1] = 0
            it[it.size - 2] = 0
        }

        assertFailure(DecodeError.MALFORMED, withoutFrame)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `announce rejects names longer than limit`() {
        Packet.Announce(sender, "x".repeat(ProtocolSpec.MAX_DEVICE_NAME_BYTES + 1), PeerCapabilities.FULL, 1)
    }

    private fun heartbeatBytes() = PacketCodec.encode(Packet.Heartbeat(sender))

    private fun assertRoundTrip(packet: Packet) {
        assertEquals(DecodeResult.Success(packet), PacketCodec.decode(PacketCodec.encode(packet)))
    }

    private fun assertFailure(expected: DecodeError, bytes: ByteArray) {
        assertEquals(DecodeResult.Failure(expected), PacketCodec.decode(bytes))
    }
}
