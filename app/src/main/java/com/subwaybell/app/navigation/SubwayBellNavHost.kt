package com.subwaybell.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.subwaybell.feature.editor.LineEditorScreen
import com.subwaybell.feature.editor.LineListScreen
import com.subwaybell.feature.home.HomeScreen
import com.subwaybell.feature.session.SessionScreen
import com.subwaybell.feature.settings.SettingsScreen

@Composable
fun SubwayBellNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = SubwayBellRoute.Home,
    ) {
        composable(SubwayBellRoute.Home) {
            HomeScreen(
                onStartRoute = { navController.navigate(SubwayBellRoute.Session) },
                onOpenLines = { navController.navigate(SubwayBellRoute.LineList) },
                onOpenSettings = { navController.navigate(SubwayBellRoute.Settings) },
            )
        }
        composable(SubwayBellRoute.Session) {
            SessionScreen(onBack = { navController.popBackStack() })
        }
        composable(SubwayBellRoute.LineList) {
            LineListScreen(
                onBack = { navController.popBackStack() },
                onOpenLine = { lineId -> navController.navigate(SubwayBellRoute.lineEditor(lineId)) },
            )
        }
        composable(
            route = SubwayBellRoute.LineEditor,
            arguments = listOf(navArgument(SubwayBellRoute.LineIdArg) { type = NavType.StringType }),
        ) { entry ->
            LineEditorScreen(
                lineId = entry.arguments?.getString(SubwayBellRoute.LineIdArg).orEmpty(),
                onBack = { navController.popBackStack() },
            )
        }
        composable(SubwayBellRoute.Settings) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}

object SubwayBellRoute {
    const val Home = "home"
    const val Session = "session"
    const val LineList = "editor/lines"
    const val LineIdArg = "lineId"
    const val LineEditor = "editor/line/{$LineIdArg}"
    const val Settings = "settings"

    fun lineEditor(lineId: String): String = "editor/line/$lineId"
}
