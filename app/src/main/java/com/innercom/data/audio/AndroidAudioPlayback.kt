package com.innercom.data.audio

import android.media.AudioAttributes
import android.media.AudioFormat as AndroidAudioFormat
import android.media.AudioTrack
import com.innercom.core.domain.audio.AudioDeviceException
import com.innercom.core.domain.audio.AudioPlayback
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.AudioFormat

/**
 * Voice output. Kept alive between transmissions to avoid start-up latency. Uses voice-communication
 * usage so [AndroidAudioRouter] can send it to the earpiece; the route is held while playing.
 */
class AndroidAudioPlayback(
    private val router: AndroidAudioRouter,
    private val logger: Logger,
) : AudioPlayback {

    private var track: AudioTrack? = null
    private var holdsRoute = false

    override fun start() {
        holdRoute()
        val activeTrack = track ?: createTrack().also { track = it }
        activeTrack.play()
        logger.debug(TAG, "Started: playState=${activeTrack.playState} device=${activeTrack.routedDevice?.productName}")
        if (activeTrack.playState != AudioTrack.PLAYSTATE_PLAYING) logger.warn(TAG, "Track did not start playing")
    }

    override suspend fun write(pcm: ShortArray) {
        val activeTrack = track ?: throw AudioDeviceException("Playback not started")
        val written = activeTrack.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
        if (written == AudioTrack.ERROR_DEAD_OBJECT) return recreateDeadTrack()
        if (written < pcm.size) logger.warn(TAG, "Short speaker write: $written of ${pcm.size}, playState=${activeTrack.playState}")
    }

    /** The audio server invalidates tracks (e.g. on route or policy changes); a dead track stays silent forever. */
    private fun recreateDeadTrack() {
        logger.warn(TAG, "Speaker track died, recreating it")
        close()
        start()
    }

    override fun stop() {
        val activeTrack = track ?: return
        logger.debug(TAG, "Stopping: underruns=${activeTrack.underrunCount} head=${activeTrack.playbackHeadPosition}")
        activeTrack.stop()
        releaseRoute()
    }

    override fun abort() {
        val activeTrack = track ?: return
        logger.debug(TAG, "Aborted: underruns=${activeTrack.underrunCount} head=${activeTrack.playbackHeadPosition}")
        close()
    }

    override fun close() {
        track?.release()
        track = null
        releaseRoute()
    }

    private fun holdRoute() {
        if (holdsRoute) return
        router.acquire()
        holdsRoute = true
    }

    private fun releaseRoute() {
        if (!holdsRoute) return
        router.release()
        holdsRoute = false
    }

    private fun createTrack(): AudioTrack {
        val created = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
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
        if (created.state == AudioTrack.STATE_INITIALIZED) {
            logger.info(TAG, "Track created: session=${created.audioSessionId}")
            return created
        }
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
