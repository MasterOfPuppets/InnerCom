package com.innercom.core.domain.identity

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import com.innercom.core.domain.settings.GeneralSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class InitializeDeviceIdentityUseCase(
    private val repository: DeviceIdentityRepository,
    private val nameGenerator: DeviceNameGenerator,
) {
    suspend operator fun invoke() {
        repository.initialize(newId = { DeviceId.random() }, newName = nameGenerator::generate)
    }
}

/** Runs once per app launch: the identity exists afterwards and, if the user opted in, gets a fresh name. */
class StartDeviceIdentityUseCase(
    private val repository: DeviceIdentityRepository,
    private val settingsRepository: GeneralSettingsRepository,
    private val nameGenerator: DeviceNameGenerator,
) {
    suspend operator fun invoke() {
        repository.initialize(newId = { DeviceId.random() }, newName = nameGenerator::generate)
        if (settingsRepository.observe().first().randomNameOnLaunch) repository.rename(nameGenerator.generate())
    }
}

class ObserveDeviceIdentityUseCase(
    private val repository: DeviceIdentityRepository,
) {
    operator fun invoke(): Flow<DeviceIdentity> = repository.observe()
}

sealed interface RenameResult {
    data object Success : RenameResult
    data class Invalid(val error: DeviceNameError) : RenameResult
}

class RenameDeviceUseCase(
    private val repository: DeviceIdentityRepository,
    private val validator: DeviceNameValidator,
) {
    suspend operator fun invoke(rawName: String): RenameResult {
        val name = validator.normalize(rawName)
        val error = validator.validate(name)
        if (error != null) return RenameResult.Invalid(error)
        repository.rename(name)
        return RenameResult.Success
    }
}
