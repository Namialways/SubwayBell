package com.subwaybell.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "station_groups")
data class StationGroupEntity(
    @PrimaryKey val stationGroupId: String,
    val displayName: String,
    val aliases: List<String>,
    val latitude: Double?,
    val longitude: Double?,
    val radiusMeters: Int,
)
