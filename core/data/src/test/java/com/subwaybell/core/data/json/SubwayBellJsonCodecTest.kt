package com.subwaybell.core.data.json

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubwayBellJsonCodecTest {
    private val codec = SubwayBellJsonCodec()

    @Test
    fun archiveRoundTripPreservesAllTopLevelData() {
        val archive = validArchive().copy(
            timetableSegments = validArchive().timetableSegments.mapIndexed { index, segment ->
                if (index == 0) {
                    segment.copy(sourceType = "userCalibration", isUserCalibrated = true)
                } else {
                    segment
                }
            },
        )

        val decoded = codec.decode(codec.encode(archive))

        assertEquals(3, decoded.schemaVersion)
        assertEquals(archive.exportedAt, decoded.exportedAt)
        assertEquals(archive.settings, decoded.settings)
        assertEquals(archive.stationGroups, decoded.stationGroups)
        assertEquals(archive.lines, decoded.lines)
        assertEquals(archive.transferRelations, decoded.transferRelations)
        assertEquals(archive.timetableProfiles, decoded.timetableProfiles)
        assertEquals(archive.timetableSegments, decoded.timetableSegments)
        assertEquals(archive.directionOverrides, decoded.directionOverrides)
        assertEquals(archive.dataSources, decoded.dataSources)
        assertEquals(archive.serviceWindows, decoded.serviceWindows)
        assertEquals(archive.routePresets, decoded.routePresets)
    }

    @Test
    fun archiveEncodingIncludesExportedAtAndDirectionOverridesRootFields() {
        val encoded = codec.encode(validArchive())

        assertTrue(encoded.contains("\"exportedAt\""))
        assertTrue(encoded.contains("\"directionOverrides\""))
        assertTrue(encoded.contains("\"dataSources\""))
        assertTrue(encoded.contains("\"serviceWindows\""))
    }

    @Test
    fun legacyArchiveWithoutDirectionOverridesAndV3MetadataDecodesWithEmptyLists() {
        val legacyJson = codec.encode(validArchive().copy(schemaVersion = 1)).replace(
            Regex(
                pattern = ",\\n\\s+\"directionOverrides\": \\[.*?\\],\\n\\s+\"dataSources\": \\[.*?\\],\\n\\s+\"serviceWindows\": \\[.*?\\],\\n\\s+\"routePresets\":",
                options = setOf(RegexOption.DOT_MATCHES_ALL),
            ),
            ",\n  \"routePresets\":",
        ).replace(
            Regex(
                pattern = ",\\n\\s+\"sourceType\": \"[^\"]+\",\\n\\s+\"isUserCalibrated\": (true|false)",
            ),
            "",
        )

        val decoded = codec.decode(legacyJson)

        assertEquals(1, decoded.schemaVersion)
        assertEquals(emptyList<ArchiveDirectionOverride>(), decoded.directionOverrides)
        assertEquals(emptyList<ArchiveDataSource>(), decoded.dataSources)
        assertEquals(emptyList<ArchiveServiceWindow>(), decoded.serviceWindows)
        assertEquals("unknown", decoded.timetableSegments.first().sourceType)
        assertEquals(false, decoded.timetableSegments.first().isUserCalibrated)
    }

    @Test
    fun missingSchemaVersionFailsDecode() {
        val jsonWithoutSchema = """
            {
              "exportedAt": "2026-05-25T00:00:00+08:00",
              "settings": ${codec.encode(validArchive()).substringAfter("\"settings\":").substringBefore(",\"stationGroups\"")}
            }
        """.trimIndent()

        val result = runCatching { codec.decode(jsonWithoutSchema) }

        assertTrue(result.isFailure)
    }
}
