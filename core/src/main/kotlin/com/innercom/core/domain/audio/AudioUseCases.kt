package com.innercom.core.domain.audio

import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.model.DeviceId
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
) {
    suspend operator fun invoke(target: TalkTarget) {
        transmitter.transmit(
            senderId = identityRepository.observe().first().id,
            target = target,
            audioSettings = audioSettingsRepository.observe().first(),
            networkSettings = networkSettingsRepository.observe().first(),
        )
    }
}

/** Receives until cancelled, restarting when the identity or audio settings change. */
class RunAudioReceiverUseCase(
    private val identityRepository: DeviceIdentityRepository,
    private val audioSettingsRepository: AudioSettingsRepository,
    private val receiver: AudioReceiver,
) {
    suspend operator fun invoke() {
        combine(identityRepository.observe(), audioSettingsRepository.observe(), ::Pair)
            .collectLatest { (identity, settings) -> receiver.run(identity.id, settings) }
    }
}

class ObserveActiveSpeakerUseCase(
    private val receiver: AudioReceiver,
) {
    operator fun invoke(): StateFlow<DeviceId?> = receiver.activeSpeaker
}
