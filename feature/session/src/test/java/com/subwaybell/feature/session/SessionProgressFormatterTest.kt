package com.subwaybell.feature.session

import com.subwaybell.core.domain.model.AlertMode
import com.subwaybell.core.domain.model.CalendarMode
import com.subwaybell.core.domain.model.ReminderSettings
import com.subwaybell.core.domain.model.TravelDirection
import com.subwaybell.core.domain.session.RouteSegment
import com.subwaybell.core.domain.session.RouteSessionState
import com.subwaybell.core.domain.session.SegmentTarget
import com.subwaybell.core.domain.session.SessionPhase
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionProgressFormatterTest {
    @Test
    fun formatsRunningSegmentWithNextAlertAndDelay() {
        val state = runningState().copy(
            currentStationId = "a",
            delayOffsetSeconds = 45,
        )

        val summary = SessionProgressFormatter().format(state)

        assertEquals("运行中 - line-1", summary.title)
        assertEquals("当前站: a；下次提醒: b；目标站: transfer-in；晚点 +45 秒", summary.text)
        assertEquals("b", summary.nextAlertStationId)
        assertEquals("晚点 +45 秒", summary.delayLabel)
        assertEquals(
            listOf(
                "第 1/2 段: line-1 正向",
                "当前站: a",
                "下次提醒站: b",
                "换乘目标: transfer-in",
                "时间状态: 晚点 +45 秒",
            ),
            summary.detailLines,
        )
    }

    @Test
    fun clampsNextAlertToFirstStationWhenAdvanceCountExceedsSegmentLength() {
        val state = runningState().copy(
            settings = settings(advanceStationCount = 10),
        )

        val summary = SessionProgressFormatter().format(state)

        assertEquals("a", summary.nextAlertStationId)
        assertEquals("下次提醒: a；目标站: transfer-in；准点", summary.text)
    }

    @Test
    fun formatsPreparingStateWithoutRouteData() {
        val state = RouteSessionState.preparing(
            routeId = "morning-route",
            startedAtEpochMillis = 1_000,
        )

        val summary = SessionProgressFormatter().format(state)

        assertEquals("正在准备路线数据", summary.title)
        assertEquals("路线: morning-route；准点", summary.text)
        assertEquals(null, summary.nextAlertStationId)
        assertEquals(listOf("路线: morning-route", "时间状态: 准点"), summary.detailLines)
    }

    @Test
    fun includesErrorMessageWhenSessionHasError() {
        val state = RouteSessionState.idle().copy(
            phase = SessionPhase.Error,
            errorMessage = "无法加载路线数据",
        )

        val summary = SessionProgressFormatter().format(state)

        assertEquals("错误", summary.title)
        assertEquals("无法加载路线数据；准点", summary.text)
        assertEquals(listOf("无法加载路线数据", "时间状态: 准点"), summary.detailLines)
    }

    private fun runningState() = RouteSessionState.running(
        routeId = "commute",
        startedAtEpochMillis = 0,
        calendarProfileId = "workday",
        settings = settings(),
        segments = listOf(
            RouteSegment(
                segmentIndex = 0,
                lineId = "line-1",
                direction = TravelDirection.Forward,
                fromStationId = "a",
                toStationId = "transfer-in",
                stationIds = listOf("a", "b", "transfer-in"),
                plannedDurationsSeconds = listOf(120, 120),
                targetStationId = "transfer-in",
                targetType = SegmentTarget.Transfer,
                transferAfterSegment = true,
            ),
            RouteSegment(
                segmentIndex = 1,
                lineId = "line-2",
                direction = TravelDirection.Forward,
                fromStationId = "transfer-out",
                toStationId = "end",
                stationIds = listOf("transfer-out", "next", "end"),
                plannedDurationsSeconds = listOf(90, 120),
                targetStationId = "end",
                targetType = SegmentTarget.Destination,
            ),
        ),
    )

    private fun settings(advanceStationCount: Int = 1) = ReminderSettings(
        advanceStationCount = advanceStationCount,
        transferAlertMode = AlertMode.Vibrate,
        destinationAlertMode = AlertMode.Sound,
        enableTransferLocationCorrection = true,
        enableDestinationLocationCorrection = true,
        calendarMode = CalendarMode.Workday,
        locationTickSeconds = 15,
    )
}
