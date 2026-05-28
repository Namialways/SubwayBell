package com.subwaybell.core.data.json

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubwayBellJsonValidatorTest {
    private val validator = SubwayBellJsonValidator()

    @Test
    fun validArchivePasses() {
        assertTrue(validator.validate(validArchive()).isEmpty())
    }

    @Test
    fun duplicateIdsFail() {
        val archive = validArchive().let {
            it.copy(stationGroups = it.stationGroups + it.stationGroups.first())
        }

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun unsupportedSchemaVersionFails() {
        val archive = validArchive().copy(schemaVersion = 999)

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun legacySchemaVersionPasses() {
        val archive = validArchive().copy(schemaVersion = 1, directionOverrides = emptyList())

        assertTrue(validator.validate(archive).isEmpty())
    }

    @Test
    fun schemaVersionThreePasses() {
        val archive = validArchive().copy(schemaVersion = 3)

        assertTrue(validator.validate(archive).isEmpty())
    }

    @Test
    fun duplicateDataSourcesFail() {
        val source = validArchive()
        val archive = source.copy(dataSources = source.dataSources + source.dataSources.first())

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun duplicateServiceWindowsFail() {
        val source = validArchive()
        val archive = source.copy(serviceWindows = source.serviceWindows + source.serviceWindows.first())

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun serviceWindowMissingReferencesFail() {
        val source = validArchive()
        val archive = source.copy(
            serviceWindows = listOf(
                source.serviceWindows.first().copy(
                    lineId = "missing-line",
                    profileId = "missing-profile",
                    stationId = "missing-station",
                    terminalStationId = "missing-terminal",
                    sourceId = "missing-source",
                ),
            ),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun invalidServiceWindowValuesFail() {
        val source = validArchive()
        val archive = source.copy(
            serviceWindows = listOf(
                source.serviceWindows.first().copy(
                    direction = "sideways",
                    serviceKind = "express",
                    firstTrain = "25:99",
                    lastTrain = "tomorrow",
                ),
            ),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun serviceWindowWithoutAnyTrainTimeFails() {
        val source = validArchive()
        val archive = source.copy(
            serviceWindows = listOf(
                source.serviceWindows.first().copy(firstTrain = null, lastTrain = null),
            ),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun missingStationReferenceFails() {
        val archive = validArchive().copy(
            transferRelations = listOf(
                validArchive().transferRelations.first().copy(toStationId = "missing"),
            ),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun invalidStationOrderFails() {
        val line = validArchive().lines.first()
        val archive = validArchive().copy(
            lines = listOf(
                line.copy(
                    stations = line.stations.map { it.copy(order = 1) },
                ),
            ),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun sharedLineRulesRejectHalfCoordinatesInJsonStations() {
        val line = validArchive().lines.first()
        val archive = validArchive().copy(
            lines = listOf(
                line.copy(
                    stations = line.stations.mapIndexed { index, station ->
                        if (index == 0) station.copy(latitude = 39.0, longitude = null) else station
                    },
                ),
            ),
        )

        assertTrue(validator.validate(archive).any { it.contains("纬度") && it.contains("经度") })
    }

    @Test
    fun sharedLineRulesRejectDuplicateStationIdsInJsonLines() {
        val line = validArchive().lines.first()
        val archive = validArchive().copy(
            lines = listOf(
                line.copy(
                    stations = line.stations.mapIndexed { index, station ->
                        if (index == 1) station.copy(stationId = line.stations.first().stationId) else station
                    },
                ),
            ),
        )

        assertTrue(validator.validate(archive).any { it.contains("站点编号重复") })
    }

    @Test
    fun sharedLineRulesRejectGapOrderInJsonLines() {
        val line = validArchive().lines.first()
        val archive = validArchive().copy(
            lines = listOf(
                line.copy(
                    stations = line.stations.mapIndexed { index, station ->
                        station.copy(order = index * 2 + 1)
                    },
                ),
            ),
        )

        assertTrue(validator.validate(archive).any { it.contains("从 1 连续递增") })
    }

    @Test
    fun missingTimetableProfileFails() {
        val segment = validArchive().timetableSegments.first()
        val archive = validArchive().copy(
            timetableSegments = listOf(segment.copy(profileId = "missing")),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun disconnectedTimetableSegmentsFail() {
        val archive = validArchive().copy(
            timetableSegments = listOf(
                validArchive().timetableSegments.first().copy(fromStationId = "line-1-a", toStationId = "line-1-c"),
            ),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun invalidEnumValuesFail() {
        val archive = validArchive().copy(
            settings = validArchive().settings.copy(calendarMode = "restday"),
            lines = listOf(validArchive().lines.first().copy(layoutMode = "diagonal")),
            timetableProfiles = listOf(validArchive().timetableProfiles.first().copy(ruleType = "vacation")),
            timetableSegments = listOf(validArchive().timetableSegments.first().copy(direction = "sideways")),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun invalidTimetableSegmentSourceTypeFails() {
        val archive = validArchive().copy(
            timetableSegments = listOf(validArchive().timetableSegments.first().copy(sourceType = "ocrImage")),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun timetableRuleTypeWorkdayAliasPassesJsonValidation() {
        val archive = validArchive().copy(
            timetableProfiles = listOf(validArchive().timetableProfiles.first().copy(ruleType = "workday")),
        )

        assertTrue(validator.validate(archive).isEmpty())
    }

    @Test
    fun backwardTimetableConnectivityIsValidatedInJsonArchive() {
        val source = validArchive()
        val archive = source.copy(
            timetableSegments = source.timetableSegments + ArchiveTimetableSegment(
                segmentId = "seg-c-a",
                lineId = "line-1",
                profileId = "workday",
                fromStationId = "line-1-c",
                toStationId = "line-1-a",
                direction = "backward",
                durationSeconds = 120,
            ),
        )

        val errors = validator.validate(archive)

        assertTrue(errors.any { it.contains("反向") && it.contains("line-1-c -> line-1-b") })
        assertTrue(
            errors.any {
                it.contains("包含多余") &&
                    it.contains("反向") &&
                    it.contains("line-1-c -> line-1-a")
            },
        )
    }

    @Test
    fun circularTimetableConnectivityMustCloseInJsonArchive() {
        val source = validArchive()
        val archive = source.copy(
            lines = listOf(source.lines.first().copy(isLoop = true)),
        )

        assertTrue(validator.validate(archive).any { it.contains("正向") && it.contains("line-1-c -> line-1-a") })
    }

    @Test
    fun stableTimetableRuleTypesPassJsonValidationWithoutBeingRejected() {
        val source = validArchive()
        val stableProfiles = listOf("weekday", "weekend", "holiday", "special").map { ruleType ->
            source.timetableProfiles.first().copy(profileId = ruleType, ruleType = ruleType)
        }
        val stableSegments = stableProfiles.flatMap { profile ->
            source.timetableSegments.map { segment ->
                segment.copy(segmentId = "${profile.profileId}-${segment.segmentId}", profileId = profile.profileId)
            }
        }
        val archive = source.copy(
            timetableProfiles = stableProfiles,
            timetableSegments = stableSegments,
            serviceWindows = emptyList(),
        )

        assertTrue(validator.validate(archive).isEmpty())
    }

    @Test
    fun invalidDirectionOverrideDirectionFails() {
        val source = validArchive()
        val archive = source.copy(
            directionOverrides = listOf(source.directionOverrides.first().copy(selectedDirection = "sideways")),
        )

        assertTrue(validator.validate(archive).any { it.contains("方向无效") })
    }

    @Test
    fun directionOverrideMissingReferencesFail() {
        val source = validArchive()
        val archive = source.copy(
            directionOverrides = listOf(
                source.directionOverrides.first().copy(lineId = "missing-line", toStationId = "missing-station"),
            ),
        )

        val errors = validator.validate(archive)

        assertTrue(errors.any { it.contains("不存在的线路") })
        assertTrue(errors.any { it.contains("不存在的终点站") })
    }

    @Test
    fun directionOverrideStationLineMismatchFails() {
        val source = validArchive()
        val extraLine = source.lines.first().copy(
            lineId = "line-2",
            stations = source.lines.first().stations.map {
                it.copy(stationId = it.stationId.replace("line-1", "line-2"))
            },
        )
        val archive = source.copy(
            lines = source.lines + extraLine,
            directionOverrides = listOf(
                source.directionOverrides.first().copy(fromStationId = "line-1-a", lineId = "line-2"),
            ),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun duplicateDirectionOverrideIdsAndKeysFail() {
        val source = validArchive()
        val override = source.directionOverrides.first()
        val archive = source.copy(
            directionOverrides = listOf(
                override,
                override.copy(
                    overrideId = override.overrideId,
                    selectedDirection = "backward",
                ),
            ),
        )

        val errors = validator.validate(archive)

        assertTrue(errors.any { it.contains("重复的 方向覆盖编号") })
        assertTrue(errors.any { it.contains("重复的 方向覆盖组合") })
    }

    @Test
    fun invalidSettingsAndStationRangesFail() {
        val archive = validArchive().let { source ->
            val line = source.lines.first()
            source.copy(
                settings = source.settings.copy(advanceStationCount = 0, locationTickSeconds = 0),
                lines = listOf(
                    line.copy(
                        stations = line.stations.mapIndexed { index, station ->
                            if (index == 0) station.copy(radiusMeters = 0) else station
                        },
                    ),
                ),
                transferRelations = listOf(source.transferRelations.first().copy(walkingMinutes = -1)),
            )
        }

        assertFalse(validator.validate(archive).isEmpty())
    }

    @Test
    fun transferStationLineMismatchFails() {
        val source = validArchive()
        val extraLine = source.lines.first().copy(
            lineId = "line-2",
            stations = source.lines.first().stations.map {
                it.copy(stationId = it.stationId.replace("line-1", "line-2"))
            },
        )
        val archive = source.copy(
            lines = source.lines + extraLine,
            transferRelations = listOf(
                source.transferRelations.first().copy(fromStationId = "line-1-b", fromLineId = "line-2"),
            ),
        )

        assertFalse(validator.validate(archive).isEmpty())
    }
}
