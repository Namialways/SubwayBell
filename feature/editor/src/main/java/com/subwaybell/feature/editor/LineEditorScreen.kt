package com.subwaybell.feature.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.subwaybell.core.domain.model.LayoutMode
import com.subwaybell.core.domain.model.Station

data class LineEditorCallbacks(
    val onBack: () -> Unit = {},
    val onOpenTimetableEditor: (String?) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDeleteLine: () -> Unit = {},
    val onConfirmPendingAction: () -> Unit = {},
    val onDismissConfirmation: () -> Unit = {},
    val onUpdateName: (String) -> Unit = {},
    val onUpdateColor: (String) -> Unit = {},
    val onUpdateIsLoop: (Boolean) -> Unit = {},
    val onUpdateLayoutMode: (LayoutMode) -> Unit = {},
    val onSearchQueryChange: (String) -> Unit = {},
    val onNodeSearchQueryChange: (String) -> Unit = {},
    val onAddNode: (Station) -> Unit = {},
    val onSelectNode: (String) -> Unit = {},
    val onOpenNodeDetail: (String) -> Unit = {},
    val onMoveNode: (String, Int) -> Unit = { _, _ -> },
    val onRemoveNode: (String) -> Unit = {},
)

@Composable
fun LineEditorScreen(
    onBack: () -> Unit,
    onOpenTimetableEditor: (String?) -> Unit = {},
    onOpenStationNodeDetail: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: LineEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    LineEditorContent(
        state = state,
        callbacks = LineEditorCallbacks(
            onBack = onBack,
            onOpenTimetableEditor = onOpenTimetableEditor,
            onSave = viewModel::save,
            onDeleteLine = viewModel::deleteLine,
            onConfirmPendingAction = viewModel::confirmPendingAction,
            onDismissConfirmation = viewModel::dismissConfirmation,
            onUpdateName = viewModel::updateName,
            onUpdateColor = viewModel::updateColor,
            onUpdateIsLoop = viewModel::updateIsLoop,
            onUpdateLayoutMode = viewModel::updateLayoutMode,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onNodeSearchQueryChange = viewModel::updateNodeSearchQuery,
            onAddNode = viewModel::addNode,
            onSelectNode = viewModel::selectNode,
            onOpenNodeDetail = { stationId ->
                state.lineId?.let { lineId -> onOpenStationNodeDetail(lineId, stationId) }
            },
            onMoveNode = viewModel::moveNode,
            onRemoveNode = viewModel::removeNode,
        ),
        modifier = modifier,
    )
}

@Composable
fun LineEditorContent(
    state: LineEditorUiState,
    callbacks: LineEditorCallbacks,
    modifier: Modifier = Modifier,
) {
    var showDirtyDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(modifier = modifier) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        EditorHeader(
                            state = state,
                            onBack = {
                                if (state.isDirty) {
                                    showDirtyDialog = true
                                } else {
                                    callbacks.onBack()
                                }
                            },
                            onOpenTimetableEditor = callbacks.onOpenTimetableEditor,
                            onSave = callbacks.onSave,
                            onDeleteLine = callbacks.onDeleteLine,
                        )
                    }
                    item {
                        LineMetadataSection(state = state, callbacks = callbacks)
                    }
                    item {
                        StationSearchSection(state = state, callbacks = callbacks)
                    }
                    item {
                        NodeSequenceSection(state = state, callbacks = callbacks)
                    }
                    state.errorMessage?.let { message ->
                        item {
                            Text(message, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    item {
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    if (showDirtyDialog) {
        AlertDialog(
            modifier = Modifier.testTag("line-editor-dirty-dialog"),
            onDismissRequest = { showDirtyDialog = false },
            title = { Text("放弃未保存修改？") },
            text = { Text("当前线路草稿还没有保存，返回后这些修改不会写入本地数据。") },
            confirmButton = {
                TextButton(
                    modifier = Modifier.testTag("line-editor-discard"),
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

    state.confirmation?.let { confirmation ->
        AlertDialog(
            onDismissRequest = callbacks.onDismissConfirmation,
            title = { Text(if (confirmation.action == LineEditorAction.Delete) "确认删除线路" else "确认保存修改") },
            text = {
                Text(
                    text = "会影响 ${confirmation.impact.stationIds.size} 个站点、" +
                        "${confirmation.impact.routePresetIds.size} 条常用路线、" +
                        "${confirmation.impact.timetableSegmentIds.size} 条时刻表片段。",
                )
            },
            confirmButton = {
                TextButton(onClick = callbacks.onConfirmPendingAction) {
                    Text(if (confirmation.action == LineEditorAction.Delete) "继续删除" else "继续保存")
                }
            },
            dismissButton = {
                TextButton(onClick = callbacks.onDismissConfirmation) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun EditorHeader(
    state: LineEditorUiState,
    onBack: () -> Unit,
    onOpenTimetableEditor: (String?) -> Unit,
    onSave: () -> Unit,
    onDeleteLine: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.testTag("line-editor-back"),
            ) {
                Text("返回")
            }
            Text(
                text = if (state.lineId.isNullOrBlank()) "新建线路" else "编辑线路",
                modifier = Modifier
                    .weight(1f)
                    .testTag("line-editor-title"),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { onOpenTimetableEditor(state.lineId) },
                modifier = Modifier.weight(1f),
            ) {
                Text("时刻表")
            }
            Button(
                onClick = onSave,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (state.isDirty) "保存" else "已保存")
            }
            if (!state.lineId.isNullOrBlank()) {
                OutlinedButton(
                    onClick = onDeleteLine,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("删除线路")
                }
            }
        }
    }
}

@Composable
private fun LineMetadataSection(
    state: LineEditorUiState,
    callbacks: LineEditorCallbacks,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("线路信息", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = state.name,
            onValueChange = callbacks.onUpdateName,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("线路名称") },
            singleLine = true,
        )
        OutlinedTextField(
            value = state.color,
            onValueChange = callbacks.onUpdateColor,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("线路颜色") },
            singleLine = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("环线")
            Switch(checked = state.isLoop, onCheckedChange = callbacks.onUpdateIsLoop)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistChip(
                onClick = {},
                label = { Text("分支：${state.branchType.userVisibleLabel()}") },
            )
            FilterChip(
                selected = state.layoutMode == LayoutMode.Horizontal,
                onClick = { callbacks.onUpdateLayoutMode(LayoutMode.Horizontal) },
                label = { Text("横向") },
            )
            FilterChip(
                selected = state.layoutMode == LayoutMode.Vertical,
                onClick = { callbacks.onUpdateLayoutMode(LayoutMode.Vertical) },
                label = { Text("纵向") },
            )
        }
        HorizontalDivider()
    }
}

@Composable
private fun StationSearchSection(
    state: LineEditorUiState,
    callbacks: LineEditorCallbacks,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("添加站点", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = state.stationSearchQuery,
            onValueChange = callbacks.onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("搜索站点名称") },
            singleLine = true,
        )
        state.stationSearchResults.take(4).forEach { station ->
            StationResultRow(station = station, onAddNode = callbacks.onAddNode)
        }
        if (state.stationGroupSearchResults.isNotEmpty()) {
            Text(
                text = "可能的同名站：" + state.stationGroupSearchResults.take(3).joinToString { it.displayName },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider()
    }
}

@Composable
private fun StationResultRow(
    station: Station,
    onAddNode: (Station) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(station.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = station.userVisibleSummary(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OutlinedButton(onClick = { onAddNode(station) }) {
            Text("添加")
        }
    }
}

@Composable
private fun NodeSequenceSection(
    state: LineEditorUiState,
    callbacks: LineEditorCallbacks,
) {
    val visibleNodes = state.nodes.matchingStationQuery(state.nodeSearchQuery)
    val lineColor = parseLineColor(state.color, MaterialTheme.colorScheme.primary)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("站点顺序", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = state.nodeSearchQuery,
            onValueChange = callbacks.onNodeSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("快速搜索站点") },
            singleLine = true,
        )
        if (state.nodes.isEmpty()) {
            Text(
                text = "还没有站点。先搜索并添加节点。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (visibleNodes.isEmpty()) {
            Text("没有匹配的站点", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            visibleNodes.forEachIndexed { railIndex, node ->
                val originalIndex = state.nodes.indexOfFirst { it.nodeId == node.nodeId }
                NodeRow(
                    node = node,
                    index = originalIndex,
                    count = state.nodes.size,
                    railIndex = railIndex,
                    railCount = visibleNodes.size,
                    selected = node.nodeId == state.selectedNodeId || node.stationId == state.selectedNodeId,
                    canOpenDetail = !state.lineId.isNullOrBlank() && node.stationId.isNotBlank(),
                    lineColor = lineColor,
                    callbacks = callbacks,
                )
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun NodeRow(
    node: LineEditorNodeUiState,
    index: Int,
    count: Int,
    railIndex: Int,
    railCount: Int,
    selected: Boolean,
    canOpenDetail: Boolean,
    lineColor: Color,
    callbacks: LineEditorCallbacks,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("line-editor-node-${node.nodeId}")
            .clickable {
                callbacks.onSelectNode(node.nodeId)
                if (canOpenDetail) {
                    callbacks.onOpenNodeDetail(node.stationId)
                }
            },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MetroRailNode(
            selected = selected,
            showTopLine = railIndex > 0,
            showBottomLine = railIndex < railCount - 1,
            lineColor = lineColor,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${node.order}", style = MaterialTheme.typography.titleSmall)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = node.name.ifBlank { "未命名站点" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = node.userVisibleSummary(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = {
                        callbacks.onSelectNode(node.nodeId)
                        if (canOpenDetail) callbacks.onOpenNodeDetail(node.stationId)
                    },
                    enabled = canOpenDetail,
                ) {
                    Text("详情")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { callbacks.onMoveNode(node.nodeId, index - 1) },
                    enabled = index > 0,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("上移")
                }
                OutlinedButton(
                    onClick = { callbacks.onMoveNode(node.nodeId, index + 1) },
                    enabled = index < count - 1,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("下移")
                }
                OutlinedButton(
                    onClick = { callbacks.onRemoveNode(node.nodeId) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("移除")
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun MetroRailNode(
    selected: Boolean,
    showTopLine: Boolean,
    showBottomLine: Boolean,
    lineColor: Color,
) {
    Column(
        modifier = Modifier.width(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(18.dp)
                .background(if (showTopLine) lineColor else Color.Transparent),
        )
        Box(
            modifier = Modifier
                .size(if (selected) 20.dp else 16.dp)
                .background(MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(if (selected) 12.dp else 8.dp)
                    .background(lineColor, CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(18.dp)
                .background(if (showBottomLine) lineColor else Color.Transparent),
        )
    }
}

private fun parseLineColor(value: String, fallback: Color): Color =
    runCatching { Color(AndroidColor.parseColor(value)) }.getOrDefault(fallback)
