package com.subwaybell.core.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "timetable_segments",
    foreignKeys = [
        ForeignKey(
            entity = LineEntity::class,
            parentColumns = ["lineId"],
            childColumns = ["lineId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TimetableProfileEntity::class,
            parentColumns = ["profileId"],
            childColumns = ["profileId"],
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
        Index("lineId"),
        Index("profileId"),
        Index("fromStationId"),
        Index("toStationId"),
        Index(value = ["lineId", "profileId", "fromStationId", "toStationId", "direction"], unique = true),
    ],
)
data class TimetableSegmentEntity(
    @PrimaryKey val segmentId: String,
    val lineId: String,
    val profileId: String,
    val fromStationId: String,
    val toStationId: String,
    val direction: String,
    val durationSeconds: Int,
    val sourceType: String = "unknown",
    val isUserCalibrated: Boolean = false,
)
