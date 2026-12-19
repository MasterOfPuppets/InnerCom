package com.innercom.presentation.main

import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.identity.DeviceNameError
import com.innercom.core.domain.identity.DeviceNameGenerator
import com.innercom.core.domain.identity.DeviceNameValidator
import com.innercom.core.domain.identity.InitializeDeviceIdentityUseCase
import com.innercom.core.domain.identity.ObserveDeviceIdentityUseCase
import com.innercom.core.domain.identity.RenameDeviceUseCase
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val repository = InMemoryIdentityRepository()
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val generator = DeviceNameGenerator(Random(3))
        viewModel = MainViewModel(
            InitializeDeviceIdentityUseCase(repository, generator),
            ObserveDeviceIdentityUseCase(repository),
            RenameDeviceUseCase(repository, DeviceNameValidator()),
            generator,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `shows generated name on first run`() {
        assertNotNull(viewModel.state.value.deviceName)
    }

    @Test
    fun `rename flow saves name and closes editor`() {
        viewModel.onRenameClick()
        viewModel.onNameTextChange("Kitchen")
        viewModel.onRenameConfirm()

        assertEquals("Kitchen", viewModel.state.value.deviceName)
        assertNull(viewModel.state.value.nameEditor)
    }

    @Test
    fun `invalid name keeps editor open with error`() {
        viewModel.onRenameClick()
        viewModel.onNameTextChange(" ")
        viewModel.onRenameConfirm()

        assertEquals(DeviceNameError.EMPTY, viewModel.state.value.nameEditor?.error)
    }

    @Test
    fun `random name replaces editor text`() {
        viewModel.onRenameClick()
        viewModel.onNameTextChange("")
        viewModel.onRandomNameClick()

        assertEquals(2, viewModel.state.value.nameEditor?.text?.split(" ")?.size)
    }

    @Test
    fun `dismiss closes editor without saving`() {
        val original = viewModel.state.value.deviceName
        viewModel.onRenameClick()
        viewModel.onNameTextChange("Kitchen")
        viewModel.onRenameDismiss()

        assertNull(viewModel.state.value.nameEditor)
        assertEquals(original, viewModel.state.value.deviceName)
    }

    private class InMemoryIdentityRepository : DeviceIdentityRepository {
        private val current = MutableStateFlow<DeviceIdentity?>(null)

        override fun observe(): Flow<DeviceIdentity> = current.filterNotNull()

        override suspend fun initialize(newId: () -> DeviceId, newName: () -> String) {
            if (current.value == null) current.value = DeviceIdentity(newId(), newName())
        }

        override suspend fun rename(name: String) {
            current.value = current.value?.copy(name = name)
        }
    }
}
