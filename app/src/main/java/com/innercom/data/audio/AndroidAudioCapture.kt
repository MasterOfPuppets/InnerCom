package com.innercom.data.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat as AndroidAudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.innercom.core.domain.audio.AudioCapture
import com.innercom.core.domain.audio.AudioDeviceException
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.AudioFormat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

class AndroidAudioCapture(
    private val context: Context,
    private val router: AndroidAudioRouter,
    private val dispatcher: CoroutineDispatcher,
    private val logger: Logger,
) : AudioCapture {

    override fun frames(): Flow<ShortArray> = flow {
        val recorder = createRecorder()
        val effects = VoiceEffects.attach(recorder.audioSessionId, logger)
        router.acquire()
        try {
            startRecording(recorder)
            emitFrames(recorder)
        } finally {
            stopQuietly(recorder)
            effects.release()
            recorder.release()
            router.release()
        }
    }.flowOn(dispatcher)

    /** Permission is checked explicitly right before use; the lint check cannot see it. */
    @SuppressLint("MissingPermission")
    private fun createRecorder(): AudioRecord {
        if (!hasMicrophonePermission()) throw AudioDeviceException("Microphone permission not granted")
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            AudioFormat.SAMPLE_RATE_HZ,
            AndroidAudioFormat.CHANNEL_IN_MONO,
            AndroidAudioFormat.ENCODING_PCM_16BIT,
            bufferSizeBytes(),
        )
        if (recorder.state == AudioRecord.STATE_INITIALIZED) return recorder
        recorder.release()
        throw AudioDeviceException("Microphone could not be initialised")
    }

    private fun startRecording(recorder: AudioRecord) {
        recorder.startRecording()
        if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            throw AudioDeviceException("Microphone is in use by another app")
        }
    }

    private suspend fun FlowCollector<ShortArray>.emitFrames(recorder: AudioRecord) {
        while (currentCoroutineContext().isActive) {
            val frame = ShortArray(AudioFormat.SAMPLES_PER_FRAME)
            val read = recorder.read(frame, 0, frame.size, AudioRecord.READ_BLOCKING)
            if (read < 0) throw AudioDeviceException("Microphone read failed: $read")
            if (read == frame.size) emit(frame)
        }
    }

    /** stop() throws if recording never started; that case needs no stopping. */
    private fun stopQuietly(recorder: AudioRecord) {
        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
    }

    private fun hasMicrophonePermission() =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun bufferSizeBytes(): Int {
        val minimum = AudioRecord.getMinBufferSize(
            AudioFormat.SAMPLE_RATE_HZ,
            AndroidAudioFormat.CHANNEL_IN_MONO,
            AndroidAudioFormat.ENCODING_PCM_16BIT,
        )
        return maxOf(minimum, FRAME_BYTES * BUFFERED_FRAMES)
    }

    private companion object {
        const val FRAME_BYTES = AudioFormat.SAMPLES_PER_FRAME * Short.SIZE_BYTES
        const val BUFFERED_FRAMES = 4
    }
}
