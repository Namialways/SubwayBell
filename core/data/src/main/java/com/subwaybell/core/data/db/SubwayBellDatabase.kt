package com.subwaybell.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.subwaybell.core.data.db.entity.DataSourceEntity
import com.subwaybell.core.data.db.entity.DirectionOverrideEntity
import com.subwaybell.core.data.db.entity.LineEntity
import com.subwaybell.core.data.db.entity.RoutePresetEntity
import com.subwaybell.core.data.db.entity.RoutePresetTransferEntity
import com.subwaybell.core.data.db.entity.ServiceWindowEntity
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
        DataSourceEntity::class,
        ServiceWindowEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
@TypeConverters(RoomConverters::class)
abstract class SubwayBellDatabase : RoomDatabase() {
    abstract fun subwayBellDao(): SubwayBellDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `data_sources` (
                        `sourceId` TEXT NOT NULL,
                        `operator` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `fetchedAt` TEXT NOT NULL,
                        `contentHash` TEXT NOT NULL,
                        `notes` TEXT,
                        PRIMARY KEY(`sourceId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `service_windows` (
                        `windowId` TEXT NOT NULL,
                        `lineId` TEXT NOT NULL,
                        `profileId` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `stationId` TEXT NOT NULL,
                        `terminalStationId` TEXT NOT NULL,
                        `serviceKind` TEXT NOT NULL,
                        `firstTrain` TEXT,
                        `lastTrain` TEXT,
                        `sourceId` TEXT NOT NULL,
                        PRIMARY KEY(`windowId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_service_windows_lineId` ON `service_windows` (`lineId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_service_windows_profileId` ON `service_windows` (`profileId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_service_windows_stationId` ON `service_windows` (`stationId`)")
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_service_windows_terminalStationId`
                    ON `service_windows` (`terminalStationId`)
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_service_windows_sourceId` ON `service_windows` (`sourceId`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `timetable_segments` ADD COLUMN `sourceType` TEXT NOT NULL DEFAULT 'unknown'")
                db.execSQL("ALTER TABLE `timetable_segments` ADD COLUMN `isUserCalibrated` INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
