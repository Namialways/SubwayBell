package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.DirectionOverride

interface DirectionOverrideRepository {
    suspend fun findOverride(
        lineId: String,
        fromStationId: String,
        toStationId: String,
    ): DirectionOverride?

    suspend fun saveOverride(override: DirectionOverride)
}
