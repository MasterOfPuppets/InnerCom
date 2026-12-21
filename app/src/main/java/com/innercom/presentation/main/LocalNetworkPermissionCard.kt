package com.innercom.presentation.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.innercom.R
import com.innercom.data.permission.AndroidLocalNetworkAccess

/** Shown when the permission was refused during onboarding, since nothing works without it. */
@Composable
fun LocalNetworkPermissionCard(onResult: () -> Unit) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onResult() }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.local_network_permission_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.local_network_permission_body),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = { launcher.launch(AndroidLocalNetworkAccess.PERMISSION) }) {
                Text(stringResource(R.string.local_network_permission_allow))
            }
        }
    }
}
