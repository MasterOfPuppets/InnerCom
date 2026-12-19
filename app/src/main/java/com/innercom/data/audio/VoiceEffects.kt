package com.innercom.data.audio

import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import com.innercom.core.logging.Logger

/** Platform voice processing attached to a recording session when the device offers it. */
internal class VoiceEffects private constructor(private val effects: List<AudioEffect>) {

    fun release() {
        effects.forEach { it.release() }
    }

    companion object {
        private const val TAG = "VoiceEffects"

        fun attach(audioSessionId: Int, logger: Logger): VoiceEffects {
            val effects = listOfNotNull(
                createIf(AcousticEchoCanceler.isAvailable()) { AcousticEchoCanceler.create(audioSessionId) },
                createIf(NoiseSuppressor.isAvailable()) { NoiseSuppressor.create(audioSessionId) },
                createIf(AutomaticGainControl.isAvailable()) { AutomaticGainControl.create(audioSessionId) },
            )
            effects.forEach { it.enabled = true }
            logger.debug(TAG, "Enabled ${effects.map { it.javaClass.simpleName }}")
            return VoiceEffects(effects)
        }

        private fun createIf(available: Boolean, create: () -> AudioEffect?): AudioEffect? =
            if (available) create() else null
    }
}
