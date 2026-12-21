package com.innercom.presentation.main

import com.innercom.core.domain.identity.DeviceNameError
import com.innercom.core.domain.model.Peer
import com.innercom.core.domain.model.PeerStatus

data class MainUiState(
    val deviceName: String? = null,
    val nameEditor: NameEditorState? = null,
    val peers: List<Peer> = emptyList(),
    val needsLocalNetworkPermission: Boolean = false,
    val isOn: Boolean = true,
    val isOnLocalNetwork: Boolean = true,
    val showBatteryWarning: Boolean = false,
) {
    /** With peers listed the network clearly works, e.g. when this phone is itself the hotspot. */
    val showNoNetworkWarning: Boolean
        get() = !isOnLocalNetwork && peers.isEmpty()

    val showIsolationWarning: Boolean
        get() = peers.any { it.status == PeerStatus.UNREACHABLE }
}

data class NameEditorState(
    val text: String,
    val error: DeviceNameError? = null,
)
