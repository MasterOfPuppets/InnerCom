package com.innercom.core.domain.identity

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import kotlinx.coroutines.flow.Flow

class InitializeDeviceIdentityUseCase(
    private val repository: DeviceIdentityRepository,
    private val nameGenerator: DeviceNameGenerator,
) {
    suspend operator fun invoke() {
        repository.initialize(newId = { DeviceId.random() }, newName = nameGenerator::generate)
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
