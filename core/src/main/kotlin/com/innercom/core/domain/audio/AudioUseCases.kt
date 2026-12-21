package com.innercom.core.domain.audio

import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.settings.AudioSettingsRepository
import com.innercom.core.domain.settings.NetworkSettingsRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** Transmits until cancelled. Throws AudioDeviceException when the microphone cannot be used. */
class TransmitAudioUseCase(
    private val identityRepository: DeviceIdentityRepository,
    private val networkSettingsRepository: NetworkSettingsRepository,
    private val audioSettingsRepository: AudioSettingsRepository,
    private val transmitter: AudioTransmitter,
    private val localAudioState: LocalAudioState,
) {
    suspend operator fun invoke(target: TalkTarget) {
        localAudioState.setTransmitting(true)
        try {
            transmitter.transmit(
                senderId = identityRepository.observe().first().id,
                target = target,
                audioSettings = audioSettingsRepository.observe().first(),
                networkSettings = networkSettingsRepository.observe().first(),
            )
        } finally {
            localAudioState.setTransmitting(false)
        }
    }
}

/**
 * Receives until cancelled, restarting when the identity or audio settings change. Paused while muted
 * or transmitting, which also stops any talk being played.
 */
class RunAudioReceiverUseCase(
    private val identityRepository: DeviceIdentityRepository,
    private val audioSettingsRepository: AudioSettingsRepository,
    private val localAudioState: LocalAudioState,
    private val receiver: AudioReceiver,
) {
    suspend operator fun invoke() {
        combine(identityRepository.observe(), audioSettingsRepository.observe(), localAudioState.listening, ::Triple)
            .collectLatest { (identity, settings, listening) ->
                if (listening) receiver.run(identity.id, settings)
            }
    }
}

class ObserveActiveTalkUseCase(
    private val receiver: AudioReceiver,
) {
    operator fun invoke(): StateFlow<IncomingTalk?> = receiver.activeTalk
}

class SetMutedUseCase(
    private val localAudioState: LocalAudioState,
) {
    operator fun invoke(muted: Boolean) = localAudioState.setMuted(muted)
}

class ObserveMutedUseCase(
    private val localAudioState: LocalAudioState,
) {
    operator fun invoke(): StateFlow<Boolean> = localAudioState.muted
}