package com.innercom.core.domain.identity

import com.innercom.core.protocol.ProtocolSpec

enum class DeviceNameError {
    EMPTY,
    TOO_LONG,
}

class DeviceNameValidator {

    fun normalize(rawName: String): String = rawName.trim()

    /** Returns null when [name] is valid. Expects an already normalized name. */
    fun validate(name: String): DeviceNameError? = when {
        name.isEmpty() -> DeviceNameError.EMPTY
        exceedsProtocolLimit(name) -> DeviceNameError.TOO_LONG
        else -> null
    }

    private fun exceedsProtocolLimit(name: String) =
        name.encodeToByteArray().size > ProtocolSpec.MAX_DEVICE_NAME_BYTES
}
