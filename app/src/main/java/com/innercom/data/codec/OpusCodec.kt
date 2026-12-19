package com.innercom.data.codec

import com.innercom.core.domain.audio.AudioCodecException
import com.innercom.core.domain.audio.AudioCodecFactory
import com.innercom.core.domain.audio.AudioDecoder
import com.innercom.core.domain.audio.AudioEncoder
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.protocol.AudioFormat

class OpusCodecFactory : AudioCodecFactory {

    override fun createEncoder(settings: AudioSettings): AudioEncoder = OpusEncoder(settings)

    override fun createDecoder(): AudioDecoder = OpusDecoder()
}

private const val NULL_HANDLE = 0L
private const val OPUS_OK = 0

private fun checkResult(result: Int, operation: String): Int {
    if (result < 0) throw AudioCodecException("$operation failed: ${OpusNative.errorString(result)}")
    return result
}

private fun createHandle(operation: String, create: (IntArray) -> Long): Long {
    val error = IntArray(1)
    val handle = create(error)
    if (error[0] != OPUS_OK) throw AudioCodecException("$operation failed: ${OpusNative.errorString(error[0])}")
    if (handle == NULL_HANDLE) throw AudioCodecException("$operation returned no handle")
    return handle
}

internal class OpusEncoder(settings: AudioSettings) : AudioEncoder {

    private var handle = createHandle("Encoder creation") { error ->
        OpusNative.createEncoder(
            AudioFormat.SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_COUNT,
            settings.bitrateBps,
            settings.expectedPacketLossPercent,
            error,
        )
    }
    private val output = ByteArray(AudioFormat.MAX_OPUS_FRAME_BYTES)

    override fun encode(pcm: ShortArray): ByteArray {
        require(pcm.size == AudioFormat.SAMPLES_PER_FRAME) { "Expected ${AudioFormat.SAMPLES_PER_FRAME} samples" }
        val length = checkResult(OpusNative.encode(requireOpen(), pcm, pcm.size, output), "Encoding")
        return output.copyOf(length)
    }

    override fun close() {
        if (handle == NULL_HANDLE) return
        OpusNative.destroyEncoder(handle)
        handle = NULL_HANDLE
    }

    private fun requireOpen(): Long {
        check(handle != NULL_HANDLE) { "Encoder is closed" }
        return handle
    }
}

internal class OpusDecoder : AudioDecoder {

    private var handle = createHandle("Decoder creation") { error ->
        OpusNative.createDecoder(AudioFormat.SAMPLE_RATE_HZ, AudioFormat.CHANNEL_COUNT, error)
    }

    override fun decode(frame: ByteArray): ShortArray = decodeInto(frame, useFec = false, operation = "Decoding")

    override fun conceal(): ShortArray = decodeInto(null, useFec = false, operation = "Concealment")

    override fun recover(nextFrame: ByteArray): ShortArray = decodeInto(nextFrame, useFec = true, operation = "Recovery")

    override fun close() {
        if (handle == NULL_HANDLE) return
        OpusNative.destroyDecoder(handle)
        handle = NULL_HANDLE
    }

    private fun decodeInto(frame: ByteArray?, useFec: Boolean, operation: String): ShortArray {
        val pcm = ShortArray(AudioFormat.SAMPLES_PER_FRAME)
        val result = OpusNative.decode(requireOpen(), frame, frame?.size ?: 0, pcm, pcm.size, useFec)
        val samples = checkResult(result, operation)
        return if (samples == pcm.size) pcm else pcm.copyOf(samples)
    }

    private fun requireOpen(): Long {
        check(handle != NULL_HANDLE) { "Decoder is closed" }
        return handle
    }
}
