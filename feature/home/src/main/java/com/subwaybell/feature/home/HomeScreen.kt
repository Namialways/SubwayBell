package com.subwaybell.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun HomeScreen(
    onStartRoute: (String) -> Unit,
    onOpenRoutes: () -> Unit,
    onOpenLines: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = "Commute Reminder",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = state.selectedRoute?.name ?: "No route selected",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.routePresets.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.routePresets.take(3).forEach { route ->
                        FilterChip(
                            selected = route.routeId == state.selectedRouteId,
                            onClick = { viewModel.selectRoute(route.routeId) },
                            label = { Text(route.name) },
                        )
                    }
                }
            }
            Button(
                onClick = {
                    when (val result = viewModel.startSelectedRoute()) {
                        is HomeStartResult.Ready -> onStartRoute(result.routeId)
                        HomeStartResult.NoRouteSelected -> Unit
                    }
                },
                enabled = state.canStart,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Start")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenRoutes,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Routes")
                }
                OutlinedButton(
                    onClick = onOpenLines,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Lines")
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Settings")
                }
            }
            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
