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
        require(profiles.isNotEmpty()) { "至少需要一个时刻表" }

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

        require(fromIndex >= 0) { "未知起点站: $fromStationId" }
        require(toIndex >= 0) { "未知终点站: $toStationId" }
        require(toIndex >= fromIndex) { "终点必须在行进方向的起点之后" }

        val segmentLookup = segments
            .filter { it.lineId == lineId && it.profileId == profileId && it.direction == direction }
            .associateBy { it.fromStationId to it.toStationId }

        return path.subList(fromIndex, toIndex + 1)
            .zipWithNext()
            .sumOf { (from, to) ->
                segmentLookup[from to to]?.durationSeconds
                    ?: error("缺少 $from 到 $to 的时刻表区间")
            }
    }
}
