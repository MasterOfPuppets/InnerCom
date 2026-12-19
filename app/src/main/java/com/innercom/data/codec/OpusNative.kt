package com.innercom.data.codec

/** JNI bindings to libopus (app/src/main/cpp/opus_jni.c). Negative results are Opus error codes. */
internal object OpusNative {

    private const val LIBRARY_NAME = "opus_jni"

    init {
        System.loadLibrary(LIBRARY_NAME)
    }

    @JvmStatic
    external fun createEncoder(
        sampleRate: Int,
        channels: Int,
        bitrate: Int,
        packetLossPercent: Int,
        errorOut: IntArray,
    ): Long

    @JvmStatic
    external fun encode(handle: Long, pcm: ShortArray, frameSize: Int, output: ByteArray): Int

    @JvmStatic
    external fun destroyEncoder(handle: Long)

    @JvmStatic
    external fun createDecoder(sampleRate: Int, channels: Int, errorOut: IntArray): Long

    @JvmStatic
    external fun decode(
        handle: Long,
        input: ByteArray?,
        inputLength: Int,
        pcm: ShortArray,
        frameSize: Int,
        useFec: Boolean,
    ): Int

    @JvmStatic
    external fun destroyDecoder(handle: Long)

    @JvmStatic
    external fun errorString(error: Int): String

    @JvmStatic
    external fun version(): String
}
