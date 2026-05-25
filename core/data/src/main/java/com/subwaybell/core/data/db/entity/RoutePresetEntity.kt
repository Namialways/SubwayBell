package com.subwaybell.core.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "route_presets",
    foreignKeys = [
        ForeignKey(
            entity = StationEntity::class,
            parentColumns = ["stationId"],
            childColumns = ["startStationId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StationEntity::class,
            parentColumns = ["stationId"],
            childColumns = ["endStationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("startStationId"),
        Index("endStationId"),
    ],
)
data class RoutePresetEntity(
    @PrimaryKey val routeId: String,
    val name: String,
    val startStationId: String,
    val endStationId: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)
