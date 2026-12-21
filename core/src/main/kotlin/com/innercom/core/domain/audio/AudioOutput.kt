package com.innercom.core.domain.audio

import kotlinx.coroutines.flow.Flow

/** Built-in output chosen by the user. A connected headset always takes priority over it. */
enum class AudioOutput(val id: String) {
    SPEAKER("speaker"),
    EARPIECE("earpiece"),
    ;

    fun toggled(): AudioOutput = if (this == SPEAKER) EARPIECE else SPEAKER

    companion object {
        val DEFAULT = SPEAKER

        fun fromId(id: String): AudioOutput? = entries.firstOrNull { it.id == id }
    }
}

interface AudioOutputRepository {

    /** Emits [AudioOutput.DEFAULT] until the user chooses. */
    fun observe(): Flow<AudioOutput>

    suspend fun select(output: AudioOutput)
}

/** Platform routing of talk audio. */
interface AudioOutputRouter {
    fun setPreferredOutput(output: AudioOutput)
}

class ObserveAudioOutputUseCase(
    private val repository: AudioOutputRepository,
) {
    operator fun invoke(): Flow<AudioOutput> = repository.observe()
}

class SelectAudioOutputUseCase(
    private val repository: AudioOutputRepository,
) {
    suspend operator fun invoke(output: AudioOutput) = repository.select(output)
}

/** Keeps the platform routing in line with the stored choice; runs until cancelled. */
class ApplyAudioOutputUseCase(
    private val repository: AudioOutputRepository,
    private val router: AudioOutputRouter,
) {
    suspend operator fun invoke() {
        repository.observe().collect(router::setPreferredOutput)
    }
}