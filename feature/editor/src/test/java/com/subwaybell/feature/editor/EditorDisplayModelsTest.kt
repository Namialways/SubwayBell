package com.subwaybell.feature.editor

import com.subwaybell.core.data.repository.TimetableRuleType
import com.subwaybell.core.domain.model.BranchType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EditorDisplayModelsTest {
    @Test
    fun timetableSegmentLabelUsesStationNames() {
        val state = TimetableEditorUiState(
            isLoading = false,
            lines = listOf(
                timetableLine(
                    lineId = "line-1",
                    stations = listOf(
                        timetableStation("station-a", lineId = "line-1", order = 1, name = "苹果园"),
                        timetableStation("station-b", lineId = "line-1", order = 2, name = "古城"),
                    ),
                ),
            ),
            selectedLineId = "line-1",
        )
        val segment = timetableSegmentDraft(
            fromStationId = "station-a",
            toStationId = "station-b",
        ).toUiState()

        assertEquals("苹果园 -> 古城", segment.stationPairLabel(state))
    }

    @Test
    fun unknownTimetableStationDoesNotExposeInternalId() {
        val state = TimetableEditorUiState(isLoading = false)

        assertEquals("未知站点", state.stationName("station-secret-id"))
        assertEquals("未匹配到当前线路站点", state.stationSummary("station-secret-id"))
    }

    @Test
    fun timetableStationSummaryUsesOrderAndTransferFlag() {
        val state = TimetableEditorUiState(
            isLoading = false,
            lines = listOf(
                timetableLine(
                    lineId = "line-1",
                    stations = listOf(
                        station(
                            stationId = "station-xizhimen",
                            stationGroupId = "group-secret",
                            lineId = "line-1",
                            order = 2,
                            name = "西直门",
                            isTransferStation = true,
                        ),
                    ),
                ),
            ),
            selectedLineId = "line-1",
        )

        assertEquals("第 2 站 · 换乘站", state.stationSummary("station-xizhimen"))
        assertFalse(state.stationSummary("station-xizhimen").contains("group-secret"))
    }

    @Test
    fun lineEditorNodeSummaryHidesStationGroupId() {
        val node = LineEditorNodeUiState(
            stationGroupId = "group-secret",
            order = 3,
            radiusMeters = 300,
            isTransferStation = true,
        )

        assertEquals("第 3 站 · 换乘站 · 定位半径 300 米", node.userVisibleSummary())
        assertFalse(node.userVisibleSummary().contains("group-secret"))
    }

    @Test
    fun lineEditorNodeSearchMatchesStationName() {
        val nodes = listOf(
            LineEditorNodeUiState(stationId = "station-a", name = "苹果园", order = 1),
            LineEditorNodeUiState(stationId = "station-b", name = "古城", order = 2),
        )

        assertEquals(listOf("古城"), nodes.matchingStationQuery("古").map { it.name })
    }

    @Test
    fun stationSearchSummaryHidesStationGroupId() {
        val station = station(
            stationId = "station-xizhimen",
            stationGroupId = "group-secret",
            lineId = "line-1",
            order = 2,
            name = "西直门",
            isTransferStation = true,
        )

        assertEquals("第 2 站 · 换乘站", station.userVisibleSummary())
        assertFalse(station.userVisibleSummary().contains("group-secret"))
    }

    @Test
    fun calendarAndBranchLabelsAreChinese() {
        assertEquals("工作日", TimetableRuleType.Weekday.userVisibleLabel())
        assertEquals("节假日", TimetableRuleType.Holiday.userVisibleLabel())
        assertEquals("无分支", BranchType.None.userVisibleLabel())
        assertEquals("支线", BranchType.Branch.userVisibleLabel())
    }
}
