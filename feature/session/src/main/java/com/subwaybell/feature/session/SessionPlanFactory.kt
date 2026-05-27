package com.subwaybell.feature.session

import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.data.repository.SubwayArchiveMapper
import com.subwaybell.core.domain.session.RouteSessionPlan
import com.subwaybell.core.domain.session.RouteSessionPlanRequest
import com.subwaybell.core.domain.session.RouteSessionPlanner
import java.time.LocalDate
import javax.inject.Inject

data class SessionRouteData(
    val plan: RouteSessionPlan,
    val stationLocations: Map<String, SessionStationLocation>,
)

class SessionPlanFactory @Inject constructor() {
    private val planner = RouteSessionPlanner()

    fun build(
        archive: SubwayBellArchive,
        routeId: String,
        calendarDate: LocalDate,
    ): RouteSessionPlan =
        buildRouteData(
            archive = archive,
            routeId = routeId,
            calendarDate = calendarDate,
        ).plan

    fun buildRouteData(
        archive: SubwayBellArchive,
        routeId: String,
        calendarDate: LocalDate,
    ): SessionRouteData {
        val entities = SubwayArchiveMapper.archiveToEntities(archive)
        val routeEntity = entities.routePresets.firstOrNull { it.routeId == routeId }
            ?: error("Route not found: $routeId")
        val stationsByLine = entities.stations.groupBy { it.lineId }
        val routeTransfers = entities.routePresetTransfers.filter { it.routeId == routeId }

        val plan = SubwayArchiveMapper.run {
            planner.build(
                RouteSessionPlanRequest(
                    routePreset = routeEntity.toDomain(routeTransfers),
                    lines = entities.lines.map { line -> line.toDomain(stationsByLine[line.lineId].orEmpty()) },
                    transferRelations = entities.transferRelations.map { it.toDomain() },
                    timetableProfiles = entities.timetableProfiles.map { it.toDomain() },
                    timetableSegments = entities.timetableSegments.map { it.toDomain() },
                    directionOverrides = entities.directionOverrides.map { it.toDomain() },
                    settings = archive.settings.toDomain(),
                    calendarDate = calendarDate,
                ),
            )
        }

        val stationLocations = entities.stations.mapNotNull { station ->
            val latitude = station.latitude ?: return@mapNotNull null
            val longitude = station.longitude ?: return@mapNotNull null
            station.stationId to SessionStationLocation(
                stationId = station.stationId,
                latitude = latitude,
                longitude = longitude,
                radiusMeters = station.radiusMeters,
            )
        }.toMap()

        return SessionRouteData(
            plan = plan,
            stationLocations = stationLocations,
        )
    }
}
