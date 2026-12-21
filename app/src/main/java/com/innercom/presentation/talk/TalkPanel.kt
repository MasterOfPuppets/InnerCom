package com.innercom.presentation.talk

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.innercom.R
import com.innercom.core.domain.audio.AudioOutput
import org.koin.androidx.compose.koinViewModel

@Composable
fun TalkPanel(modifier: Modifier = Modifier, viewModel: TalkViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.onMicrophonePermissionGranted() else viewModel.onMicrophonePermissionDenied()
    }
    val requestMicrophoneIfMissing = {
        val missing = !hasMicrophonePermission(context)
        if (missing) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        missing
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AudioControls(state, onMuteToggle = viewModel::onMuteToggle, onOutputToggle = viewModel::onOutputToggle)
        StatusText(state)
        TargetText(state)
        if (state.canTalkToEveryone && !state.isTalkingToEveryone) {
            HintText(stringResource(R.string.talk_slide_up_hint))
        }
        TalkButton(
            state = state,
            callbacks = TalkGestureCallbacks(
                onPress = { if (requestMicrophoneIfMissing()) null else viewModel.onTalkPressed() },
                onEnterEveryoneZone = viewModel::onTalkToEveryone,
                onRelease = viewModel::onTalkReleased,
            ),
        )
    }
}

/**
 * [onPress] returns null when the gesture must be abandoned (e.g. a permission dialog opened), otherwise
 * whether a talk started. Either way the finger may still slide up to talk to everyone.
 */
private class TalkGestureCallbacks(
    val onPress: () -> Boolean?,
    val onEnterEveryoneZone: () -> Boolean,
    val onRelease: () -> Unit,
)

@Composable
private fun AudioControls(state: TalkUiState, onMuteToggle: () -> Unit, onOutputToggle: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = state.isMuted,
            onClick = onMuteToggle,
            label = { Text(stringResource(if (state.isMuted) R.string.talk_muted else R.string.talk_mute)) },
        )
        AssistChip(
            onClick = onOutputToggle,
            label = { Text(stringResource(switchOutputLabel(state.output))) },
        )
    }
}

/** The chip names the output it switches to, not the one in use. */
@StringRes
private fun switchOutputLabel(current: AudioOutput): Int = when (current) {
    AudioOutput.SPEAKER -> R.string.talk_output_earpiece
    AudioOutput.EARPIECE -> R.string.talk_output_speaker
}

@Composable
private fun StatusText(state: TalkUiState) {
    val incoming = state.incoming
    val text = when {
        state.error != null -> stringResource(messageFor(state.error))
        state.isInCall -> stringResource(R.string.talk_paused_in_call)
        incoming != null -> incomingText(incoming)
        else -> ""
    }
    val color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Text(text = text, color = color, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
}

@Composable
private fun incomingText(incoming: IncomingTalkUi): String {
    val name = incoming.speakerName ?: return stringResource(R.string.talk_receiving_unknown)
    return stringResource(if (incoming.isDirect) R.string.talk_receiving_direct_from else R.string.talk_receiving_from, name)
}

@Composable
private fun TargetText(state: TalkUiState) {
    val target = state.target
    val text = when {
        state.isTalkingToEveryone -> stringResource(R.string.talk_target_everyone)
        target != null && target.muted -> stringResource(R.string.talk_target_muted, target.name)
        target != null -> stringResource(R.string.talk_target, target.name)
        state.hasPeers -> stringResource(R.string.talk_target_choose)
        else -> stringResource(R.string.talk_target_nobody)
    }
    Text(text = text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun TalkButton(state: TalkUiState, callbacks: TalkGestureCallbacks) {
    val currentCallbacks by rememberUpdatedState(callbacks)
    val enabled = state.canTalkToTarget || state.canTalkToEveryone || state.isTransmitting
    Surface(
        shape = CircleShape,
        color = buttonColor(state),
        modifier = Modifier
            .size(BUTTON_SIZE)
            .pointerInput(enabled) { if (enabled) detectTalkGesture { currentCallbacks } },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(buttonLabel(state)),
                style = MaterialTheme.typography.titleMedium,
                color = buttonTextColor(state),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Press to talk to the target; slide above the button to switch to everyone until release. */
private suspend fun PointerInputScope.detectTalkGesture(
    callbacks: () -> TalkGestureCallbacks,
) = awaitEachGesture {
    val down = awaitFirstDown()
    var talking = callbacks().onPress() ?: return@awaitEachGesture
    var toEveryone = false
    val everyoneZoneY = -EVERYONE_ZONE_OFFSET.toPx()
    while (true) {
        val change: PointerInputChange = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
        if (!change.pressed) break
        change.consume()
        if (!toEveryone && change.position.y < everyoneZoneY && callbacks().onEnterEveryoneZone()) {
            toEveryone = true
            talking = true
        }
    }
    if (talking) callbacks().onRelease()
}

@Composable
private fun buttonColor(state: TalkUiState): Color = when {
    state.isTransmitting -> MaterialTheme.colorScheme.error
    state.canTalkToTarget -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.surfaceVariant
}

@Composable
private fun buttonTextColor(state: TalkUiState): Color = when {
    state.isTransmitting -> MaterialTheme.colorScheme.onError
    state.canTalkToTarget -> MaterialTheme.colorScheme.onPrimary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@StringRes
private fun buttonLabel(state: TalkUiState): Int = when {
    state.isTransmitting -> R.string.talk_button_transmitting
    state.isInCall -> R.string.talk_button_in_call
    state.isChannelBusy -> R.string.talk_button_busy
    else -> R.string.talk_button_idle
}

@StringRes
private fun messageFor(error: TalkError): Int = when (error) {
    TalkError.MICROPHONE_PERMISSION_DENIED -> R.string.talk_error_permission
    TalkError.MICROPHONE_UNAVAILABLE -> R.string.talk_error_microphone
}

private fun hasMicrophonePermission(context: Context) =
    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

private val BUTTON_SIZE = 160.dp
private val EVERYONE_ZONE_OFFSET = 48.dp
