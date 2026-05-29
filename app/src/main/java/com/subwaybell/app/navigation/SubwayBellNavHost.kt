package com.subwaybell.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.subwaybell.feature.home.RoutePresetEditorScreen
import com.subwaybell.feature.home.RoutePresetListScreen
import com.subwaybell.feature.editor.LineEditorScreen
import com.subwaybell.feature.editor.LineListScreen
import com.subwaybell.feature.editor.StationNodeDetailRouteArgs
import com.subwaybell.feature.editor.StationNodeDetailScreen
import com.subwaybell.feature.editor.TimetableEditorScreen
import com.subwaybell.feature.home.HomeScreen
import com.subwaybell.feature.session.SessionScreen
import com.subwaybell.feature.session.SessionRouteArgs
import com.subwaybell.feature.settings.SettingsScreen
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

@Composable
fun SubwayBellNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = SubwayBellRoute.Home,
    ) {
        composable(SubwayBellRoute.Home) {
            HomeScreen(
                onStartRoute = { routeId -> navController.navigate(SubwayBellRoute.session(routeId)) },
                onOpenRoutes = { navController.navigate(SubwayBellRoute.RouteList) },
                onOpenLines = { navController.navigate(SubwayBellRoute.LineList) },
                onOpenSettings = { navController.navigate(SubwayBellRoute.Settings) },
            )
        }
        composable(
            route = SubwayBellRoute.Session,
            arguments = listOf(
                navArgument(SessionRouteArgs.RouteId) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = ""
                },
            ),
        ) {
            SessionScreen(onBack = { navController.popBackStack() })
        }
        composable(SubwayBellRoute.RouteList) {
            RoutePresetListScreen(
                onBack = { navController.popBackStack() },
                onCreateRoute = { navController.navigate(SubwayBellRoute.RouteNew) },
                onEditRoute = { routeId -> navController.navigate(SubwayBellRoute.routeEditor(routeId)) },
            )
        }
        composable(SubwayBellRoute.RouteNew) {
            RoutePresetEditorScreen(onBack = { navController.popBackStack() })
        }
        composable(
            route = SubwayBellRoute.RouteEditor,
            arguments = listOf(navArgument(SubwayBellRoute.RouteIdArg) { type = NavType.StringType }),
        ) {
            RoutePresetEditorScreen(onBack = { navController.popBackStack() })
        }
        composable(SubwayBellRoute.LineList) {
            LineListScreen(
                onBack = { navController.popBackStack() },
                onCreateLine = { navController.navigate(SubwayBellRoute.LineNew) },
                onOpenLine = { lineId -> navController.navigate(SubwayBellRoute.lineEditor(lineId)) },
            )
        }
        composable(SubwayBellRoute.LineNew) {
            LineEditorScreen(
                onBack = { navController.popBackStack() },
                onOpenTimetableEditor = { lineId -> navController.navigate(SubwayBellRoute.timetableEditor(lineId)) },
                onOpenStationNodeDetail = { lineId, stationId ->
                    navController.navigate(SubwayBellRoute.stationNodeDetail(lineId, stationId))
                },
            )
        }
        composable(
            route = SubwayBellRoute.LineEditor,
            arguments = listOf(navArgument(SubwayBellRoute.LineIdArg) { type = NavType.StringType }),
        ) {
            LineEditorScreen(
                onBack = { navController.popBackStack() },
                onOpenTimetableEditor = { lineId -> navController.navigate(SubwayBellRoute.timetableEditor(lineId)) },
                onOpenStationNodeDetail = { lineId, stationId ->
                    navController.navigate(SubwayBellRoute.stationNodeDetail(lineId, stationId))
                },
            )
        }
        composable(
            route = SubwayBellRoute.StationNodeDetail,
            arguments = listOf(
                navArgument(StationNodeDetailRouteArgs.LineId) { type = NavType.StringType },
                navArgument(StationNodeDetailRouteArgs.StationId) { type = NavType.StringType },
            ),
        ) {
            StationNodeDetailScreen(onBack = { navController.popBackStack() })
        }
        composable(
            route = SubwayBellRoute.TimetableEditor,
            arguments = listOf(
                navArgument(SubwayBellRoute.TimetableLineIdArg) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = ""
                },
            ),
        ) {
            TimetableEditorScreen(onBack = { navController.popBackStack() })
        }
        composable(SubwayBellRoute.Settings) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}

object SubwayBellRoute {
    const val Home = "home"
    const val Session = "session?routeId={${SessionRouteArgs.RouteId}}"
    const val RouteList = "routes"
    const val RouteNew = "routes/new"
    const val RouteIdArg = "routeId"
    const val RouteEditor = "routes/{$RouteIdArg}/edit"
    const val LineList = "editor/lines"
    const val LineIdArg = "lineId"
    const val LineNew = "editor/line/new"
    const val LineEditor = "editor/line/{$LineIdArg}"
    const val StationNodeDetail = "editor/line/{${StationNodeDetailRouteArgs.LineId}}/station/{${StationNodeDetailRouteArgs.StationId}}"
    const val TimetableLineIdArg = "lineId"
    const val TimetableEditor = "editor/timetable?lineId={$TimetableLineIdArg}"
    const val Settings = "settings"

    fun routeEditor(routeId: String): String = "routes/${encodeRouteValue(routeId)}/edit"
    fun session(routeId: String): String = "session?routeId=${encodeRouteValue(routeId)}"
    fun lineEditor(lineId: String): String = "editor/line/${encodeRouteValue(lineId)}"
    fun stationNodeDetail(lineId: String, stationId: String): String =
        "editor/line/${encodeRouteValue(lineId)}/station/${encodeRouteValue(stationId)}"
    fun timetableEditor(lineId: String? = null): String =
        if (lineId.isNullOrBlank()) {
            "editor/timetable"
        } else {
            "editor/timetable?lineId=${encodeRouteValue(lineId)}"
        }

    private fun encodeRouteValue(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString())
            .replace("+", "%20")
}
