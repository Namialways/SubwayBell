package com.subwaybell.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "route_preset_transfers",
    primaryKeys = ["routeId", "transfer_order"],
    foreignKeys = [
        ForeignKey(
            entity = RoutePresetEntity::class,
            parentColumns = ["routeId"],
            childColumns = ["routeId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StationEntity::class,
            parentColumns = ["stationId"],
            childColumns = ["stationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("routeId"),
        Index("stationId"),
    ],
)
data class RoutePresetTransferEntity(
    val routeId: String,
    val stationId: String,
    @ColumnInfo(name = "transfer_order") val transferOrder: Int,
)
