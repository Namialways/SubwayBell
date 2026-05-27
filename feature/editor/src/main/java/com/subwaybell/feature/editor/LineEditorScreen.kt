package com.subwaybell.feature.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val onAddNode: (Station) -> Unit = {},
    val onSelectNode: (String) -> Unit = {},
    val onMoveNode: (String, Int) -> Unit = { _, _ -> },
    val onRemoveNode: (String) -> Unit = {},
    val onUpdateSelectedNodeName: (String) -> Unit = {},
    val onUpdateSelectedNodeStationGroupId: (String) -> Unit = {},
    val onUpdateSelectedNodeRadius: (String) -> Unit = {},
    val onUpdateSelectedNodeCoordinates: (String, String) -> Unit = { _, _ -> },
    val onUpdateSelectedNodeTransferStation: (Boolean) -> Unit = {},
)

@Composable
fun LineEditorScreen(
    onBack: () -> Unit,
    onOpenTimetableEditor: (String?) -> Unit = {},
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
            onAddNode = viewModel::addNode,
            onSelectNode = viewModel::selectNode,
            onMoveNode = viewModel::moveNode,
            onRemoveNode = viewModel::removeNode,
            onUpdateSelectedNodeName = viewModel::updateSelectedNodeName,
            onUpdateSelectedNodeStationGroupId = viewModel::updateSelectedNodeStationGroupId,
            onUpdateSelectedNodeRadius = viewModel::updateSelectedNodeRadius,
            onUpdateSelectedNodeCoordinates = viewModel::updateSelectedNodeCoordinates,
            onUpdateSelectedNodeTransferStation = viewModel::updateSelectedNodeTransferStation,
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
    val selectedNode = state.nodes.firstOrNull { node ->
        node.nodeId == state.selectedNodeId || node.stationId == state.selectedNodeId
    }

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
                    item {
                        NodeDetailSection(node = selectedNode, callbacks = callbacks)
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
                        "${confirmation.impact.routePresetIds.size} 个常用路线、" +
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
                label = { Text("分支: ${state.branchType.name}") },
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
            label = { Text("搜索站点或站点组") },
            singleLine = true,
        )
        state.stationSearchResults.take(4).forEach { station ->
            StationResultRow(station = station, onAddNode = callbacks.onAddNode)
        }
        if (state.stationGroupSearchResults.isNotEmpty()) {
            Text(
                text = "匹配站点组: " + state.stationGroupSearchResults.take(3).joinToString { it.displayName },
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
                text = station.stationGroupId,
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("站点顺序", style = MaterialTheme.typography.titleMedium)
        if (state.nodes.isEmpty()) {
            Text(
                text = "还没有站点。先搜索并添加节点。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.nodes.forEachIndexed { index, node ->
                NodeRow(
                    node = node,
                    index = index,
                    count = state.nodes.size,
                    selected = node.nodeId == state.selectedNodeId || node.stationId == state.selectedNodeId,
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
    selected: Boolean,
    callbacks: LineEditorCallbacks,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("line-editor-node-${node.nodeId}"),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
        shape = MaterialTheme.shapes.small,
        onClick = { callbacks.onSelectNode(node.nodeId) },
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = node.order.toString(),
                    style = MaterialTheme.typography.titleMedium,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = node.name.ifBlank { node.stationId.ifBlank { "未命名站点" } },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = node.stationGroupId.ifBlank { "未设置站点组" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
        }
    }
}

@Composable
private fun NodeDetailSection(
    node: LineEditorNodeUiState?,
    callbacks: LineEditorCallbacks,
) {
    var radiusText by rememberSaveable(node?.nodeId) {
        mutableStateOf(node?.radiusMeters?.toString().orEmpty())
    }
    var latitudeText by rememberSaveable(node?.nodeId) {
        mutableStateOf(node?.latitude?.toString().orEmpty())
    }
    var longitudeText by rememberSaveable(node?.nodeId) {
        mutableStateOf(node?.longitude?.toString().orEmpty())
    }

    LaunchedEffect(node?.nodeId, node?.radiusMeters) {
        radiusText = node?.radiusMeters?.toString().orEmpty()
    }
    LaunchedEffect(node?.nodeId, node?.latitude, node?.longitude) {
        latitudeText = node?.latitude?.toString().orEmpty()
        longitudeText = node?.longitude?.toString().orEmpty()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("line-editor-node-detail"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("节点信息", style = MaterialTheme.typography.titleMedium)
        if (node == null) {
            Text(
                text = "选择一个节点后可编辑站点名称、站点组、半径和坐标。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return
        }

        Text(
            text = node.name.ifBlank { node.stationId },
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        OutlinedTextField(
            value = node.name,
            onValueChange = callbacks.onUpdateSelectedNodeName,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("站点名称") },
            singleLine = true,
        )
        OutlinedTextField(
            value = node.stationGroupId,
            onValueChange = callbacks.onUpdateSelectedNodeStationGroupId,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("站点组 ID") },
            singleLine = true,
        )
        OutlinedTextField(
            value = radiusText,
            onValueChange = {
                radiusText = it
                if (it.toIntOrNull()?.takeIf { value -> value > 0 } != null) {
                    callbacks.onUpdateSelectedNodeRadius(it)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("定位半径(米)") },
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = latitudeText,
                onValueChange = {
                    latitudeText = it
                    commitSelectedNodeCoordinates(latitudeText, longitudeText, callbacks)
                },
                modifier = Modifier.weight(1f),
                label = { Text("纬度") },
                singleLine = true,
            )
            OutlinedTextField(
                value = longitudeText,
                onValueChange = {
                    longitudeText = it
                    commitSelectedNodeCoordinates(latitudeText, longitudeText, callbacks)
                },
                modifier = Modifier.weight(1f),
                label = { Text("经度") },
                singleLine = true,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("换乘站")
            Switch(
                checked = node.isTransferStation,
                onCheckedChange = callbacks.onUpdateSelectedNodeTransferStation,
            )
        }
    }
}

private fun commitSelectedNodeCoordinates(
    latitudeText: String,
    longitudeText: String,
    callbacks: LineEditorCallbacks,
) {
    val latitude = latitudeText.toDoubleOrNull()
    val longitude = longitudeText.toDoubleOrNull()
    when {
        latitudeText.isBlank() && longitudeText.isBlank() -> callbacks.onUpdateSelectedNodeCoordinates("", "")
        latitude != null && longitude != null -> callbacks.onUpdateSelectedNodeCoordinates(latitudeText, longitudeText)
    }
}
