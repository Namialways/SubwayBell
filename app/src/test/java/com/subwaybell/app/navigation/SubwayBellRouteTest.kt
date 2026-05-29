package com.subwaybell.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SubwayBellRouteTest {
    @Test
    fun lineNewRouteIsExplicitAndSeparateFromLineEditorIds() {
        assertEquals("editor/line/new", SubwayBellRoute.LineNew)
        assertEquals("editor/line/line-10", SubwayBellRoute.lineEditor("line-10"))
        assertNotEquals(SubwayBellRoute.LineNew, SubwayBellRoute.lineEditor("line-10"))
    }

    @Test
    fun stationNodeDetailRouteIncludesLineAndStation() {
        assertEquals(
            "editor/line/line-10/station/station-a",
            SubwayBellRoute.stationNodeDetail("line-10", "station-a"),
        )
    }

    @Test
    fun routeBuildersEncodeSpecialCharacters() {
        assertEquals(
            "editor/line/%E7%BA%BF%E8%B7%AF%2010/station/%E8%8B%B9%E6%9E%9C%E5%9B%AD%2F%E5%8F%A4%E5%9F%8E",
            SubwayBellRoute.stationNodeDetail("线路 10", "苹果园/古城"),
        )
    }
}
