package com.subwaybell.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val SubwayBellColorScheme = lightColorScheme()

@Composable
fun SubwayBellTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SubwayBellColorScheme,
        content = content,
    )
}
