package com.subwaybell.feature.session

import com.subwaybell.core.data.json.SubwayBellArchive
import com.subwaybell.core.data.repository.SubwayArchiveMapper
import com.subwaybell.core.domain.session.RouteSessionPlan
import com.subwaybell.core.domain.session.RouteSessionPlanRequest
import com.subwaybell.core.domain.session.RouteSessionPlanner
import java.time.LocalDate
import javax.inject.Inject

class SessionPlanFactory @Inject constructor() {
    private val planner = RouteSessionPlanner()

    fun build(
        archive: SubwayBellArchive,
        routeId: String,
        calendarDate: LocalDate,
    ): RouteSessionPlan {
        val entities = SubwayArchiveMapper.archiveToEntities(archive)
        val routeEntity = entities.routePresets.firstOrNull { it.routeId == routeId }
            ?: error("Route not found: $routeId")
        val stationsByLine = entities.stations.groupBy { it.lineId }
        val routeTransfers = entities.routePresetTransfers.filter { it.routeId == routeId }

        return SubwayArchiveMapper.run {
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
    }
}
