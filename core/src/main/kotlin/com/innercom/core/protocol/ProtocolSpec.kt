package com.innercom.core.protocol

/**
 * Wire-format constants shared by every platform; changing them breaks interoperability.
 * Must match docs/protocol.md. Tunable values live in NetworkSettings.
 */
object ProtocolSpec {
    const val VERSION = 1

    const val MAGIC_FIRST_BYTE = 0x49
    const val MAGIC_SECOND_BYTE = 0x43
    const val HEADER_SIZE_BYTES = 22

    const val MAX_PACKET_SIZE_BYTES = 1400
    const val MAX_DEVICE_NAME_BYTES = 64

    const val MDNS_SERVICE_TYPE = "_innercom._udp"
    const val TXT_KEY_DEVICE_ID = "id"
    const val TXT_KEY_PROTOCOL_VERSION = "v"
    const val TXT_KEY_CAPABILITIES = "caps"

    /** Bit of the ANNOUNCE caps byte reserved for runtime presence rather than capabilities. */
    const val ANNOUNCE_MUTED_BIT = 0b100
}

/** Fixed audio format so every platform can interoperate without negotiation. */
object AudioFormat {
    const val SAMPLE_RATE_HZ = 48_000
    const val CHANNEL_COUNT = 1
    const val FRAME_DURATION_MILLIS = 20
    const val SAMPLES_PER_FRAME = SAMPLE_RATE_HZ / 1000 * FRAME_DURATION_MILLIS
    const val MAX_OPUS_FRAME_BYTES = 1275
}
