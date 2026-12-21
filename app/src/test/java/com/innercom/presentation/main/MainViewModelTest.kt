package com.innercom.presentation.main

import com.innercom.core.domain.discovery.ObservePeersUseCase
import com.innercom.core.domain.discovery.PeerDirectory
import com.innercom.core.domain.discovery.PeerDiscoveryEngine
import com.innercom.core.domain.discovery.RunPeerDiscoveryUseCase
import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.model.Peer
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.model.PeerCapabilities
import com.innercom.core.domain.model.PeerStatus
import com.innercom.core.domain.network.LocalNetworkConnection
import com.innercom.core.domain.permission.BatteryOptimization
import com.innercom.core.domain.permission.LocalNetworkAccess
import com.innercom.core.domain.settings.GeneralSettings
import com.innercom.core.domain.settings.GeneralSettingsRepository
import com.innercom.core.domain.settings.ObserveGeneralSettingsUseCase
import com.innercom.core.domain.settings.UpdateGeneralSettingsUseCase
import com.innercom.service.IntercomSwitch
import kotlinx.coroutines.flow.StateFlow
import com.innercom.core.domain.settings.NetworkSettings
import com.innercom.core.domain.settings.NetworkSettingsRepository
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import com.innercom.core.domain.identity.DeviceNameError
import com.innercom.core.domain.identity.DeviceNameGenerator
import com.innercom.core.domain.identity.DeviceNameValidator
import com.innercom.core.domain.identity.InitializeDeviceIdentityUseCase
import com.innercom.core.domain.identity.ObserveDeviceIdentityUseCase
import com.innercom.core.domain.identity.RenameDeviceUseCase
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.DeviceIdentity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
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
    private val directory = PeerDirectory()
    private val engine = RecordingEngine()
    private val intercomSwitch = FakeIntercomSwitch()
    private val battery = FakeBatteryOptimization()
    private val connection = FakeLocalNetworkConnection()
    private val generalSettings = InMemoryGeneralSettingsRepository()
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = createViewModel(FakeLocalNetworkAccess(granted = true), engine)
    }

    @Test
    fun `discovery waits for local network permission`() {
        val access = FakeLocalNetworkAccess(granted = false)
        val waitingEngine = RecordingEngine()
        val waitingViewModel = createViewModel(access, waitingEngine)

        assertTrue(waitingViewModel.state.value.needsLocalNetworkPermission)
        assertNull(waitingEngine.lastIdentity)

        access.grantOnNextRefresh = true
        waitingViewModel.onLocalNetworkPermissionChanged()

        assertFalse(waitingViewModel.state.value.needsLocalNetworkPermission)
        assertNotNull(waitingEngine.lastIdentity)
    }

    @Test
    fun `battery warning shows while restricted until dismissed`() {
        battery.restricting.value = true
        assertTrue(viewModel.state.value.showBatteryWarning)

        viewModel.onBatteryWarningDismiss()

        assertFalse(viewModel.state.value.showBatteryWarning)
    }

    @Test
    fun `battery warning disappears once background use is allowed`() {
        battery.restricting.value = true

        battery.nextRefresh = false
        viewModel.onBatteryStateChanged()

        assertFalse(viewModel.state.value.showBatteryWarning)
    }

    @Test
    fun `no-network warning only without local network and without peers`() {
        connection.isConnected.value = false
        assertTrue(viewModel.state.value.showNoNetworkWarning)

        directory.publish(listOf(Peer(DeviceId.random(Random(9)), "Hotspot", PeerCapabilities.FULL, PeerAddress("10.0.0.9", 47820), PeerStatus.REACHABLE)))

        assertFalse(viewModel.state.value.showNoNetworkWarning)
    }

    @Test
    fun `switch reflects and forwards the on state`() {
        viewModel.onSwitchChange(false)

        assertFalse(viewModel.state.value.isOn)
        assertFalse(intercomSwitch.isOn.value)
    }

    @Test
    fun `no permission card when access is granted`() {
        assertFalse(viewModel.state.value.needsLocalNetworkPermission)
    }

    /** Discovery now runs in the intercom runtime; it is started alongside to check the screen drives it. */
    private fun createViewModel(access: LocalNetworkAccess, discoveryEngine: PeerDiscoveryEngine): MainViewModel {
        val generator = DeviceNameGenerator(Random(3))
        val discovery = RunPeerDiscoveryUseCase(repository, DefaultSettingsRepository(), access, discoveryEngine)
        CoroutineScope(Dispatchers.Main).launch { discovery() }
        return MainViewModel(
            InitializeDeviceIdentityUseCase(repository, generator),
            ObserveDeviceIdentityUseCase(repository),
            RenameDeviceUseCase(repository, DeviceNameValidator()),
            generator,
            ObservePeersUseCase(directory),
            access,
            intercomSwitch,
            battery,
            connection,
            ObserveGeneralSettingsUseCase(generalSettings),
            UpdateGeneralSettingsUseCase(generalSettings),
        )
    }

    private class FakeLocalNetworkAccess(granted: Boolean) : LocalNetworkAccess {
        private val state = MutableStateFlow(granted)
        var grantOnNextRefresh = granted
        override val isGranted: StateFlow<Boolean> = state

        override fun refresh() {
            state.value = grantOnNextRefresh
        }
    }

    @Test
    fun `starts discovery with current identity`() {
        assertEquals(viewModel.state.value.deviceName, engine.lastIdentity?.name)
    }

    @Test
    fun `restarts discovery after rename`() {
        viewModel.onRenameClick()
        viewModel.onNameTextChange("Kitchen")
        viewModel.onRenameConfirm()

        assertEquals("Kitchen", engine.lastIdentity?.name)
    }

    @Test
    fun `published peers reach the state and unreachable ones raise the warning`() {
        directory.publish(listOf(peer(PeerStatus.REACHABLE), peer(PeerStatus.UNREACHABLE)))

        assertEquals(2, viewModel.state.value.peers.size)
        assertTrue(viewModel.state.value.showIsolationWarning)
    }

    @Test
    fun `no warning when all peers are reachable`() {
        directory.publish(listOf(peer(PeerStatus.REACHABLE)))

        assertFalse(viewModel.state.value.showIsolationWarning)
    }

    private fun peer(status: PeerStatus) = Peer(
        id = DeviceId.random(),
        name = status.name,
        capabilities = PeerCapabilities.FULL,
        address = PeerAddress("10.0.0.2", 47820),
        status = status,
    )

    private class RecordingEngine : PeerDiscoveryEngine {
        var lastIdentity: DeviceIdentity? = null

        override suspend fun run(identity: DeviceIdentity, settings: NetworkSettings) {
            lastIdentity = identity
            awaitCancellation()
        }
    }

    private class DefaultSettingsRepository : NetworkSettingsRepository {
        override fun observe(): Flow<NetworkSettings> = flowOf(NetworkSettings())
        override suspend fun update(settings: NetworkSettings) = Unit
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

    private class FakeIntercomSwitch : IntercomSwitch {
        override val isOn = MutableStateFlow(true)
        override fun setOn(on: Boolean) {
            isOn.value = on
        }
    }

    private class FakeBatteryOptimization : BatteryOptimization {
        val restricting = MutableStateFlow(false)
        var nextRefresh: Boolean? = null
        override val isRestricting: StateFlow<Boolean> = restricting
        override fun refresh() {
            nextRefresh?.let { restricting.value = it }
        }
    }

    private class FakeLocalNetworkConnection : LocalNetworkConnection {
        override val isConnected = MutableStateFlow(true)
    }

    private class InMemoryGeneralSettingsRepository : GeneralSettingsRepository {
        private val current = MutableStateFlow(GeneralSettings())
        override fun observe(): Flow<GeneralSettings> = current
        override suspend fun update(transform: (GeneralSettings) -> GeneralSettings) {
            current.value = transform(current.value)
        }
    }
}
