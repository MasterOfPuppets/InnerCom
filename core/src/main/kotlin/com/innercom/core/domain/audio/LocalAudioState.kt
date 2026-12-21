package com.innercom.core.domain.audio

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** What this device is doing with audio right now; discovery announces [announcedMuted] to the other peers. */
class LocalAudioState {

    private val mutableMuted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = mutableMuted.asStateFlow()

    private val mutableTransmitting = MutableStateFlow(false)
    val transmitting: StateFlow<Boolean> = mutableTransmitting.asStateFlow()

    private val mutableInCall = MutableStateFlow(false)

    /** A phone or VoIP call is ringing or in progress: talk audio must stay out of its way. */
    val inCall: StateFlow<Boolean> = mutableInCall.asStateFlow()

    /** Half-duplex: incoming audio plays only while not muted, not transmitting and not in a call. */
    val listening: Flow<Boolean> = combine(muted, transmitting, inCall) { isMuted, isTransmitting, isInCall ->
        !isMuted && !isTransmitting && !isInCall
    }.distinctUntilChanged()

    /** Peers see a device in a call as muted, so they send it nothing until the call ends. */
    val announcedMuted: Flow<Boolean> = combine(muted, inCall) { isMuted, isInCall -> isMuted || isInCall }
        .distinctUntilChanged()

    val isAnnouncedMuted: Boolean
        get() = muted.value || inCall.value

    fun setMuted(muted: Boolean) {
        mutableMuted.value = muted
    }

    fun setInCall(inCall: Boolean) {
        mutableInCall.value = inCall
    }

    internal fun setTransmitting(transmitting: Boolean) {
        mutableTransmitting.value = transmitting
    }
}
