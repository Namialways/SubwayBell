package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.TimetableProfile
import com.subwaybell.core.domain.model.TimetableRuleType
import com.subwaybell.core.domain.model.TimetableSegment
import com.subwaybell.core.domain.model.TravelDirection
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TimetablePlannerTest {
    private val planner = TimetablePlanner()

    @Test
    fun manualCalendarModeSelectsMatchingProfile() {
        val selected = planner.selectProfile(
            calendarMode = CalendarMode.Holiday,
            date = LocalDate.of(2026, 10, 1),
            profiles = profiles(),
        )

        assertEquals("holiday", selected.profileId)
    }

    @Test
    fun autoCalendarModeSelectsWeekendForSaturday() {
        val selected = planner.selectProfile(
            calendarMode = CalendarMode.Auto,
            date = LocalDate.of(2026, 5, 30),
            profiles = profiles(),
        )

        assertEquals("weekend", selected.profileId)
    }

    @Test
    fun autoCalendarModeFallsBackToDefaultWorkday() {
        val selected = planner.selectProfile(
            calendarMode = CalendarMode.Auto,
            date = LocalDate.of(2026, 5, 25),
            profiles = profiles(),
        )

        assertEquals("workday", selected.profileId)
    }

    @Test
    fun durationBetweenStationsSumsAdjacentSegments() {
        val duration = planner.durationBetween(
            lineId = "line-1",
            profileId = "workday",
            direction = TravelDirection.Forward,
            stationIds = listOf("a", "b", "c", "d"),
            fromStationId = "a",
            toStationId = "d",
            segments = listOf(
                segment("a-b", "a", "b", 120),
                segment("b-c", "b", "c", 150),
                segment("c-d", "c", "d", 180),
            ),
        )

        assertEquals(450, duration)
    }

    private fun profiles() = listOf(
        TimetableProfile("workday", "工作日", TimetableRuleType.Weekday, isDefault = true),
        TimetableProfile("weekend", "周末", TimetableRuleType.Weekend),
        TimetableProfile("holiday", "节假日", TimetableRuleType.Holiday),
    )

    private fun segment(segmentId: String, from: String, to: String, durationSeconds: Int) =
        TimetableSegment(
            segmentId = segmentId,
            lineId = "line-1",
            profileId = "workday",
            fromStationId = from,
            toStationId = to,
            direction = TravelDirection.Forward,
            durationSeconds = durationSeconds,
        )
}
