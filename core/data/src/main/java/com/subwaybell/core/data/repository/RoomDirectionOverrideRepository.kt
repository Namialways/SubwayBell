package com.subwaybell.core.data.repository

import com.subwaybell.core.data.db.SubwayBellDao
import com.subwaybell.core.domain.model.DirectionOverride
import com.subwaybell.core.domain.session.DirectionOverrideRepository

class RoomDirectionOverrideRepository(
    private val dao: SubwayBellDao,
) : DirectionOverrideRepository {
    override suspend fun findOverride(
        lineId: String,
        fromStationId: String,
        toStationId: String,
    ): DirectionOverride? =
        dao.findDirectionOverride(lineId, fromStationId, toStationId)
            ?.let { SubwayArchiveMapper.run { it.toDomain() } }

    override suspend fun saveOverride(override: DirectionOverride) {
        dao.insertDirectionOverrides(listOf(SubwayArchiveMapper.run { override.toEntity() }))
    }
}
