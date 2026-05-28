package com.subwaybell.core.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubwayBellDatabaseMigrationTest {
    @Test
    fun migrationOneToThreePreservesExistingDataAndCreatesMetadataTables() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "subway-bell-migration-${System.nanoTime()}.db"
        context.deleteDatabase(databaseName)

        createVersionOneDatabase(context, databaseName)

        val database = Room.databaseBuilder(context, SubwayBellDatabase::class.java, databaseName)
            .addMigrations(SubwayBellDatabase.MIGRATION_1_2, SubwayBellDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        try {
            val dao = database.subwayBellDao()

            assertEquals(listOf("line-1"), dao.getLines().map { it.lineId })
            assertEquals(listOf("station-a"), dao.getStations().map { it.stationId })
            assertEquals(emptyList<String>(), dao.getDataSources().map { it.sourceId })
            assertEquals(emptyList<String>(), dao.getServiceWindows().map { it.windowId })
            assertTrue(database.hasTable("data_sources"))
            assertTrue(database.hasTable("service_windows"))
            assertTrue(database.hasColumn("timetable_segments", "sourceType"))
            assertTrue(database.hasColumn("timetable_segments", "isUserCalibrated"))
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }

    private fun createVersionOneDatabase(context: Context, databaseName: String) {
        val path = context.getDatabasePath(databaseName)
        path.parentFile?.mkdirs()
        val database = SQLiteDatabase.openOrCreateDatabase(path, null)
        try {
            createVersionOneSchema(database)
            database.execSQL(
                """
                INSERT INTO station_groups
                (stationGroupId, displayName, aliases, latitude, longitude, radiusMeters)
                VALUES ('group-a', 'Station A', '[]', 39.0, 116.0, 250)
                """.trimIndent(),
            )
            database.execSQL(
                """
                INSERT INTO lines
                (lineId, name, color, isLoop, branchType, layoutMode)
                VALUES ('line-1', 'Line 1', '#C23A30', 0, 'none', 'horizontal')
                """.trimIndent(),
            )
            database.execSQL(
                """
                INSERT INTO stations
                (stationId, stationGroupId, lineId, name, aliases, station_order, latitude, longitude, radiusMeters, isTransferStation, layoutX, layoutY)
                VALUES ('station-a', 'group-a', 'line-1', 'Station A', '[]', 1, 39.0, 116.0, 250, 0, 0, 0)
                """.trimIndent(),
            )
            database.setVersion(1)
        } finally {
            database.close()
        }
    }

    private fun createVersionOneSchema(database: SQLiteDatabase) {
        versionOneSchemaSql.forEach(database::execSQL)
    }

    private fun SubwayBellDatabase.hasTable(tableName: String): Boolean =
        openHelper.readableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = '$tableName'",
        ).use { cursor -> cursor.moveToFirst() }

    private fun SubwayBellDatabase.hasColumn(tableName: String, columnName: String): Boolean =
        openHelper.readableDatabase.query("PRAGMA table_info(`$tableName`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            generateSequence { if (cursor.moveToNext()) cursor.getString(nameIndex) else null }
                .any { it == columnName }
        }

    private companion object {
        val versionOneSchemaSql = listOf(
            "CREATE TABLE IF NOT EXISTS `station_groups` (`stationGroupId` TEXT NOT NULL, `displayName` TEXT NOT NULL, `aliases` TEXT NOT NULL, `latitude` REAL, `longitude` REAL, `radiusMeters` INTEGER NOT NULL, PRIMARY KEY(`stationGroupId`))",
            "CREATE TABLE IF NOT EXISTS `lines` (`lineId` TEXT NOT NULL, `name` TEXT NOT NULL, `color` TEXT NOT NULL, `isLoop` INTEGER NOT NULL, `branchType` TEXT NOT NULL, `layoutMode` TEXT NOT NULL, PRIMARY KEY(`lineId`))",
            "CREATE TABLE IF NOT EXISTS `stations` (`stationId` TEXT NOT NULL, `stationGroupId` TEXT NOT NULL, `lineId` TEXT NOT NULL, `name` TEXT NOT NULL, `aliases` TEXT NOT NULL, `station_order` INTEGER NOT NULL, `latitude` REAL, `longitude` REAL, `radiusMeters` INTEGER NOT NULL, `isTransferStation` INTEGER NOT NULL, `layoutX` INTEGER NOT NULL, `layoutY` INTEGER NOT NULL, PRIMARY KEY(`stationId`), FOREIGN KEY(`stationGroupId`) REFERENCES `station_groups`(`stationGroupId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`lineId`) REFERENCES `lines`(`lineId`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_stations_stationGroupId` ON `stations` (`stationGroupId`)",
            "CREATE INDEX IF NOT EXISTS `index_stations_lineId` ON `stations` (`lineId`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_stations_lineId_station_order` ON `stations` (`lineId`, `station_order`)",
            "CREATE TABLE IF NOT EXISTS `transfer_relations` (`transferId` TEXT NOT NULL, `fromStationId` TEXT NOT NULL, `toStationId` TEXT NOT NULL, `fromLineId` TEXT NOT NULL, `toLineId` TEXT NOT NULL, `walkingMinutes` INTEGER NOT NULL, `samePlatform` INTEGER NOT NULL, `notes` TEXT, PRIMARY KEY(`transferId`), FOREIGN KEY(`fromStationId`) REFERENCES `stations`(`stationId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`toStationId`) REFERENCES `stations`(`stationId`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_transfer_relations_fromStationId` ON `transfer_relations` (`fromStationId`)",
            "CREATE INDEX IF NOT EXISTS `index_transfer_relations_toStationId` ON `transfer_relations` (`toStationId`)",
            "CREATE INDEX IF NOT EXISTS `index_transfer_relations_fromLineId` ON `transfer_relations` (`fromLineId`)",
            "CREATE INDEX IF NOT EXISTS `index_transfer_relations_toLineId` ON `transfer_relations` (`toLineId`)",
            "CREATE TABLE IF NOT EXISTS `timetable_profiles` (`profileId` TEXT NOT NULL, `name` TEXT NOT NULL, `ruleType` TEXT NOT NULL, `isDefault` INTEGER NOT NULL, PRIMARY KEY(`profileId`))",
            "CREATE TABLE IF NOT EXISTS `timetable_segments` (`segmentId` TEXT NOT NULL, `lineId` TEXT NOT NULL, `profileId` TEXT NOT NULL, `fromStationId` TEXT NOT NULL, `toStationId` TEXT NOT NULL, `direction` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, PRIMARY KEY(`segmentId`), FOREIGN KEY(`lineId`) REFERENCES `lines`(`lineId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`profileId`) REFERENCES `timetable_profiles`(`profileId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`fromStationId`) REFERENCES `stations`(`stationId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`toStationId`) REFERENCES `stations`(`stationId`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_timetable_segments_lineId` ON `timetable_segments` (`lineId`)",
            "CREATE INDEX IF NOT EXISTS `index_timetable_segments_profileId` ON `timetable_segments` (`profileId`)",
            "CREATE INDEX IF NOT EXISTS `index_timetable_segments_fromStationId` ON `timetable_segments` (`fromStationId`)",
            "CREATE INDEX IF NOT EXISTS `index_timetable_segments_toStationId` ON `timetable_segments` (`toStationId`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_timetable_segments_lineId_profileId_fromStationId_toStationId_direction` ON `timetable_segments` (`lineId`, `profileId`, `fromStationId`, `toStationId`, `direction`)",
            "CREATE TABLE IF NOT EXISTS `route_presets` (`routeId` TEXT NOT NULL, `name` TEXT NOT NULL, `startStationId` TEXT NOT NULL, `endStationId` TEXT NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL, `updatedAtEpochMillis` INTEGER NOT NULL, PRIMARY KEY(`routeId`), FOREIGN KEY(`startStationId`) REFERENCES `stations`(`stationId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`endStationId`) REFERENCES `stations`(`stationId`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_route_presets_startStationId` ON `route_presets` (`startStationId`)",
            "CREATE INDEX IF NOT EXISTS `index_route_presets_endStationId` ON `route_presets` (`endStationId`)",
            "CREATE TABLE IF NOT EXISTS `route_preset_transfers` (`routeId` TEXT NOT NULL, `stationId` TEXT NOT NULL, `transfer_order` INTEGER NOT NULL, PRIMARY KEY(`routeId`, `transfer_order`), FOREIGN KEY(`routeId`) REFERENCES `route_presets`(`routeId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`stationId`) REFERENCES `stations`(`stationId`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_route_preset_transfers_routeId` ON `route_preset_transfers` (`routeId`)",
            "CREATE INDEX IF NOT EXISTS `index_route_preset_transfers_stationId` ON `route_preset_transfers` (`stationId`)",
            "CREATE TABLE IF NOT EXISTS `direction_overrides` (`overrideId` TEXT NOT NULL, `lineId` TEXT NOT NULL, `fromStationId` TEXT NOT NULL, `toStationId` TEXT NOT NULL, `selectedDirection` TEXT NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL, `updatedAtEpochMillis` INTEGER NOT NULL, PRIMARY KEY(`overrideId`), FOREIGN KEY(`lineId`) REFERENCES `lines`(`lineId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`fromStationId`) REFERENCES `stations`(`stationId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`toStationId`) REFERENCES `stations`(`stationId`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_direction_overrides_lineId_fromStationId_toStationId` ON `direction_overrides` (`lineId`, `fromStationId`, `toStationId`)",
            "CREATE INDEX IF NOT EXISTS `index_direction_overrides_fromStationId` ON `direction_overrides` (`fromStationId`)",
            "CREATE INDEX IF NOT EXISTS `index_direction_overrides_toStationId` ON `direction_overrides` (`toStationId`)",
        )
    }
}
