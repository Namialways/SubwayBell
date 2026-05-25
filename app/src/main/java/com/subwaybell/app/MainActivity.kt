package com.subwaybell.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.subwaybell.app.navigation.SubwayBellNavHost
import com.subwaybell.core.ui.theme.SubwayBellTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SubwayBellTheme {
                SubwayBellNavHost()
            }
        }
    }
}
