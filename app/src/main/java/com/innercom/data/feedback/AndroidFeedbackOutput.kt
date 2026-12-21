package com.innercom.data.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat as AndroidAudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.innercom.core.domain.audio.AudioDeviceException
import com.innercom.core.domain.feedback.FeedbackOutput
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.AudioFormat
import com.innercom.data.audio.AndroidAudioRouter
import kotlinx.coroutines.delay

/** Plays each tone on its own static track so cues never interfere with the voice stream; same route as the voice. */
class AndroidFeedbackOutput(
    context: Context,
    private val router: AndroidAudioRouter,
    private val logger: Logger,
) : FeedbackOutput {

    private val vibrator: Vibrator = vibratorOf(context)

    override suspend fun playTone(pcm: ShortArray, volume: Float) {
        val track = try {
            createTrack(pcm)
        } catch (error: AudioDeviceException) {
            logger.warn(TAG, "Tone skipped", error)
            return
        }
        router.acquire()
        try {
            track.setVolume(volume)
            track.play()
            delay(durationMillis(pcm) + TAIL_MILLIS)
        } finally {
            track.release()
            router.release()
        }
    }

    override fun vibrate() {
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(VibrationEffect.createOneShot(VIBRATION_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun createTrack(pcm: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AndroidAudioFormat.Builder()
                    .setEncoding(AndroidAudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(AudioFormat.SAMPLE_RATE_HZ)
                    .setChannelMask(AndroidAudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(pcm.size * Short.SIZE_BYTES)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        if (track.state == AudioTrack.STATE_NO_STATIC_DATA && track.write(pcm, 0, pcm.size) == pcm.size) return track
        track.release()
        throw AudioDeviceException("Tone track could not be initialised")
    }

    private fun durationMillis(pcm: ShortArray) = pcm.size * 1000L / AudioFormat.SAMPLE_RATE_HZ

    private companion object {
        const val TAG = "FeedbackOutput"
        const val VIBRATION_MILLIS = 30L

        /** Lets the mixer finish the last buffer before the track is released. */
        const val TAIL_MILLIS = 40L

        fun vibratorOf(context: Context): Vibrator =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            }
    }
}