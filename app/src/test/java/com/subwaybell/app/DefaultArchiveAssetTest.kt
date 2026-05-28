package com.subwaybell.app

import com.subwaybell.core.data.json.SubwayBellJsonCodec
import com.subwaybell.core.data.json.SubwayBellJsonValidator
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultArchiveAssetTest {
    @Test
    fun defaultArchiveAssetIsValid() {
        val rawJson = File("src/main/assets/default_subway_archive.json").readText()
        val archive = SubwayBellJsonCodec().decode(rawJson)
        val errors = SubwayBellJsonValidator().validate(archive)

        assertEquals(errors.joinToString(separator = "\n"), emptyList<String>(), errors)
        assertTrue(archive.lines.isNotEmpty())
        assertTrue(archive.timetableSegments.all { it.durationSeconds > 0 })
        assertTrue(archive.timetableSegments.all { it.sourceType.isNotBlank() })
        assertTrue(archive.timetableSegments.none { it.sourceType == "unknown" })
        assertTrue(archive.dataSources.isNotEmpty())
        assertTrue(archive.serviceWindows.isNotEmpty())
    }
}
