package com.innercom.presentation.talk

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.innercom.R
import org.koin.androidx.compose.koinViewModel

@Composable
fun TalkPanel(modifier: Modifier = Modifier, viewModel: TalkViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) viewModel.onMicrophonePermissionDenied()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusText(state)
        TalkButton(
            isTransmitting = state.isTransmitting,
            onPress = {
                if (!hasMicrophonePermission(context)) {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    return@TalkButton false
                }
                viewModel.onTalkPressed()
                true
            },
            onRelease = viewModel::onTalkReleased,
        )
    }
}

@Composable
private fun StatusText(state: TalkUiState) {
    val text = when {
        state.error != null -> stringResource(messageFor(state.error))
        state.isReceiving -> state.activeSpeakerName?.let { stringResource(R.string.talk_receiving_from, it) }
            ?: stringResource(R.string.talk_receiving_unknown)
        else -> ""
    }
    val color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Text(text = text, color = color, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
}

/** [onPress] returns whether a transmission started, so a refused press does not trigger [onRelease]. */
@Composable
private fun TalkButton(isTransmitting: Boolean, onPress: () -> Boolean, onRelease: () -> Unit) {
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val color = if (isTransmitting) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        shape = CircleShape,
        color = color,
        modifier = Modifier
            .size(160.dp)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    if (!currentOnPress()) return@detectTapGestures
                    tryAwaitRelease()
                    currentOnRelease()
                })
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(if (isTransmitting) R.string.talk_button_transmitting else R.string.talk_button_idle),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@StringRes
private fun messageFor(error: TalkError): Int = when (error) {
    TalkError.MICROPHONE_PERMISSION_DENIED -> R.string.talk_error_permission
    TalkError.MICROPHONE_UNAVAILABLE -> R.string.talk_error_microphone
}

private fun hasMicrophonePermission(context: Context) =
    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
