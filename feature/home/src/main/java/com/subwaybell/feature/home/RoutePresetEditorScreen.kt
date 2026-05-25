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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun RoutePresetEditorScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RoutePresetEditorViewModel = hiltViewModel(),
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
                Text(if (state.routeId == null) "New route" else "Edit route")
                OutlinedButton(onClick = onBack) {
                    Text("Back")
                }
            }
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::setName,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Route name") },
            )
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search station") },
            )
            StationField(
                label = "Start",
                stationId = state.startStationId,
                onClear = { viewModel.setStartStation(null) },
            )
            StationField(
                label = "Destination",
                stationId = state.endStationId,
                onClear = { viewModel.setEndStation(null) },
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Transfer stations")
                state.transferStationIds.forEach { stationId ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stationId)
                        OutlinedButton(onClick = { viewModel.removeTransferStation(stationId) }) {
                            Text("Remove")
                        }
                    }
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.searchResults, key = { it.stationId }) { station ->
                    Card(colors = CardDefaults.cardColors()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(station.name)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { viewModel.setStartStation(station.stationId) }) {
                                    Text("Start")
                                }
                                OutlinedButton(onClick = { viewModel.addTransferStation(station.stationId) }) {
                                    Text("Transfer")
                                }
                                OutlinedButton(onClick = { viewModel.setEndStation(station.stationId) }) {
                                    Text("End")
                                }
                            }
                        }
                    }
                }
            }
            Button(
                onClick = viewModel::save,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save")
            }
            if (state.routeId != null) {
                OutlinedButton(
                    onClick = {
                        viewModel.delete()
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Delete")
                }
            }
            state.errorMessage?.let { message ->
                Text(message, color = androidx.compose.material3.MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun StationField(
    label: String,
    stationId: String?,
    onClear: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$label: ${stationId ?: "not set"}")
        if (stationId != null) {
            OutlinedButton(onClick = onClear) {
                Text("Clear")
            }
        }
    }
}
