package com.innercom.core.domain.audio

import com.innercom.core.domain.settings.AudioSettings

/** Encodes one frame of 16-bit PCM (AudioFormat.SAMPLES_PER_FRAME samples) at a time. Not thread-safe. */
interface AudioEncoder : AutoCloseable {
    fun encode(pcm: ShortArray): ByteArray
}

/** Decodes frames into 16-bit PCM of AudioFormat.SAMPLES_PER_FRAME samples. Not thread-safe. */
interface AudioDecoder : AutoCloseable {
    fun decode(frame: ByteArray): ShortArray

    /** Synthesizes a plausible frame in place of one that never arrived. */
    fun conceal(): ShortArray

    /** Rebuilds a lost frame from the forward error correction data carried by [nextFrame]. */
    fun recover(nextFrame: ByteArray): ShortArray
}

interface AudioCodecFactory {
    fun createEncoder(settings: AudioSettings): AudioEncoder
    fun createDecoder(): AudioDecoder
}

class AudioCodecException(message: String) : RuntimeException(message)
