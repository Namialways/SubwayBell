package com.subwaybell.feature.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.hilt.navigation.compose.hiltViewModel
import com.subwaybell.core.data.repository.TimetableRuleType
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.Station

@Composable
fun TimetableEditorScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TimetableEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    TimetableEditorContent(
        state = state,
        callbacks = TimetableEditorCallbacks(
            onBack = onBack,
            onSave = viewModel::save,
            onRequestLineChange = viewModel::requestLineChange,
            onConfirmLineSwitch = viewModel::confirmLineSwitch,
            onDismissLineSwitch = viewModel::dismissLineSwitch,
            onRequestProfileChange = viewModel::requestProfileChange,
            onConfirmProfileSwitch = viewModel::confirmProfileSwitch,
            onDismissProfileSwitch = viewModel::dismissProfileSwitch,
            onUpdateSelectedProfileName = viewModel::updateSelectedProfileName,
            onUpdateSelectedProfileRuleType = viewModel::updateSelectedProfileRuleType,
            onToggleSelectedProfileDefault = viewModel::toggleSelectedProfileDefault,
            onAddProfile = viewModel::addProfile,
            onCopySelectedProfile = viewModel::copySelectedProfile,
            onDeleteSelectedProfile = viewModel::deleteSelectedProfile,
            onSelectSegment = viewModel::selectSegment,
            onUpdateSelectedSegmentFromStationId = viewModel::updateSelectedSegmentFromStationId,
            onUpdateSelectedSegmentToStationId = viewModel::updateSelectedSegmentToStationId,
            onUpdateSelectedSegmentDurationSeconds = viewModel::updateSelectedSegmentDurationSeconds,
            onUpdateStationSearchQuery = viewModel::updateStationSearchQuery,
            onJumpToSearchResult = viewModel::jumpToSearchResult,
            onSetSearchResultAsFrom = viewModel::setSearchResultAsFrom,
            onSetSearchResultAsTo = viewModel::setSearchResultAsTo,
            onAddSegment = viewModel::addSegment,
            onInsertSegmentBefore = viewModel::insertSegmentBefore,
            onInsertSegmentAfter = viewModel::insertSegmentAfter,
            onCopyPreviousSegment = viewModel::copyPreviousSegment,
            onCopyNextSegment = viewModel::copyNextSegment,
            onDeleteSelectedSegment = viewModel::deleteSelectedSegment,
            onConfirmContinuityWarning = viewModel::confirmContinuityWarning,
            onDismissContinuityWarning = viewModel::dismissContinuityWarning,
        ),
        modifier = modifier,
    )
}

@Composable
fun TimetableEditorContent(
    state: TimetableEditorUiState,
    callbacks: TimetableEditorCallbacks,
    modifier: Modifier = Modifier,
) {
    var showDirtyDialog by rememberSaveable { mutableStateOf(false) }
    Scaffold(modifier = modifier) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val wide = maxWidth >= 840.dp
            val shellModifier = Modifier
                .fillMaxSize()
                .testTag(if (wide) "timetable-editor-split" else "timetable-editor-stack")

            if (state.isLoading) {
                Box(modifier = shellModifier, contentAlignment = Alignment.Center) {
                    Text("加载中")
                }
            } else if (wide) {
                Row(
                    modifier = shellModifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TimetableEditorListPane(
                        state = state,
                        callbacks = callbacks,
                        onBack = {
                            if (state.isDirty) {
                                showDirtyDialog = true
                            } else {
                                callbacks.onBack()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TimetableEditorDetailPane(
                        state = state,
                        callbacks = callbacks,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(
                    modifier = shellModifier
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TimetableEditorListPane(
                        state = state,
                        callbacks = callbacks,
                        onBack = {
                            if (state.isDirty) {
                                showDirtyDialog = true
                            } else {
                                callbacks.onBack()
                            }
                        },
                    )
                    TimetableEditorDetailPane(state = state, callbacks = callbacks)
                }
            }
        }
    }

    if (showDirtyDialog) {
        AlertDialog(
            modifier = Modifier.testTag("timetable-editor-dirty-dialog"),
            onDismissRequest = { showDirtyDialog = false },
            title = { Text("放弃修改？") },
            text = { Text("未保存的修改将会丢失。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDirtyDialog = false
                        callbacks.onBack()
                    },
                ) {
                    Text("放弃")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDirtyDialog = false }) {
                    Text("继续编辑")
                }
            },
        )
    }

    state.pendingLineSwitch?.let {
        AlertDialog(
            modifier = Modifier.testTag("timetable-editor-line-switch-dialog"),
            onDismissRequest = callbacks.onDismissLineSwitch,
            title = { Text("切换线路？") },
            text = { Text("当前线路有未保存的修改。") },
            confirmButton = {
                TextButton(onClick = callbacks.onConfirmLineSwitch) {
                    Text("切换")
                }
            },
            dismissButton = {
                TextButton(onClick = callbacks.onDismissLineSwitch) {
                    Text("取消")
                }
            },
        )
    }

    state.pendingProfileSwitch?.let {
        AlertDialog(
            modifier = Modifier.testTag("timetable-editor-profile-switch-dialog"),
            onDismissRequest = callbacks.onDismissProfileSwitch,
            title = { Text("切换时刻表？") },
            text = { Text("当前时刻表有未保存的修改。") },
            confirmButton = {
                TextButton(onClick = callbacks.onConfirmProfileSwitch) {
                    Text("切换")
                }
            },
            dismissButton = {
                TextButton(onClick = callbacks.onDismissProfileSwitch) {
                    Text("取消")
                }
            },
        )
    }

    state.continuityWarning?.let { warning ->
        AlertDialog(
            modifier = Modifier.testTag("timetable-editor-continuity-dialog"),
            onDismissRequest = callbacks.onDismissContinuityWarning,
            title = { Text("连续性提醒") },
            text = { Text(warning.message) },
            confirmButton = {
                TextButton(onClick = callbacks.onConfirmContinuityWarning) {
                    Text("继续")
                }
            },
            dismissButton = {
                TextButton(onClick = callbacks.onDismissContinuityWarning) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun TimetableEditorListPane(
    state: TimetableEditorUiState,
    callbacks: TimetableEditorCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HeaderRow(state = state, callbacks = callbacks, onBack = onBack)
        ProfileSection(state = state, callbacks = callbacks)
        SegmentSection(state = state, callbacks = callbacks)
        SearchSection(state = state, callbacks = callbacks)
        state.errorMessage?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun TimetableEditorDetailPane(
    state: TimetableEditorUiState,
    callbacks: TimetableEditorCallbacks,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DetailSection(state = state, callbacks = callbacks)
    }
}

@Composable
private fun HeaderRow(
    state: TimetableEditorUiState,
    callbacks: TimetableEditorCallbacks,
    onBack: () -> Unit,
) {
    var lineMenuOpen by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.testTag("timetable-editor-back"),
            ) {
                Text("返回")
            }
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { lineMenuOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(state.selectedLine?.name ?: "选择线路", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                DropdownMenu(
                    expanded = lineMenuOpen,
                    onDismissRequest = { lineMenuOpen = false },
                ) {
                    state.lines.forEach { line ->
                        DropdownMenuItem(
                            text = { Text(line.name) },
                            onClick = {
                                lineMenuOpen = false
                                callbacks.onRequestLineChange(line.lineId)
                            },
                        )
                    }
                }
            }
            Button(
                onClick = callbacks.onSave,
                modifier = Modifier.testTag("timetable-editor-save"),
                enabled = state.selectedLineId != null && !state.isSaving,
            ) {
                Text(if (state.isSaving) "保存中" else "保存")
            }
        }
    }
}

@Composable
private fun ProfileSection(
    state: TimetableEditorUiState,
    callbacks: TimetableEditorCallbacks,
) {
    var profileMenuOpen by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("时刻表", style = MaterialTheme.typography.titleMedium)
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { profileMenuOpen = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("timetable-editor-profile-dropdown"),
                enabled = state.profiles.isNotEmpty(),
            ) {
                Text(
                    text = state.selectedProfile?.name ?: "选择时刻表",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DropdownMenu(
                expanded = profileMenuOpen,
                onDismissRequest = { profileMenuOpen = false },
            ) {
                state.profiles.forEach { profile ->
                    DropdownMenuItem(
                        modifier = Modifier.testTag("timetable-editor-profile-option-${profile.profileId}"),
                        text = {
                            Text(
                                text = profile.name + if (profile.isDefault) "（默认）" else "",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        onClick = {
                            profileMenuOpen = false
                            callbacks.onRequestProfileChange(profile.profileId)
                        },
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = callbacks.onAddProfile) { Text("新增") }
            OutlinedButton(onClick = callbacks.onCopySelectedProfile) { Text("复制") }
            OutlinedButton(onClick = callbacks.onDeleteSelectedProfile) { Text("删除") }
        }
        state.profiles.forEach { profile ->
            val isSelected = profile.profileId == state.selectedProfileId
            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = { callbacks.onRequestProfileChange(profile.profileId) },
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(profile.profileId)
                    if (isSelected) {
                        OutlinedTextField(
                            value = profile.name,
                            onValueChange = callbacks.onUpdateSelectedProfileName,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("名称") },
                        )
                    } else {
                        Text(profile.name)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(profile.ruleType.storedValue)
                        if (isSelected) {
                            Switch(
                                checked = profile.isDefault,
                                onCheckedChange = callbacks.onToggleSelectedProfileDefault,
                            )
                        } else {
                            Text(if (profile.isDefault) "默认" else "")
                        }
                    }
                    if (isSelected) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = profile.ruleType == TimetableRuleType.Weekday,
                                onClick = { callbacks.onUpdateSelectedProfileRuleType(TimetableRuleType.Weekday) },
                                label = { Text("工作日") },
                            )
                            FilterChip(
                                selected = profile.ruleType == TimetableRuleType.Weekend,
                                onClick = { callbacks.onUpdateSelectedProfileRuleType(TimetableRuleType.Weekend) },
                                label = { Text("周末") },
                            )
                            FilterChip(
                                selected = profile.ruleType == TimetableRuleType.Holiday,
                                onClick = { callbacks.onUpdateSelectedProfileRuleType(TimetableRuleType.Holiday) },
                                label = { Text("节假日") },
                            )
                            FilterChip(
                                selected = profile.ruleType == TimetableRuleType.Special,
                                onClick = { callbacks.onUpdateSelectedProfileRuleType(TimetableRuleType.Special) },
                                label = { Text("特殊日") },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentSection(
    state: TimetableEditorUiState,
    callbacks: TimetableEditorCallbacks,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("区间耗时", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = callbacks.onAddSegment) { Text("新增") }
            OutlinedButton(onClick = callbacks.onInsertSegmentBefore) { Text("前插") }
            OutlinedButton(onClick = callbacks.onInsertSegmentAfter) { Text("后插") }
            OutlinedButton(onClick = callbacks.onDeleteSelectedSegment) { Text("删除") }
        }
        state.selectedProfileSegments.forEach { segment ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = { callbacks.onSelectSegment(segment.segmentId) },
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("${segment.fromStationId} -> ${segment.toStationId}")
                    Text("${segment.durationSeconds} 秒")
                    Text("来源：${segment.sourceType.toSegmentSourceLabel()}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SearchSection(
    state: TimetableEditorUiState,
    callbacks: TimetableEditorCallbacks,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("站点搜索", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = state.stationSearchQuery,
            onValueChange = callbacks.onUpdateStationSearchQuery,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("搜索") },
        )
        state.stationSearchResults.take(6).forEach { station ->
            SearchResultRow(
                station = station,
                onJump = callbacks.onJumpToSearchResult,
                onUseAsFrom = callbacks.onSetSearchResultAsFrom,
                onUseAsTo = callbacks.onSetSearchResultAsTo,
            )
        }
    }
}

@Composable
private fun SearchResultRow(
    station: Station,
    onJump: (String) -> Unit,
    onUseAsFrom: (String) -> Unit,
    onUseAsTo: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(station.name)
            Text(station.stationGroupId, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onJump(station.stationId) }) { Text("跳转") }
                OutlinedButton(onClick = { onUseAsFrom(station.stationId) }) { Text("设为起点") }
                OutlinedButton(onClick = { onUseAsTo(station.stationId) }) { Text("设为终点") }
            }
        }
    }
}

@Composable
private fun DetailSection(
    state: TimetableEditorUiState,
    callbacks: TimetableEditorCallbacks,
) {
    val selected = state.selectedSegment
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("区间详情", style = MaterialTheme.typography.titleMedium)
        if (selected == null) {
            Text("选择一个区间后进行编辑。")
            return
        }
        OutlinedTextField(
            value = selected.fromStationId,
            onValueChange = callbacks.onUpdateSelectedSegmentFromStationId,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("起点") },
        )
        OutlinedTextField(
            value = selected.toStationId,
            onValueChange = callbacks.onUpdateSelectedSegmentToStationId,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("终点") },
        )
        OutlinedTextField(
            value = selected.durationSeconds.toString(),
            onValueChange = callbacks.onUpdateSelectedSegmentDurationSeconds,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("耗时(秒)") },
        )
        Text("来源：${selected.sourceType.toSegmentSourceLabel()}", style = MaterialTheme.typography.bodySmall)
    }
}

private fun String.toSegmentSourceLabel(): String =
    when (this) {
        "timeDelta" -> "官方推导"
        "distanceEstimate" -> "站间距估算"
        "manualFallback" -> "兜底估算"
        "userCalibration" -> "用户校准"
        else -> "未知来源"
    }
