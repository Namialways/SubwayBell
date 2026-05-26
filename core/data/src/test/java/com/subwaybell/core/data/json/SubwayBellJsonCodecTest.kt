package com.subwaybell.core.data.json

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubwayBellJsonCodecTest {
    private val codec = SubwayBellJsonCodec()

    @Test
    fun archiveRoundTripPreservesAllTopLevelData() {
        val archive = validArchive()

        val decoded = codec.decode(codec.encode(archive))

        assertEquals(2, decoded.schemaVersion)
        assertEquals(archive.exportedAt, decoded.exportedAt)
        assertEquals(archive.settings, decoded.settings)
        assertEquals(archive.stationGroups, decoded.stationGroups)
        assertEquals(archive.lines, decoded.lines)
        assertEquals(archive.transferRelations, decoded.transferRelations)
        assertEquals(archive.timetableProfiles, decoded.timetableProfiles)
        assertEquals(archive.timetableSegments, decoded.timetableSegments)
        assertEquals(archive.directionOverrides, decoded.directionOverrides)
        assertEquals(archive.routePresets, decoded.routePresets)
    }

    @Test
    fun archiveEncodingIncludesExportedAtAndDirectionOverridesRootFields() {
        val encoded = codec.encode(validArchive())

        assertTrue(encoded.contains("\"exportedAt\""))
        assertTrue(encoded.contains("\"directionOverrides\""))
    }

    @Test
    fun legacyArchiveWithoutDirectionOverridesDecodesWithEmptyList() {
        val legacyJson = codec.encode(validArchive().copy(schemaVersion = 1)).replace(
            Regex(
                pattern = ",\\n\\s+\"directionOverrides\": \\[.*?\\],\\n\\s+\"routePresets\":",
                options = setOf(RegexOption.DOT_MATCHES_ALL),
            ),
            ",\n  \"routePresets\":",
        )

        val decoded = codec.decode(legacyJson)

        assertEquals(1, decoded.schemaVersion)
        assertEquals(emptyList<ArchiveDirectionOverride>(), decoded.directionOverrides)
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
