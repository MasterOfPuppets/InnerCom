package com.innercom.core.protocol

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.PeerCapabilities

sealed interface Packet {
    val senderId: DeviceId

    data class Announce(
        override val senderId: DeviceId,
        val deviceName: String,
        val capabilities: PeerCapabilities,
        val port: Int,
        /** The sender paused listening: send it no audio. Runtime state, so never put in the mDNS TXT record. */
        val muted: Boolean = false,
    ) : Packet {
        init {
            require(deviceName.isNotEmpty()) { "Device name must not be empty" }
            require(deviceName.encodeToByteArray().size <= ProtocolSpec.MAX_DEVICE_NAME_BYTES) {
                "Device name exceeds ${ProtocolSpec.MAX_DEVICE_NAME_BYTES} UTF-8 bytes"
            }
            require(port in VALID_PORTS) { "Port out of range: $port" }
        }
    }

    data class Heartbeat(
        override val senderId: DeviceId,
    ) : Packet

    /** Sent when a device leaves (switched off), so peers drop it at once instead of waiting for the timeout. */
    data class Goodbye(
        override val senderId: DeviceId,
    ) : Packet

    /** [talkId] is an opaque unsigned 32-bit value that groups the packets of one transmission. */
    data class TalkStart(
        override val senderId: DeviceId,
        val talkId: Int,
        val scope: TalkScope,
    ) : Packet

    /** [frameIndex] is an unsigned 32-bit counter that wraps around. */
    class Audio(
        override val senderId: DeviceId,
        val talkId: Int,
        val frameIndex: Int,
        val opusFrame: ByteArray,
    ) : Packet {
        init {
            require(opusFrame.size in 1..AudioFormat.MAX_OPUS_FRAME_BYTES) {
                "Opus frame size out of range: ${opusFrame.size}"
            }
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Audio) return false
            return senderId == other.senderId &&
                talkId == other.talkId &&
                frameIndex == other.frameIndex &&
                opusFrame.contentEquals(other.opusFrame)
        }

        override fun hashCode(): Int {
            var result = senderId.hashCode()
            result = 31 * result + talkId
            result = 31 * result + frameIndex
            result = 31 * result + opusFrame.contentHashCode()
            return result
        }
    }

    data class TalkEnd(
        override val senderId: DeviceId,
        val talkId: Int,
    ) : Packet

    private companion object {
        val VALID_PORTS = 1..65535
    }
}

enum class TalkScope(val code: Int) {
    GENERAL(0),
    DIRECT(1);

    companion object {
        fun fromCode(code: Int): TalkScope? = entries.firstOrNull { it.code == code }
    }
}
