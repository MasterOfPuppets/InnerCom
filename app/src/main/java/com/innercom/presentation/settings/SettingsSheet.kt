package com.innercom.presentation.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.innercom.R
import com.innercom.core.domain.settings.ToneStyle
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(onDismiss: () -> Unit, viewModel: SettingsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)
            ToneVolume(state.toneVolumePercent, viewModel::onToneVolumeChange, viewModel::onToneVolumeChangeFinished)
            ToneStyles(state.toneStyle)
            SwitchRow(R.string.settings_vibration, null, state.vibrationEnabled, viewModel::onVibrationChange)
            SwitchRow(
                R.string.settings_random_name,
                R.string.settings_random_name_hint,
                state.randomNameOnLaunch,
                viewModel::onRandomNameOnLaunchChange,
            )
        }
    }
}

@Composable
private fun ToneVolume(percent: Int, onChange: (Int) -> Unit, onChangeFinished: () -> Unit) {
    Column {
        Text(stringResource(R.string.settings_tone_volume, percent), style = MaterialTheme.typography.bodyLarge)
        val sliderState = rememberSliderState(percent.toFloat(), trackRange = 0f..100f)
        sliderState.value = percent.toFloat()
        Slider(
            state = sliderState,
            onValueChange = { onChange(it.toInt()) },
            onValueChangeFinished = onChangeFinished,
        )
    }
}

/** Only one style exists for now; the row is here so more can be added without a new layout. */
@Composable
private fun ToneStyles(selected: ToneStyle) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.settings_tone_style), style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToneStyle.entries.forEach { style ->
                FilterChip(selected = style == selected, onClick = {}, label = { Text(stringResource(labelOf(style))) })
            }
        }
    }
}

@StringRes
private fun labelOf(style: ToneStyle): Int = when (style) {
    ToneStyle.CLASSIC -> R.string.settings_tone_style_classic
}

@Composable
private fun SwitchRow(@StringRes title: Int, @StringRes hint: Int?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            hint?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}