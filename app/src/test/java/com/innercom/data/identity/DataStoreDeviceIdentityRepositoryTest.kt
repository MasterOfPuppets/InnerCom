package com.innercom.data.identity

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.innercom.core.domain.model.DeviceId
import com.innercom.data.InMemoryPreferencesDataStore
import com.innercom.data.RecordingLogger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.random.Random

class DataStoreDeviceIdentityRepositoryTest {

    private val dataStore = InMemoryPreferencesDataStore()
    private val logger = RecordingLogger()
    private val repository = DataStoreDeviceIdentityRepository(dataStore, logger)
    private val firstId = DeviceId.random(Random(1))

    @Test
    fun `initialize stores id and name once`() = runTest {
        repository.initialize({ firstId }, { "Brave Marconi" })
        repository.initialize({ DeviceId.random(Random(2)) }, { "Other Name" })

        val identity = repository.observe().first()

        assertEquals(firstId, identity.id)
        assertEquals("Brave Marconi", identity.name)
    }

    @Test
    fun `rename keeps the id`() = runTest {
        repository.initialize({ firstId }, { "Brave Marconi" })

        repository.rename("Kitchen")

        val identity = repository.observe().first()
        assertEquals(firstId, identity.id)
        assertEquals("Kitchen", identity.name)
    }

    @Test
    fun `invalid stored id is replaced and logged`() = runTest {
        dataStore.edit { it[stringPreferencesKey("device_id")] = "garbage" }

        repository.initialize({ firstId }, { "Brave Marconi" })

        assertEquals(firstId, repository.observe().first().id)
        assertNotEquals(0, logger.warnings.size)
    }
}
