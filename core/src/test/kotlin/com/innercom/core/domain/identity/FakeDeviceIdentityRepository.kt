package com.innercom.core.domain.identity

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull

class FakeDeviceIdentityRepository(initial: DeviceIdentity? = null) : DeviceIdentityRepository {

    val current = MutableStateFlow(initial)

    override fun observe(): Flow<DeviceIdentity> = current.filterNotNull()

    override suspend fun initialize(newId: () -> DeviceId, newName: () -> String) {
        if (current.value == null) current.value = DeviceIdentity(newId(), newName())
    }

    override suspend fun rename(name: String) {
        current.value = current.value?.copy(name = name)
    }
}
