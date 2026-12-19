package com.innercom.core.domain.settings

import com.innercom.core.protocol.AudioFormat

/**
 * Tunable audio behaviour. Encoder values only affect the sender and playout values only the
 * receiver, so peers with different settings still interoperate.
 */
data class AudioSettings(
    val bitrateBps: Int = DEFAULT_BITRATE_BPS,
    val expectedPacketLossPercent: Int = DEFAULT_EXPECTED_PACKET_LOSS_PERCENT,
    val playoutDelayMillis: Int = DEFAULT_PLAYOUT_DELAY_MILLIS,
    val streamTimeoutMillis: Long = DEFAULT_STREAM_TIMEOUT_MILLIS,
) {
    init {
        require(bitrateBps in VALID_BITRATES) { "Bitrate out of range: $bitrateBps" }
        require(expectedPacketLossPercent in VALID_LOSS_PERCENTS) {
            "Packet loss percent out of range: $expectedPacketLossPercent"
        }
        require(playoutDelayMillis in VALID_PLAYOUT_DELAYS) { "Playout delay out of range: $playoutDelayMillis" }
        require(streamTimeoutMillis > playoutDelayMillis) { "Stream timeout must exceed the playout delay" }
    }

    /** Playout delay expressed in whole frames, rounded up. */
    val playoutDelayFrames: Int
        get() = (playoutDelayMillis + AudioFormat.FRAME_DURATION_MILLIS - 1) / AudioFormat.FRAME_DURATION_MILLIS

    companion object {
        const val DEFAULT_BITRATE_BPS = 24_000
        const val DEFAULT_EXPECTED_PACKET_LOSS_PERCENT = 10
        const val DEFAULT_PLAYOUT_DELAY_MILLIS = 60
        const val DEFAULT_STREAM_TIMEOUT_MILLIS = 500L

        private val VALID_BITRATES = 6_000..128_000
        private val VALID_LOSS_PERCENTS = 0..100
        private val VALID_PLAYOUT_DELAYS = 0..1_000
    }
}
