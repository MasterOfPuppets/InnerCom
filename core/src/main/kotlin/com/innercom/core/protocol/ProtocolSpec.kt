package com.innercom.core.protocol

/** Wire-level constants shared by every platform. Must match docs/protocol.md. */
object ProtocolSpec {
    const val VERSION = 1

    const val MAGIC_FIRST_BYTE = 0x49
    const val MAGIC_SECOND_BYTE = 0x43
    const val HEADER_SIZE_BYTES = 22

    const val DEFAULT_PORT = 47820
    const val MAX_PACKET_SIZE_BYTES = 1400
    const val MAX_DEVICE_NAME_BYTES = 64

    const val MDNS_SERVICE_TYPE = "_innercom._udp"
    const val TXT_KEY_DEVICE_ID = "id"
    const val TXT_KEY_PROTOCOL_VERSION = "v"
    const val TXT_KEY_CAPABILITIES = "caps"

    const val ANNOUNCE_INTERVAL_MILLIS = 2_000L
    const val HEARTBEAT_INTERVAL_MILLIS = 2_000L
    const val PEER_TIMEOUT_MILLIS = 6_000L
    const val CONTROL_PACKET_REPETITIONS = 3
}

/** Fixed audio format so every platform can interoperate without negotiation. */
object AudioFormat {
    const val SAMPLE_RATE_HZ = 48_000
    const val CHANNEL_COUNT = 1
    const val FRAME_DURATION_MILLIS = 20
    const val SAMPLES_PER_FRAME = SAMPLE_RATE_HZ / 1000 * FRAME_DURATION_MILLIS
    const val MAX_OPUS_FRAME_BYTES = 1275
}
