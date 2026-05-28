package com.subwaybell.core.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "service_windows",
    indices = [
        Index("lineId"),
        Index("profileId"),
        Index("stationId"),
        Index("terminalStationId"),
        Index("sourceId"),
    ],
)
data class ServiceWindowEntity(
    @PrimaryKey val windowId: String,
    val lineId: String,
    val profileId: String,
    val direction: String,
    val stationId: String,
    val terminalStationId: String,
    val serviceKind: String,
    val firstTrain: String?,
    val lastTrain: String?,
    val sourceId: String,
)
