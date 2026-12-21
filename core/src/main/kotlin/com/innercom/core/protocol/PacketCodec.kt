package com.innercom.core.protocol

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.PeerCapabilities

/** Encodes and decodes packets in the wire format described in docs/protocol.md. */
object PacketCodec {

    private const val NO_FLAGS = 0
    private const val RESERVED = 0

    fun encode(packet: Packet): ByteArray {
        val writer = ByteWriter()
        writeHeader(writer, PacketType.of(packet), packet.senderId)
        writePayload(writer, packet)
        return writer.toByteArray()
    }

    fun decode(data: ByteArray, length: Int = data.size): DecodeResult {
        require(length in 0..data.size) { "Length $length exceeds buffer size ${data.size}" }
        return try {
            decodeFrom(ByteReader(data, length))
        } catch (_: TruncatedPacketException) {
            DecodeResult.Failure(DecodeError.TRUNCATED)
        }
    }

    private fun writeHeader(writer: ByteWriter, type: PacketType, senderId: DeviceId) {
        writer.writeByte(ProtocolSpec.MAGIC_FIRST_BYTE)
        writer.writeByte(ProtocolSpec.MAGIC_SECOND_BYTE)
        writer.writeByte(ProtocolSpec.VERSION)
        writer.writeByte(type.code)
        writer.writeByte(NO_FLAGS)
        writer.writeByte(RESERVED)
        writer.writeLong(senderId.mostSignificantBits)
        writer.writeLong(senderId.leastSignificantBits)
    }

    private fun writePayload(writer: ByteWriter, packet: Packet) {
        when (packet) {
            is Packet.Announce -> writeAnnounce(writer, packet)
            is Packet.Heartbeat, is Packet.Goodbye -> Unit
            is Packet.TalkStart -> writeTalkStart(writer, packet)
            is Packet.Audio -> writeAudio(writer, packet)
            is Packet.TalkEnd -> writer.writeInt(packet.talkId)
        }
    }

    private fun writeAnnounce(writer: ByteWriter, packet: Packet.Announce) {
        val nameBytes = packet.deviceName.encodeToByteArray()
        writer.writeByte(packet.capabilities.toBitmask() or mutedBit(packet.muted))
        writer.writeShort(packet.port)
        writer.writeByte(nameBytes.size)
        writer.writeBytes(nameBytes)
    }

    private fun writeTalkStart(writer: ByteWriter, packet: Packet.TalkStart) {
        writer.writeInt(packet.talkId)
        writer.writeByte(packet.scope.code)
    }

    private fun writeAudio(writer: ByteWriter, packet: Packet.Audio) {
        writer.writeInt(packet.talkId)
        writer.writeInt(packet.frameIndex)
        writer.writeShort(packet.opusFrame.size)
        writer.writeBytes(packet.opusFrame)
    }

    private fun decodeFrom(reader: ByteReader): DecodeResult {
        if (!hasMagic(reader)) return failure(DecodeError.NOT_INNERCOM)
        if (reader.readUnsignedByte() != ProtocolSpec.VERSION) return failure(DecodeError.UNSUPPORTED_VERSION)
        val type = PacketType.fromCode(reader.readUnsignedByte()) ?: return failure(DecodeError.UNKNOWN_TYPE)
        if (reader.readUnsignedByte() != NO_FLAGS) return failure(DecodeError.UNSUPPORTED_FLAGS)
        reader.readUnsignedByte()
        val senderId = DeviceId(reader.readLong(), reader.readLong())
        return decodePayload(reader, type, senderId)
    }

    private fun hasMagic(reader: ByteReader): Boolean =
        reader.readUnsignedByte() == ProtocolSpec.MAGIC_FIRST_BYTE &&
            reader.readUnsignedByte() == ProtocolSpec.MAGIC_SECOND_BYTE

    private fun decodePayload(reader: ByteReader, type: PacketType, senderId: DeviceId): DecodeResult =
        when (type) {
            PacketType.ANNOUNCE -> decodeAnnounce(reader, senderId)
            PacketType.HEARTBEAT -> success(Packet.Heartbeat(senderId))
            PacketType.GOODBYE -> success(Packet.Goodbye(senderId))
            PacketType.TALK_START -> decodeTalkStart(reader, senderId)
            PacketType.AUDIO -> decodeAudio(reader, senderId)
            PacketType.TALK_END -> success(Packet.TalkEnd(senderId, reader.readInt()))
        }

    private fun decodeAnnounce(reader: ByteReader, senderId: DeviceId): DecodeResult {
        val capabilitiesByte = reader.readUnsignedByte()
        val capabilities = PeerCapabilities.fromBitmask(capabilitiesByte)
        val muted = capabilitiesByte and ProtocolSpec.ANNOUNCE_MUTED_BIT != 0
        val port = reader.readUnsignedShort()
        val nameLength = reader.readUnsignedByte()
        if (!isValidAnnounce(port, nameLength)) return failure(DecodeError.MALFORMED)
        val name = decodeUtf8(reader.readBytes(nameLength)) ?: return failure(DecodeError.MALFORMED)
        return success(Packet.Announce(senderId, name, capabilities, port, muted))
    }

    private fun mutedBit(muted: Boolean) = if (muted) ProtocolSpec.ANNOUNCE_MUTED_BIT else 0

    private fun isValidAnnounce(port: Int, nameLength: Int): Boolean =
        port != 0 && nameLength in 1..ProtocolSpec.MAX_DEVICE_NAME_BYTES

    private fun decodeUtf8(bytes: ByteArray): String? = try {
        bytes.decodeToString(throwOnInvalidSequence = true)
    } catch (_: CharacterCodingException) {
        null
    }

    private fun decodeTalkStart(reader: ByteReader, senderId: DeviceId): DecodeResult {
        val talkId = reader.readInt()
        val scope = TalkScope.fromCode(reader.readUnsignedByte()) ?: return failure(DecodeError.MALFORMED)
        return success(Packet.TalkStart(senderId, talkId, scope))
    }

    private fun decodeAudio(reader: ByteReader, senderId: DeviceId): DecodeResult {
        val talkId = reader.readInt()
        val frameIndex = reader.readInt()
        val frameLength = reader.readUnsignedShort()
        if (frameLength !in 1..AudioFormat.MAX_OPUS_FRAME_BYTES) return failure(DecodeError.MALFORMED)
        return success(Packet.Audio(senderId, talkId, frameIndex, reader.readBytes(frameLength)))
    }

    private fun success(packet: Packet) = DecodeResult.Success(packet)

    private fun failure(error: DecodeError) = DecodeResult.Failure(error)
}
