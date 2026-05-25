package com.subwaybell.core.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transfer_relations",
    foreignKeys = [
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
        Index("fromStationId"),
        Index("toStationId"),
        Index("fromLineId"),
        Index("toLineId"),
    ],
)
data class TransferRelationEntity(
    @PrimaryKey val transferId: String,
    val fromStationId: String,
    val toStationId: String,
    val fromLineId: String,
    val toLineId: String,
    val walkingMinutes: Int,
    val samePlatform: Boolean,
    val notes: String?,
)
