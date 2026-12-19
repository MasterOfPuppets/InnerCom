package com.innercom.core.domain.model

import kotlin.random.Random

/**
 * Stable RFC 4122 version 4 identifier of a device. Implemented without java.util.UUID
 * so the core module can later become Kotlin Multiplatform.
 */
data class DeviceId(
    val mostSignificantBits: Long,
    val leastSignificantBits: Long,
) {

    override fun toString(): String {
        val hex = toHex(mostSignificantBits) + toHex(leastSignificantBits)
        return GROUP_RANGES.joinToString(separator = "-") { hex.substring(it) }
    }

    companion object {
        const val SIZE_BYTES = 16

        private const val VERSION_MASK = 0xF000L
        private const val VERSION_4 = 0x4000L
        private const val VARIANT_MASK = 0b11L shl 62
        private const val VARIANT_RFC_4122 = 1L shl 63
        private const val HEX_DIGITS_PER_LONG = 16
        private const val HEX_RADIX = 16

        private val GROUP_RANGES = listOf(0..7, 8..11, 12..15, 16..19, 20..31)
        private val CANONICAL_FORMAT =
            Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

        fun random(random: Random = Random.Default): DeviceId = DeviceId(
            mostSignificantBits = (random.nextLong() and VERSION_MASK.inv()) or VERSION_4,
            leastSignificantBits = (random.nextLong() and VARIANT_MASK.inv()) or VARIANT_RFC_4122,
        )

        fun parse(text: String): DeviceId? {
            if (!CANONICAL_FORMAT.matches(text)) return null
            val hex = text.replace("-", "")
            return DeviceId(
                mostSignificantBits = parseHexLong(hex.substring(0, HEX_DIGITS_PER_LONG)),
                leastSignificantBits = parseHexLong(hex.substring(HEX_DIGITS_PER_LONG)),
            )
        }

        private fun toHex(value: Long): String =
            value.toULong().toString(HEX_RADIX).padStart(HEX_DIGITS_PER_LONG, '0')

        private fun parseHexLong(hex: String): Long = hex.toULong(HEX_RADIX).toLong()
    }
}
