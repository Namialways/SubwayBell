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
}
