package com.subwaybell.feature.session

import com.subwaybell.core.domain.model.TravelDirection
import com.subwaybell.core.domain.session.RouteSegment
import com.subwaybell.core.domain.session.RouteSessionState
import com.subwaybell.core.domain.session.SegmentTarget
import com.subwaybell.core.domain.session.SessionPhase
import javax.inject.Inject

data class SessionProgressSummary(
    val title: String,
    val text: String,
    val detailLines: List<String>,
    val nextAlertStationId: String?,
    val delayLabel: String,
)

class SessionProgressFormatter @Inject constructor() {
    fun format(state: RouteSessionState): SessionProgressSummary {
        val currentSegment = state.segments.getOrNull(state.currentSegmentIndex)
        val delayLabel = delayLabel(state.delayOffsetSeconds)
        return if (currentSegment == null) {
            formatWithoutSegment(state, delayLabel)
        } else {
            formatWithSegment(state, currentSegment, delayLabel)
        }
    }

    private fun formatWithoutSegment(
        state: RouteSessionState,
        delayLabel: String,
    ): SessionProgressSummary {
        val leading = state.errorMessage
            ?: state.routeId?.let { "路线: $it" }
            ?: "未选择路线"
        val detailLines = listOfNotNull(
            state.errorMessage,
            state.routeId?.let { "路线: $it" },
            "时间状态: $delayLabel",
        ).distinct()

        return SessionProgressSummary(
            title = phaseLabel(state.phase),
            text = textParts(leading, delayLabel),
            detailLines = detailLines,
            nextAlertStationId = null,
            delayLabel = delayLabel,
        )
    }

    private fun formatWithSegment(
        state: RouteSessionState,
        segment: RouteSegment,
        delayLabel: String,
    ): SessionProgressSummary {
        val nextAlertStationId = nextAlertStationId(segment, state.settings.advanceStationCount)
        val targetTypeLabel = targetLabel(segment.targetType)
        val text = textParts(
            state.currentStationId?.let { "当前站: $it" },
            nextAlertStationId?.let { "下次提醒: $it" },
            "目标站: ${segment.targetStationId}",
            delayLabel,
        )
        val detailLines = buildList {
            add(
                "第 ${state.currentSegmentIndex + 1}/${state.segments.size} 段: " +
                    "${segment.lineId} ${directionLabel(segment.direction)}",
            )
            state.currentStationId?.let { add("当前站: $it") }
            add("下次提醒站: ${nextAlertStationId ?: "--"}")
            add("$targetTypeLabel: ${segment.targetStationId}")
            add("时间状态: $delayLabel")
        }

        return SessionProgressSummary(
            title = "${phaseLabel(state.phase)} - ${segment.lineId}",
            text = text,
            detailLines = detailLines,
            nextAlertStationId = nextAlertStationId,
            delayLabel = delayLabel,
        )
    }

    private fun nextAlertStationId(segment: RouteSegment, advanceStationCount: Int): String? {
        val targetIndex = segment.stationIds.indexOf(segment.targetStationId)
        if (targetIndex < 0) return null
        val alertIndex = (targetIndex - advanceStationCount.coerceAtLeast(1)).coerceAtLeast(0)
        return segment.stationIds.getOrNull(alertIndex)
    }

    private fun textParts(vararg parts: String?): String {
        val text = parts.filterNotNull().joinToString(separator = "; ")
        return text.replace("; ", "；")
    }

    private fun delayLabel(delayOffsetSeconds: Int): String =
        when {
            delayOffsetSeconds > 0 -> "晚点 +${delayOffsetSeconds} 秒"
            delayOffsetSeconds < 0 -> "提前 ${-delayOffsetSeconds} 秒"
            else -> "准点"
        }

    private fun phaseLabel(phase: SessionPhase): String =
        when (phase) {
            SessionPhase.Idle -> "未开始"
            SessionPhase.Preparing -> "正在准备路线数据"
            SessionPhase.Running -> "运行中"
            SessionPhase.ApproachingTransfer -> "接近换乘站"
            SessionPhase.TransferWindow -> "换乘纠偏窗口"
            SessionPhase.TransferConfirmed -> "已确认换乘"
            SessionPhase.ApproachingDestination -> "接近终点站"
            SessionPhase.Alerting -> "正在提醒"
            SessionPhase.Completed -> "已完成"
            SessionPhase.Paused -> "已暂停"
            SessionPhase.Error -> "错误"
        }

    private fun directionLabel(direction: TravelDirection): String =
        when (direction) {
            TravelDirection.Forward -> "正向"
            TravelDirection.Backward -> "反向"
        }

    private fun targetLabel(target: SegmentTarget): String =
        when (target) {
            SegmentTarget.Transfer -> "换乘目标"
            SegmentTarget.Destination -> "终点目标"
        }
}
