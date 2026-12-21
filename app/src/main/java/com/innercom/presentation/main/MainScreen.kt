package com.innercom.presentation.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.innercom.R
import com.innercom.core.domain.model.DeviceId
import com.innercom.presentation.settings.SettingsSheet
import com.innercom.presentation.talk.TalkPanel
import com.innercom.presentation.talk.TalkViewModel
import com.innercom.presentation.theme.InnerComTheme
import org.koin.androidx.compose.koinViewModel

@Composable
fun MainScreen(viewModel: MainViewModel = koinViewModel(), talkViewModel: TalkViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val talkState by talkViewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    MainContent(
        state = state,
        actions = NameActions(
            onRenameClick = viewModel::onRenameClick,
            onNameTextChange = viewModel::onNameTextChange,
            onRandomNameClick = viewModel::onRandomNameClick,
            onConfirm = viewModel::onRenameConfirm,
            onDismiss = viewModel::onRenameDismiss,
        ),
        onSwitchChange = viewModel::onSwitchChange,
        selection = PeerSelection(talkState.target?.id, talkViewModel::onPeerClick),
        talkPanel = { TalkPanel(viewModel = talkViewModel) },
        permissionCard = { LocalNetworkPermissionCard(onResult = viewModel::onLocalNetworkPermissionChanged) },
        batteryCard = { BatteryWarning(viewModel::onBatteryStateChanged, viewModel::onBatteryWarningDismiss) },
    )
}

@Composable
private fun MainContent(
    state: MainUiState,
    actions: NameActions,
    onSwitchChange: (Boolean) -> Unit = {},
    selection: PeerSelection = PeerSelection(null) {},
    talkPanel: @Composable () -> Unit = {},
    permissionCard: @Composable () -> Unit = {},
    batteryCard: @Composable () -> Unit = {},
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(isOn = state.isOn, onSwitchChange = onSwitchChange, onSettingsClick = { showSettings = true })
            state.deviceName?.let { DeviceNameCard(it, actions.onRenameClick) }
            if (!state.isOn) {
                OffNotice(Modifier.weight(1f))
                return@Column
            }
            if (state.needsLocalNetworkPermission) permissionCard()
            if (state.showNoNetworkWarning) NoNetworkWarning()
            if (state.showIsolationWarning) IsolationWarning()
            if (state.showBatteryWarning) batteryCard()
            PeerList(
                peers = state.peers,
                selectedPeerId = selection.selectedPeerId,
                onPeerClick = selection.onPeerClick,
                modifier = Modifier.weight(1f),
            )
            talkPanel()
        }
    }
    state.nameEditor?.let { RenameDeviceDialog(it, actions) }
    if (showSettings) SettingsSheet(onDismiss = { showSettings = false })
}

@Composable
private fun Header(isOn: Boolean, onSwitchChange: (Boolean) -> Unit, onSettingsClick: () -> Unit) {
    val switchLabel = stringResource(R.string.intercom_switch)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onSettingsClick) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.settings_title))
        }
        Switch(
            checked = isOn,
            onCheckedChange = onSwitchChange,
            modifier = Modifier.semantics { contentDescription = switchLabel },
        )
    }
}

@Composable
private fun OffNotice(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.intercom_off_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.intercom_off_message), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DeviceNameCard(deviceName: String, onRenameClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.device_name_label),
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = deviceName,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            TextButton(onClick = onRenameClick) {
                Text(stringResource(R.string.device_name_rename))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MainContentPreview() {
    InnerComTheme {
        MainContent(
            state = MainUiState(deviceName = "Groovy Lamarr"),
            actions = NameActions(),
        )
    }
}


private class PeerSelection(val selectedPeerId: DeviceId?, val onPeerClick: (DeviceId) -> Unit)
