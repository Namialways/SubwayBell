package com.subwaybell.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.subwaybell.core.data.db.entity.DirectionOverrideEntity
import com.subwaybell.core.data.db.entity.LineEntity
import com.subwaybell.core.data.db.entity.RoutePresetEntity
import com.subwaybell.core.data.db.entity.RoutePresetTransferEntity
import com.subwaybell.core.data.db.entity.StationEntity
import com.subwaybell.core.data.db.entity.StationGroupEntity
import com.subwaybell.core.data.db.entity.TimetableProfileEntity
import com.subwaybell.core.data.db.entity.TimetableSegmentEntity
import com.subwaybell.core.data.db.entity.TransferRelationEntity

@Database(
    entities = [
        StationGroupEntity::class,
        LineEntity::class,
        StationEntity::class,
        TransferRelationEntity::class,
        TimetableProfileEntity::class,
        TimetableSegmentEntity::class,
        RoutePresetEntity::class,
        RoutePresetTransferEntity::class,
        DirectionOverrideEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(RoomConverters::class)
abstract class SubwayBellDatabase : RoomDatabase() {
    abstract fun subwayBellDao(): SubwayBellDao
}
