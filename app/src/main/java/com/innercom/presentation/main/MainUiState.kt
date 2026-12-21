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
) {
    val showIsolationWarning: Boolean
        get() = peers.any { it.status == PeerStatus.UNREACHABLE }
}

data class NameEditorState(
    val text: String,
    val error: DeviceNameError? = null,
)
