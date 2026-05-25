package com.subwaybell.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "stations",
    foreignKeys = [
        ForeignKey(
            entity = StationGroupEntity::class,
            parentColumns = ["stationGroupId"],
            childColumns = ["stationGroupId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = LineEntity::class,
            parentColumns = ["lineId"],
            childColumns = ["lineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("stationGroupId"),
        Index("lineId"),
        Index(value = ["lineId", "station_order"], unique = true),
    ],
)
data class StationEntity(
    @PrimaryKey val stationId: String,
    val stationGroupId: String,
    val lineId: String,
    val name: String,
    val aliases: List<String>,
    @ColumnInfo(name = "station_order") val stationOrder: Int,
    val latitude: Double?,
    val longitude: Double?,
    val radiusMeters: Int,
    val isTransferStation: Boolean,
    val layoutX: Int,
    val layoutY: Int,
)
