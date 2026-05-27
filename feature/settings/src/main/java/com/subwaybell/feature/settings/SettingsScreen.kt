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
                    viewModel.reportArchiveFileReadFailure(error.message ?: "未知错误")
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
                Text("设置", style = MaterialTheme.typography.headlineSmall)
                OutlinedButton(onClick = onBack) {
                    Text("返回")
                }
            }
            SettingRow(title = "提前提醒") {
                OutlinedButton(
                    onClick = { viewModel.setAdvanceStationCount(settings.advanceStationCount - 1) },
                ) {
                    Text("-")
                }
                Text("${settings.advanceStationCount} 站")
                OutlinedButton(
                    onClick = { viewModel.setAdvanceStationCount(settings.advanceStationCount + 1) },
                ) {
                    Text("+")
                }
            }
            SettingRow(title = "换乘提醒") {
                AlertModeChip("震动", AlertMode.Vibrate, settings.transferAlertMode, viewModel::setTransferAlertMode)
                AlertModeChip("铃声", AlertMode.Sound, settings.transferAlertMode, viewModel::setTransferAlertMode)
            }
            SettingRow(title = "终点提醒") {
                AlertModeChip("震动", AlertMode.Vibrate, settings.destinationAlertMode, viewModel::setDestinationAlertMode)
                AlertModeChip("铃声", AlertMode.Sound, settings.destinationAlertMode, viewModel::setDestinationAlertMode)
            }
            SettingRow(title = "时刻表类型") {
                listOf(CalendarMode.Auto, CalendarMode.Workday, CalendarMode.Weekend, CalendarMode.Holiday).forEach { mode ->
                    FilterChip(
                        selected = settings.calendarMode == mode,
                        onClick = { viewModel.setCalendarMode(mode) },
                        label = { Text(mode.label()) },
                    )
                }
            }
            SettingRow(title = "换乘定位纠偏") {
                Switch(
                    checked = settings.enableTransferLocationCorrection,
                    onCheckedChange = viewModel::setTransferLocationCorrection,
                )
            }
            SettingRow(title = "终点定位纠偏") {
                Switch(
                    checked = settings.enableDestinationLocationCorrection,
                    onCheckedChange = viewModel::setDestinationLocationCorrection,
                )
            }
            SettingRow(title = "数据") {
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                    enabled = !state.dataBusy,
                ) {
                    Text("导入 JSON")
                }
                OutlinedButton(
                    onClick = viewModel::prepareArchiveExport,
                    enabled = !state.dataBusy,
                ) {
                    Text("导出 JSON")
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
        CalendarMode.Auto -> "自动"
        CalendarMode.Workday -> "工作日"
        CalendarMode.Weekend -> "周末"
        CalendarMode.Holiday -> "节假日"
        CalendarMode.Special -> "特殊日"
    }

private suspend fun writeJsonToUri(context: Context, uri: android.net.Uri, json: String) {
    withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.write(json)
        } ?: error("无法打开导出文件")
    }
}

private suspend fun readJsonFromUri(context: Context, uri: android.net.Uri): String =
    withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            reader.readText()
        } ?: error("无法打开导入文件")
    }
