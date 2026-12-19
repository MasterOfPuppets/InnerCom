package com.innercom.core.domain.settings

/**
 * Tunable audio behaviour. These values only affect the sender's encoder, so peers with
 * different settings still interoperate.
 */
data class AudioSettings(
    val bitrateBps: Int = DEFAULT_BITRATE_BPS,
    val expectedPacketLossPercent: Int = DEFAULT_EXPECTED_PACKET_LOSS_PERCENT,
) {
    init {
        require(bitrateBps in VALID_BITRATES) { "Bitrate out of range: $bitrateBps" }
        require(expectedPacketLossPercent in VALID_LOSS_PERCENTS) {
            "Packet loss percent out of range: $expectedPacketLossPercent"
        }
    }

    companion object {
        const val DEFAULT_BITRATE_BPS = 24_000
        const val DEFAULT_EXPECTED_PACKET_LOSS_PERCENT = 10

        private val VALID_BITRATES = 6_000..128_000
        private val VALID_LOSS_PERCENTS = 0..100
    }
}
