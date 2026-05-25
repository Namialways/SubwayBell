package com.subwaybell.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
fun RoutePresetListScreen(
    onBack: () -> Unit,
    onCreateRoute: () -> Unit,
    onEditRoute: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RoutePresetListViewModel = hiltViewModel(),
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
                Text("Routes", style = MaterialTheme.typography.headlineSmall)
                OutlinedButton(onClick = onBack) {
                    Text("Back")
                }
            }
            Button(
                onClick = onCreateRoute,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("New route")
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(state.routePresets, key = { it.routeId }) { route ->
                    Card(colors = CardDefaults.cardColors()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(route.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (route.routeId == state.selectedRouteId) "Selected" else "Saved",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedButton(onClick = { viewModel.selectRoute(route.routeId) }) {
                                    Text("Use")
                                }
                            }
                            Text(
                                text = "${route.startStationId} -> ${route.transferStationIds.joinToString(separator = " -> ")} -> ${route.endStationId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onEditRoute(route.routeId) }) {
                                    Text("Edit")
                                }
                                OutlinedButton(onClick = { viewModel.deleteRoute(route.routeId) }) {
                                    Text("Delete")
                                }
                            }
                        }
                    }
                }
            }
            state.message?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
