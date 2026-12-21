package com.innercom.core.domain.audio

import kotlinx.coroutines.flow.Flow

interface AudioCapture {
    /**
     * Cold stream of AudioFormat.SAMPLES_PER_FRAME sample frames. The microphone is opened when
     * collection starts and released when it stops, so it is never on outside a transmission.
     */
    fun frames(): Flow<ShortArray>
}

/** Must be used from a single thread. */
interface AudioPlayback : AutoCloseable {
    fun start()

    /** Suspends until the frame is queued, which paces the playout loop in real time. */
    suspend fun write(pcm: ShortArray)

    /** Plays out what was already written, then stops. */
    fun stop()

    /**
     * Stops at once, discarding queued audio, for a talk cut short. Implementations must leave no state behind:
     * restarting a draining output right away is unreliable on some devices.
     */
    fun abort()
}

class AudioDeviceException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
