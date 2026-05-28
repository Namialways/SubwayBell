package com.subwaybell.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.subwaybell.app.navigation.SubwayBellNavHost
import com.subwaybell.core.data.repository.DefaultArchiveInstaller
import com.subwaybell.core.data.repository.SubwayArchiveRepository
import com.subwaybell.core.ui.theme.SubwayBellTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var archiveRepository: SubwayArchiveRepository

    @Inject
    lateinit var defaultArchiveInstaller: DefaultArchiveInstaller

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            archiveRepository.recoverPendingImportIfNeeded()
            defaultArchiveInstaller.installIfEmpty()
        }
        setContent {
            SubwayBellTheme {
                SubwayBellNavHost()
            }
        }
    }
}
