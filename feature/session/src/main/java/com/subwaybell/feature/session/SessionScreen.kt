package com.subwaybell.feature.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.subwaybell.core.domain.session.RouteSessionState

@Composable
fun SessionScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SessionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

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
                Text("Current session", style = MaterialTheme.typography.headlineSmall)
                OutlinedButton(onClick = onBack) {
                    Text("Back")
                }
            }
            SessionStatus(state.session, state.routeId)
            PermissionStatus(
                permissions = state.permissions,
                message = state.message,
                onRefresh = viewModel::refreshPermissions,
            )
            SessionControls(
                state = state,
                onRestart = viewModel::startRoute,
                onPause = viewModel::pause,
                onResume = viewModel::resume,
                onStop = viewModel::stop,
            )
        }
    }
}

@Composable
private fun SessionStatus(
    session: RouteSessionState,
    routeId: String?,
) {
    val formatter = remember { SessionProgressFormatter() }
    val summary = formatter.format(session)
    val errorMessage = session.errorMessage

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = routeId ?: "No route selected",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = summary.title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (errorMessage == null) {
            Text(
                text = summary.text,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        summary.detailLines.filterNot { it == errorMessage }.forEach { detail ->
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PermissionStatus(
    permissions: SessionPermissionStatus,
    message: String?,
    onRefresh: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val issueText = buildList {
            addAll(permissions.blockingIssues.map { "Required: ${issueLabel(it)}" })
            addAll(permissions.warnings.map { "Warning: ${issueLabel(it)}" })
        }.ifEmpty { listOf("Permissions ready") }.joinToString(separator = "\n")
        Text(
            text = issueText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (permissions.blockingIssues.isEmpty()) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.error
            },
        )
        message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
            Text("Refresh permissions")
        }
    }
}

@Composable
private fun SessionControls(
    state: SessionUiState,
    onRestart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onRestart,
            enabled = state.canRestart,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Start / restart")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onPause,
                enabled = state.canPause,
                modifier = Modifier.weight(1f),
            ) {
                Text("Pause")
            }
            OutlinedButton(
                onClick = onResume,
                enabled = state.canResume,
                modifier = Modifier.weight(1f),
            ) {
                Text("Resume")
            }
            OutlinedButton(
                onClick = onStop,
                enabled = state.canStop,
                modifier = Modifier.weight(1f),
            ) {
                Text("Stop")
            }
        }
    }
}

private fun issueLabel(issue: SessionPermissionIssue): String =
    when (issue) {
        SessionPermissionIssue.FineLocation -> "precise location"
        SessionPermissionIssue.Notifications -> "notifications"
        SessionPermissionIssue.BackgroundLocation -> "background location"
        SessionPermissionIssue.BatteryOptimization -> "battery optimization exemption"
    }
