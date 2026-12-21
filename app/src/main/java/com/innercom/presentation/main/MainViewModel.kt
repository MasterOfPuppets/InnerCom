package com.innercom.presentation.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.innercom.core.domain.discovery.ObservePeersUseCase
import com.innercom.core.domain.identity.DeviceNameGenerator
import com.innercom.core.domain.identity.InitializeDeviceIdentityUseCase
import com.innercom.core.domain.identity.ObserveDeviceIdentityUseCase
import com.innercom.core.domain.identity.RenameDeviceUseCase
import com.innercom.core.domain.identity.RenameResult
import com.innercom.core.domain.network.LocalNetworkConnection
import com.innercom.core.domain.permission.BatteryOptimization
import com.innercom.core.domain.permission.LocalNetworkAccess
import com.innercom.core.domain.settings.ObserveGeneralSettingsUseCase
import com.innercom.core.domain.settings.UpdateGeneralSettingsUseCase
import com.innercom.service.IntercomSwitch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val initializeDeviceIdentity: InitializeDeviceIdentityUseCase,
    private val observeDeviceIdentity: ObserveDeviceIdentityUseCase,
    private val renameDevice: RenameDeviceUseCase,
    private val nameGenerator: DeviceNameGenerator,
    private val observePeers: ObservePeersUseCase,
    private val localNetworkAccess: LocalNetworkAccess,
    private val intercomSwitch: IntercomSwitch,
    private val batteryOptimization: BatteryOptimization,
    private val localNetworkConnection: LocalNetworkConnection,
    private val observeGeneralSettings: ObserveGeneralSettingsUseCase,
    private val updateGeneralSettings: UpdateGeneralSettingsUseCase,
) : ViewModel() {

    private val mutableState = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch { initializeDeviceIdentity() }
        viewModelScope.launch { collectIdentity() }
        viewModelScope.launch { collectPeers() }
        viewModelScope.launch { collectLocalNetworkAccess() }
        viewModelScope.launch { intercomSwitch.isOn.collect { on -> mutableState.update { it.copy(isOn = on) } } }
        viewModelScope.launch { collectBatteryWarning() }
        viewModelScope.launch { localNetworkConnection.isConnected.collect { on -> mutableState.update { it.copy(isOnLocalNetwork = on) } } }
    }

    /** The user may have changed permissions or battery settings while away. */
    fun onResume() {
        localNetworkAccess.refresh()
        batteryOptimization.refresh()
    }

    fun onBatteryStateChanged() {
        batteryOptimization.refresh()
    }

    fun onBatteryWarningDismiss() {
        viewModelScope.launch { updateGeneralSettings { it.copy(batteryWarningDismissed = true) } }
    }

    fun onSwitchChange(on: Boolean) {
        intercomSwitch.setOn(on)
    }

    /** Called after the permission dialog and whenever the screen resumes (the user may have used settings). */
    fun onLocalNetworkPermissionChanged() {
        localNetworkAccess.refresh()
    }

    fun onRenameClick() {
        val currentName = mutableState.value.deviceName ?: return
        updateEditor(NameEditorState(text = currentName))
    }

    fun onNameTextChange(text: String) {
        updateEditor(NameEditorState(text = text))
    }

    fun onRandomNameClick() {
        updateEditor(NameEditorState(text = nameGenerator.generate()))
    }

    fun onRenameDismiss() {
        updateEditor(null)
    }

    fun onRenameConfirm() {
        val editor = mutableState.value.nameEditor ?: return
        viewModelScope.launch { applyRename(editor.text) }
    }

    private suspend fun collectIdentity() {
        observeDeviceIdentity().collect { identity ->
            mutableState.update { it.copy(deviceName = identity.name) }
        }
    }

    private suspend fun collectPeers() {
        observePeers().collect { peers ->
            mutableState.update { it.copy(peers = peers) }
        }
    }

    private suspend fun collectBatteryWarning() {
        combine(batteryOptimization.isRestricting, observeGeneralSettings()) { restricting, settings ->
            restricting && !settings.batteryWarningDismissed
        }.collect { show -> mutableState.update { it.copy(showBatteryWarning = show) } }
    }

    private suspend fun collectLocalNetworkAccess() {
        localNetworkAccess.isGranted.collect { granted ->
            mutableState.update { it.copy(needsLocalNetworkPermission = !granted) }
        }
    }

    private suspend fun applyRename(text: String) {
        when (val result = renameDevice(text)) {
            RenameResult.Success -> updateEditor(null)
            is RenameResult.Invalid -> updateEditor(NameEditorState(text = text, error = result.error))
        }
    }

    private fun updateEditor(editor: NameEditorState?) {
        mutableState.update { it.copy(nameEditor = editor) }
    }
}
