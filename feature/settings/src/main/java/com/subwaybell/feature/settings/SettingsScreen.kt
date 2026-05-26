package com.subwaybell.feature.settings

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val settings = state.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pendingExport = rememberUpdatedState(state.pendingExport)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val export = pendingExport.value ?: return@rememberLauncherForActivityResult viewModel.cancelArchiveExport()
        if (uri == null) {
            viewModel.cancelArchiveExport()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            runCatching {
                writeJsonToUri(context, uri, export.json)
            }.onSuccess {
                viewModel.finishArchiveExport(null)
            }.onFailure { error ->
                viewModel.finishArchiveExport(error.message)
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                readJsonFromUri(context, uri)
            }.onSuccess(viewModel::importArchiveJson)
                .onFailure { error ->
                    viewModel.reportArchiveFileReadFailure(error.message ?: "unknown error")
                }
        }
    }

    LaunchedEffect(state.pendingExport) {
        val export = state.pendingExport ?: return@LaunchedEffect
        exportLauncher.launch(export.fileName)
    }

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
            SettingRow(title = "Data") {
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                    enabled = !state.dataBusy,
                ) {
                    Text("Import JSON")
                }
                OutlinedButton(
                    onClick = viewModel::prepareArchiveExport,
                    enabled = !state.dataBusy,
                ) {
                    Text("Export JSON")
                }
            }
            state.dataMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

private suspend fun writeJsonToUri(context: Context, uri: android.net.Uri, json: String) {
    withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.write(json)
        } ?: error("Cannot open export file")
    }
}

private suspend fun readJsonFromUri(context: Context, uri: android.net.Uri): String =
    withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            reader.readText()
        } ?: error("Cannot open imported file")
    }
