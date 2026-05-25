package com.subwaybell.core.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "direction_overrides",
    foreignKeys = [
        ForeignKey(
            entity = LineEntity::class,
            parentColumns = ["lineId"],
            childColumns = ["lineId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StationEntity::class,
            parentColumns = ["stationId"],
            childColumns = ["fromStationId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StationEntity::class,
            parentColumns = ["stationId"],
            childColumns = ["toStationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["lineId", "fromStationId", "toStationId"], unique = true),
        Index("fromStationId"),
        Index("toStationId"),
    ],
)
data class DirectionOverrideEntity(
    @PrimaryKey val overrideId: String,
    val lineId: String,
    val fromStationId: String,
    val toStationId: String,
    val selectedDirection: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)
