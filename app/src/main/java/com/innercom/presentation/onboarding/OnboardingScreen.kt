package com.innercom.presentation.onboarding

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.innercom.R
import com.innercom.data.permission.AndroidLocalNetworkAccess
import com.innercom.data.power.AndroidBatteryOptimization
import com.innercom.presentation.theme.InnerComTheme

@Composable
fun OnboardingScreen(state: OnboardingUiState.Explaining, onRequestResult: (Boolean) -> Unit, onNotNow: () -> Unit) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onRequestResult)
    val batteryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        onRequestResult(true)
    }
    val onAllow = {
        val permission = permissionOf(state.step)
        if (permission != null) permissionLauncher.launch(permission)
        else batteryLauncher.launch(AndroidBatteryOptimization.exemptionRequest(context))
    }
    OnboardingContent(state, onAllow, onNotNow)
}

@Composable
private fun OnboardingContent(state: OnboardingUiState.Explaining, onAllow: () -> Unit, onNotNow: () -> Unit) {
    val texts = textsOf(state.step)
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_progress, state.position, state.count),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(stringResource(texts.title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(texts.body), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            Button(onClick = onAllow, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(texts.action))
            }
            TextButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.onboarding_not_now))
            }
        }
    }
}

private class StepTexts(@StringRes val title: Int, @StringRes val body: Int, @StringRes val action: Int)

private fun textsOf(step: OnboardingStep) = when (step) {
    OnboardingStep.LOCAL_NETWORK -> StepTexts(
        R.string.onboarding_local_network_title,
        R.string.onboarding_local_network_body,
        R.string.onboarding_allow,
    )
    OnboardingStep.MICROPHONE -> StepTexts(
        R.string.onboarding_microphone_title,
        R.string.onboarding_microphone_body,
        R.string.onboarding_allow,
    )
    OnboardingStep.NOTIFICATIONS -> StepTexts(
        R.string.onboarding_notifications_title,
        R.string.onboarding_notifications_body,
        R.string.onboarding_allow,
    )
    OnboardingStep.BATTERY -> StepTexts(
        R.string.onboarding_battery_title,
        R.string.onboarding_battery_body,
        R.string.onboarding_battery_action,
    )
}

/** Steps are only shown on Android versions where their permission exists. */
@SuppressLint("InlinedApi")
private fun permissionOf(step: OnboardingStep): String? = when (step) {
    OnboardingStep.LOCAL_NETWORK -> AndroidLocalNetworkAccess.PERMISSION
    OnboardingStep.MICROPHONE -> Manifest.permission.RECORD_AUDIO
    OnboardingStep.NOTIFICATIONS -> Manifest.permission.POST_NOTIFICATIONS
    OnboardingStep.BATTERY -> null
}

@Preview
@Composable
private fun OnboardingContentPreview() {
    InnerComTheme {
        OnboardingContent(OnboardingUiState.Explaining(OnboardingStep.MICROPHONE, 2, 4), onAllow = {}, onNotNow = {})
    }
}