package com.innercom.core.domain.identity

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import kotlinx.coroutines.flow.Flow

interface DeviceIdentityRepository {

    /** Emits only once both id and name exist; see [initialize]. */
    fun observe(): Flow<DeviceIdentity>

    /** Atomically stores a new id and/or name for whichever is still missing. */
    suspend fun initialize(newId: () -> DeviceId, newName: () -> String)

    suspend fun rename(name: String)
}
