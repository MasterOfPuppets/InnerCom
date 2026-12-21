package com.innercom.core.domain.audio

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** What this device is doing with audio right now; discovery announces [muted] to the other peers. */
class LocalAudioState {

    private val mutableMuted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = mutableMuted.asStateFlow()

    private val mutableTransmitting = MutableStateFlow(false)
    val transmitting: StateFlow<Boolean> = mutableTransmitting.asStateFlow()

    /** Half-duplex: incoming audio plays only while not muted and not transmitting. */
    val listening: Flow<Boolean> = combine(muted, transmitting) { isMuted, isTransmitting -> !isMuted && !isTransmitting }
        .distinctUntilChanged()

    fun setMuted(muted: Boolean) {
        mutableMuted.value = muted
    }

    internal fun setTransmitting(transmitting: Boolean) {
        mutableTransmitting.value = transmitting
    }
}
