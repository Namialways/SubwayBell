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
}
