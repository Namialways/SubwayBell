package com.subwaybell.core.domain.session

import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.TimetableProfile
import com.subwaybell.core.domain.model.TimetableRuleType
import com.subwaybell.core.domain.model.TimetableSegment
import com.subwaybell.core.domain.model.TravelDirection
import java.time.DayOfWeek
import java.time.LocalDate

class TimetablePlanner {
    fun selectProfile(
        calendarMode: CalendarMode,
        date: LocalDate,
        profiles: List<TimetableProfile>,
    ): TimetableProfile {
        require(profiles.isNotEmpty()) { "At least one timetable profile is required" }

        val desiredRule = when (calendarMode) {
            CalendarMode.Workday -> TimetableRuleType.Weekday
            CalendarMode.Weekend -> TimetableRuleType.Weekend
            CalendarMode.Holiday -> TimetableRuleType.Holiday
            CalendarMode.Special -> TimetableRuleType.Special
            CalendarMode.Auto -> if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) {
                TimetableRuleType.Weekend
            } else {
                TimetableRuleType.Weekday
            }
        }

        return profiles.firstOrNull { it.ruleType == desiredRule }
            ?: profiles.firstOrNull { it.isDefault }
            ?: profiles.first()
    }

    fun durationBetween(
        lineId: String,
        profileId: String,
        direction: TravelDirection,
        stationIds: List<String>,
        fromStationId: String,
        toStationId: String,
        segments: List<TimetableSegment>,
    ): Int {
        val path = when (direction) {
            TravelDirection.Forward -> stationIds
            TravelDirection.Backward -> stationIds.asReversed()
        }
        val fromIndex = path.indexOf(fromStationId)
        val toIndex = path.indexOf(toStationId)

        require(fromIndex >= 0) { "Unknown fromStationId: $fromStationId" }
        require(toIndex >= 0) { "Unknown toStationId: $toStationId" }
        require(toIndex >= fromIndex) { "Destination must be after start in travel path" }

        val segmentLookup = segments
            .filter { it.lineId == lineId && it.profileId == profileId && it.direction == direction }
            .associateBy { it.fromStationId to it.toStationId }

        return path.subList(fromIndex, toIndex + 1)
            .zipWithNext()
            .sumOf { (from, to) ->
                segmentLookup[from to to]?.durationSeconds
                    ?: error("Missing timetable segment from $from to $to")
            }
    }
}
