package com.subwaybell.feature.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun LineListScreen(
    onBack: () -> Unit,
    onOpenLine: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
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
                Text("线路", style = MaterialTheme.typography.headlineSmall)
                OutlinedButton(onClick = onBack) {
                    Text("返回")
                }
            }
            Button(
                onClick = { onOpenLine("new") },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("新增线路")
            }
            OutlinedButton(
                onClick = { onOpenLine("line-1") },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("1号线")
            }
        }
    }
}
