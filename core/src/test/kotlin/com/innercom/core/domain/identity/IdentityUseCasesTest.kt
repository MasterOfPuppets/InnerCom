package com.innercom.core.domain.identity

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import kotlin.random.Random

class IdentityUseCasesTest {

    private val existing = DeviceIdentity(DeviceId.random(Random(1)), "Brave Marconi")

    @Test
    fun `initialize creates identity on first run`() = runTest {
        val repository = FakeDeviceIdentityRepository()

        InitializeDeviceIdentityUseCase(repository, DeviceNameGenerator(Random(2)))()

        assertNotNull(repository.current.value)
    }

    @Test
    fun `initialize keeps existing identity`() = runTest {
        val repository = FakeDeviceIdentityRepository(existing)

        InitializeDeviceIdentityUseCase(repository, DeviceNameGenerator())()

        assertEquals(existing, repository.current.value)
    }

    @Test
    fun `rename trims and stores valid name`() = runTest {
        val repository = FakeDeviceIdentityRepository(existing)

        val result = RenameDeviceUseCase(repository, DeviceNameValidator())("  Kitchen  ")

        assertEquals(RenameResult.Success, result)
        assertEquals("Kitchen", repository.current.value?.name)
    }

    @Test
    fun `rename rejects blank name without storing`() = runTest {
        val repository = FakeDeviceIdentityRepository(existing)

        val result = RenameDeviceUseCase(repository, DeviceNameValidator())("   ")

        assertEquals(RenameResult.Invalid(DeviceNameError.EMPTY), result)
        assertEquals(existing, repository.current.value)
    }

    @Test
    fun `rename rejects names over the protocol byte limit`() = runTest {
        val repository = FakeDeviceIdentityRepository(existing)

        val result = RenameDeviceUseCase(repository, DeviceNameValidator())("ç".repeat(33))

        assertEquals(RenameResult.Invalid(DeviceNameError.TOO_LONG), result)
    }
}
