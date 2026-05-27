package com.subwaybell.feature.session

import com.subwaybell.core.data.repository.SubwayArchiveRepository
import com.subwaybell.core.domain.session.RouteSessionPlan
import java.time.LocalDate
import java.time.OffsetDateTime
import javax.inject.Inject

class DefaultSessionPlanRepository @Inject constructor(
    private val archiveRepository: SubwayArchiveRepository,
    private val factory: SessionPlanFactory,
) {
    suspend fun buildRouteSessionPlan(
        routeId: String,
        calendarDate: LocalDate = LocalDate.now(),
    ): RouteSessionPlan =
        buildRouteSessionData(routeId, calendarDate).plan

    suspend fun buildRouteSessionData(
        routeId: String,
        calendarDate: LocalDate = LocalDate.now(),
    ): SessionRouteData {
        val archive = archiveRepository.exportArchive(exportedAt = OffsetDateTime.now().toString())
        return factory.buildRouteData(
            archive = archive,
            routeId = routeId,
            calendarDate = calendarDate,
        )
    }
}
