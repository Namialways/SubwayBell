package com.subwaybell.feature.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.subwaybell.core.domain.model.Line

data class LineListCallbacks(
    val onBack: () -> Unit = {},
    val onCreateLine: () -> Unit = {},
    val onOpenLine: (String) -> Unit = {},
    val onDeleteLine: (String) -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissConfirmation: () -> Unit = {},
)

@Composable
fun LineListScreen(
    onBack: () -> Unit,
    onCreateLine: () -> Unit,
    onOpenLine: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LineListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    LineListContent(
        state = state,
        callbacks = LineListCallbacks(
            onBack = onBack,
            onCreateLine = onCreateLine,
            onOpenLine = onOpenLine,
            onDeleteLine = viewModel::deleteLine,
            onConfirmDelete = viewModel::confirmPendingAction,
            onDismissConfirmation = viewModel::dismissConfirmation,
        ),
        modifier = modifier,
    )
}

@Composable
fun LineListContent(
    state: LineListUiState,
    callbacks: LineListCallbacks,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "线路编辑",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                OutlinedButton(onClick = callbacks.onBack) {
                    Text("返回")
                }
            }

            Button(
                onClick = callbacks.onCreateLine,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("line-list-create"),
            ) {
                Text("新建线路")
            }

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                state.isEmpty -> {
                    Text(
                        text = "还没有线路，先新建一条。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.lines, key = { it.lineId }) { line ->
                            LineListRow(
                                line = line,
                                onOpenLine = callbacks.onOpenLine,
                                onDeleteLine = callbacks.onDeleteLine,
                            )
                        }
                    }
                }
            }

            state.errorMessage?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
        }
    }

    state.confirmation?.let { confirmation ->
        AlertDialog(
            onDismissRequest = callbacks.onDismissConfirmation,
            title = { Text("确认删除线路") },
            text = {
                Text(
                    text = "将影响 ${confirmation.impact.stationIds.size} 个站点、" +
                        "${confirmation.impact.routePresetIds.size} 个常用路线和 " +
                        "${confirmation.impact.timetableSegmentIds.size} 条时刻表片段。",
                )
            },
            confirmButton = {
                TextButton(onClick = callbacks.onConfirmDelete) {
                    Text("继续删除")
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
private fun LineListRow(
    line: Line,
    onOpenLine: (String) -> Unit,
    onDeleteLine: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = MaterialTheme.shapes.small,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(parseLineColor(line.color, MaterialTheme.colorScheme.primary)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = line.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${line.stations.size} 个站点",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onOpenLine(line.lineId) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("line-list-open-${line.lineId}"),
                ) {
                    Text("打开")
                }
                OutlinedButton(
                    onClick = { onDeleteLine(line.lineId) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("line-list-delete-${line.lineId}"),
                ) {
                    Text("删除")
                }
            }
        }
    }
}

private fun parseLineColor(value: String, fallback: Color): Color =
    runCatching { Color(AndroidColor.parseColor(value)) }.getOrDefault(fallback)
