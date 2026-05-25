package com.subwaybell.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val settings = state.settings

    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Settings", style = MaterialTheme.typography.headlineSmall)
                OutlinedButton(onClick = onBack) {
                    Text("Back")
                }
            }
            SettingRow(title = "Advance reminder") {
                OutlinedButton(
                    onClick = { viewModel.setAdvanceStationCount(settings.advanceStationCount - 1) },
                ) {
                    Text("-")
                }
                Text("${settings.advanceStationCount} station")
                OutlinedButton(
                    onClick = { viewModel.setAdvanceStationCount(settings.advanceStationCount + 1) },
                ) {
                    Text("+")
                }
            }
            SettingRow(title = "Transfer alert") {
                AlertModeChip("Vibrate", AlertMode.Vibrate, settings.transferAlertMode, viewModel::setTransferAlertMode)
                AlertModeChip("Sound", AlertMode.Sound, settings.transferAlertMode, viewModel::setTransferAlertMode)
            }
            SettingRow(title = "Destination alert") {
                AlertModeChip("Vibrate", AlertMode.Vibrate, settings.destinationAlertMode, viewModel::setDestinationAlertMode)
                AlertModeChip("Sound", AlertMode.Sound, settings.destinationAlertMode, viewModel::setDestinationAlertMode)
            }
            SettingRow(title = "Schedule") {
                listOf(CalendarMode.Auto, CalendarMode.Workday, CalendarMode.Weekend, CalendarMode.Holiday).forEach { mode ->
                    FilterChip(
                        selected = settings.calendarMode == mode,
                        onClick = { viewModel.setCalendarMode(mode) },
                        label = { Text(mode.label()) },
                    )
                }
            }
            SettingRow(title = "Transfer location correction") {
                Switch(
                    checked = settings.enableTransferLocationCorrection,
                    onCheckedChange = viewModel::setTransferLocationCorrection,
                )
            }
            SettingRow(title = "Destination location correction") {
                Switch(
                    checked = settings.enableDestinationLocationCorrection,
                    onCheckedChange = viewModel::setDestinationLocationCorrection,
                )
            }
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    content: @Composable RowScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun AlertModeChip(
    label: String,
    mode: AlertMode,
    selectedMode: AlertMode,
    onSelected: (AlertMode) -> Unit,
) {
    FilterChip(
        selected = mode == selectedMode,
        onClick = { onSelected(mode) },
        label = { Text(label) },
    )
}

private fun CalendarMode.label(): String =
    when (this) {
        CalendarMode.Auto -> "Auto"
        CalendarMode.Workday -> "Workday"
        CalendarMode.Weekend -> "Weekend"
        CalendarMode.Holiday -> "Holiday"
        CalendarMode.Special -> "Special"
    }
