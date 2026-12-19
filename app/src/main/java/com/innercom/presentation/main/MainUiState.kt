package com.innercom.presentation.main

import com.innercom.core.domain.identity.DeviceNameError

data class MainUiState(
    val deviceName: String? = null,
    val nameEditor: NameEditorState? = null,
)

data class NameEditorState(
    val text: String,
    val error: DeviceNameError? = null,
)
