package com.innercom.data.audio

import android.media.AudioAttributes
import android.media.AudioFormat as AndroidAudioFormat
import android.media.AudioTrack
import com.innercom.core.domain.audio.AudioDeviceException
import com.innercom.core.domain.audio.AudioPlayback
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.AudioFormat

/**
 * Speaker output. Kept alive between transmissions to avoid start-up latency.
 * Media usage routes to the loudspeaker; earpiece routing comes with the output toggle.
 */
class AndroidAudioPlayback(
    private val logger: Logger,
) : AudioPlayback {

    private var track: AudioTrack? = null

    override fun start() {
        val activeTrack = track ?: createTrack().also { track = it }
        activeTrack.play()
    }

    override suspend fun write(pcm: ShortArray) {
        val activeTrack = track ?: throw AudioDeviceException("Playback not started")
        val written = activeTrack.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
        if (written < 0) logger.warn(TAG, "Speaker write failed: $written")
    }

    override fun stop() {
        track?.stop()
    }

    override fun close() {
        track?.release()
        track = null
    }

    private fun createTrack(): AudioTrack {
        val created = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AndroidAudioFormat.Builder()
                    .setEncoding(AndroidAudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(AudioFormat.SAMPLE_RATE_HZ)
                    .setChannelMask(AndroidAudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(bufferSizeBytes())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
        if (created.state == AudioTrack.STATE_INITIALIZED) return created
        created.release()
        throw AudioDeviceException("Speaker could not be initialised")
    }

    private fun bufferSizeBytes(): Int {
        val minimum = AudioTrack.getMinBufferSize(
            AudioFormat.SAMPLE_RATE_HZ,
            AndroidAudioFormat.CHANNEL_OUT_MONO,
            AndroidAudioFormat.ENCODING_PCM_16BIT,
        )
        return maxOf(minimum, FRAME_BYTES * BUFFERED_FRAMES)
    }

    private companion object {
        const val TAG = "AudioPlayback"
        const val FRAME_BYTES = AudioFormat.SAMPLES_PER_FRAME * Short.SIZE_BYTES
        const val BUFFERED_FRAMES = 2
    }
}
