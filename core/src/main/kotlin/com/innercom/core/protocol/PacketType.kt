package com.innercom.core.protocol

internal enum class PacketType(val code: Int) {
    ANNOUNCE(1),
    HEARTBEAT(2),
    TALK_START(3),
    AUDIO(4),
    TALK_END(5),
    GOODBYE(6);

    companion object {
        fun fromCode(code: Int): PacketType? = entries.firstOrNull { it.code == code }

        fun of(packet: Packet): PacketType = when (packet) {
            is Packet.Announce -> ANNOUNCE
            is Packet.Heartbeat -> HEARTBEAT
            is Packet.TalkStart -> TALK_START
            is Packet.Audio -> AUDIO
            is Packet.TalkEnd -> TALK_END
            is Packet.Goodbye -> GOODBYE
        }
    }
}
