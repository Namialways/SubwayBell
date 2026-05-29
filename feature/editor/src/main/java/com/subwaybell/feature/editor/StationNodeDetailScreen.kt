package com.subwaybell.feature.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun StationNodeDetailScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StationNodeDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    StationNodeDetailContent(
        state = state,
        callbacks = StationNodeDetailCallbacks(
            onBack = onBack,
            onUpdateStationName = viewModel::updateStationName,
            onUpdateStationAliases = viewModel::updateStationAliases,
            onUpdateStationRadius = viewModel::updateStationRadius,
            onUpdateStationCoordinates = viewModel::updateStationCoordinates,
            onUpdateTransferStation = viewModel::updateTransferStation,
            onSaveStation = viewModel::saveStation,
            onSelectProfile = viewModel::selectProfile,
            onUpdateSegmentDuration = viewModel::updateSegmentDuration,
            onSaveTimetable = viewModel::saveTimetable,
        ),
        modifier = modifier,
    )
}

data class StationNodeDetailCallbacks(
    val onBack: () -> Unit = {},
    val onUpdateStationName: (String) -> Unit = {},
    val onUpdateStationAliases: (String) -> Unit = {},
    val onUpdateStationRadius: (String) -> Unit = {},
    val onUpdateStationCoordinates: (String, String) -> Unit = { _, _ -> },
    val onUpdateTransferStation: (Boolean) -> Unit = {},
    val onSaveStation: () -> Unit = {},
    val onSelectProfile: (String) -> Unit = {},
    val onUpdateSegmentDuration: (String, String) -> Unit = { _, _ -> },
    val onSaveTimetable: () -> Unit = {},
)

@Composable
fun StationNodeDetailContent(
    state: StationNodeDetailUiState,
    callbacks: StationNodeDetailCallbacks,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier) { padding ->
        if (state.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                StationDetailHeader(state = state, onBack = callbacks.onBack)
            }
            item {
                StationConfigSection(state = state, callbacks = callbacks)
            }
            item {
                StationTimetableSection(state = state, callbacks = callbacks)
            }
            state.errorMessage?.let { message ->
                item {
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun StationDetailHeader(
    state: StationNodeDetailUiState,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(onClick = onBack) {
            Text("返回")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.stationName,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = state.line?.name ?: "未知线路",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StationConfigSection(
    state: StationNodeDetailUiState,
    callbacks: StationNodeDetailCallbacks,
) {
    val node = state.node
    var radiusText by rememberSaveable(node?.nodeId) { mutableStateOf(node?.radiusMeters?.toString().orEmpty()) }
    var aliasesText by rememberSaveable(node?.nodeId) { mutableStateOf(node?.aliases?.joinToString("，").orEmpty()) }
    var latitudeText by rememberSaveable(node?.nodeId) { mutableStateOf(node?.latitude?.toString().orEmpty()) }
    var longitudeText by rememberSaveable(node?.nodeId) { mutableStateOf(node?.longitude?.toString().orEmpty()) }

    LaunchedEffect(node?.nodeId, node?.radiusMeters) {
        radiusText = node?.radiusMeters?.toString().orEmpty()
    }
    LaunchedEffect(node?.nodeId, node?.aliases) {
        aliasesText = node?.aliases?.joinToString("，").orEmpty()
    }
    LaunchedEffect(node?.nodeId, node?.latitude, node?.longitude) {
        latitudeText = node?.latitude?.toString().orEmpty()
        longitudeText = node?.longitude?.toString().orEmpty()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("站点信息", style = MaterialTheme.typography.titleMedium)
        if (node == null) {
            Text("未找到站点", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return
        }
        OutlinedTextField(
            value = node.name,
            onValueChange = callbacks.onUpdateStationName,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("站点名称") },
            singleLine = true,
        )
        OutlinedTextField(
            value = aliasesText,
            onValueChange = {
                aliasesText = it
                callbacks.onUpdateStationAliases(it)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("别名（用逗号分隔）") },
            singleLine = true,
        )
        OutlinedTextField(
            value = radiusText,
            onValueChange = {
                radiusText = it
                callbacks.onUpdateStationRadius(it)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("定位半径（米）") },
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = latitudeText,
                onValueChange = {
                    latitudeText = it
                    callbacks.onUpdateStationCoordinates(latitudeText, longitudeText)
                },
                modifier = Modifier.weight(1f),
                label = { Text("纬度") },
                singleLine = true,
            )
            OutlinedTextField(
                value = longitudeText,
                onValueChange = {
                    longitudeText = it
                    callbacks.onUpdateStationCoordinates(latitudeText, longitudeText)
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
                onCheckedChange = callbacks.onUpdateTransferStation,
            )
        }
        Button(
            onClick = callbacks.onSaveStation,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isSavingStation,
        ) {
            Text(if (state.isSavingStation) "保存中" else "保存站点信息")
        }
    }
}

@Composable
private fun StationTimetableSection(
    state: StationNodeDetailUiState,
    callbacks: StationNodeDetailCallbacks,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("时刻表信息", style = MaterialTheme.typography.titleMedium)
        if (state.profiles.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.profiles, key = { profile -> profile.profileId }) { profile ->
                    FilterChip(
                        selected = profile.profileId == state.selectedProfileId,
                        onClick = { callbacks.onSelectProfile(profile.profileId) },
                        label = { Text(profile.name) },
                    )
                }
            }
        }
        if (state.relatedSegments.isEmpty()) {
            Text("暂无相邻区间耗时", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            state.relatedSegments.forEach { segment ->
                StationSegmentCard(
                    segment = segment,
                    timetableState = state.timetableEditorState,
                    onUpdateDuration = callbacks.onUpdateSegmentDuration,
                )
            }
            Button(
                onClick = callbacks.onSaveTimetable,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSavingTimetable,
            ) {
                Text(if (state.isSavingTimetable) "保存中" else "保存时刻表信息")
            }
        }
    }
}

@Composable
private fun StationSegmentCard(
    segment: TimetableEditorSegmentUiState,
    timetableState: TimetableEditorUiState,
    onUpdateDuration: (String, String) -> Unit,
) {
    var durationText by rememberSaveable(segment.segmentId) { mutableStateOf(segment.durationSeconds.toString()) }
    LaunchedEffect(segment.segmentId, segment.durationSeconds) {
        durationText = segment.durationSeconds.toString()
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(segment.stationPairLabel(timetableState), style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = durationText,
                onValueChange = {
                    durationText = it
                    onUpdateDuration(segment.segmentId, it)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("运行耗时（秒）") },
                singleLine = true,
            )
            Text(
                text = "来源：${segment.sourceType.toSegmentSourceLabel()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
