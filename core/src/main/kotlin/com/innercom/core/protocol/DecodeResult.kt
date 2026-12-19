package com.innercom.core.protocol

sealed interface DecodeResult {
    data class Success(val packet: Packet) : DecodeResult
    data class Failure(val error: DecodeError) : DecodeResult
}

enum class DecodeError {
    TRUNCATED,
    NOT_INNERCOM,
    UNSUPPORTED_VERSION,
    UNKNOWN_TYPE,
    UNSUPPORTED_FLAGS,
    MALFORMED,
}
