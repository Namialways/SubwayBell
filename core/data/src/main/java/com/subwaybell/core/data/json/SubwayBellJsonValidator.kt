package com.subwaybell.core.data.json

import com.subwaybell.core.data.repository.LineEditorNodeInput
import com.subwaybell.core.data.repository.LineEditorValidator
import com.subwaybell.core.data.repository.TimetableEditorDraft
import com.subwaybell.core.data.repository.TimetableEditorLineDraft
import com.subwaybell.core.data.repository.TimetableEditorValidator
import com.subwaybell.core.data.repository.TimetableProfileDraft
import com.subwaybell.core.data.repository.TimetableRuleType
import com.subwaybell.core.data.repository.TimetableSegmentDraft

class SubwayBellJsonValidator {
    private val lineEditorValidator = LineEditorValidator()
    private val timetableEditorValidator = TimetableEditorValidator()

    fun validate(archive: SubwayBellArchive): List<String> = buildList {
        if (archive.schemaVersion !in SUPPORTED_SCHEMA_VERSIONS) {
            add("不支持的数据版本: ${archive.schemaVersion}")
        }

        validateSettings(archive.settings).forEach(::add)

        addDuplicateErrors("stationGroupId", archive.stationGroups.map { it.stationGroupId })
        addDuplicateErrors("lineId", archive.lines.map { it.lineId })
        addDuplicateErrors("transferId", archive.transferRelations.map { it.transferId })
        addDuplicateErrors("overrideId", archive.directionOverrides.map { it.overrideId })
        addDuplicateErrors(
            "directionOverride",
            archive.directionOverrides.map { "${it.lineId}|${it.fromStationId}|${it.toStationId}" },
        )
        addDuplicateErrors("routeId", archive.routePresets.map { it.routeId })

        val stationIds = archive.lines.flatMap { it.stations }.map { it.stationId }.toSet()
        val stationLineIds = archive.lines.flatMap { line ->
            line.stations.map { station -> station.stationId to line.lineId }
        }.toMap()
        addDuplicateErrors("stationId", archive.lines.flatMap { it.stations }.map { it.stationId })

        archive.lines.forEach { line ->
            lineEditorValidator.validateLine(
                lineId = line.lineId,
                layoutMode = line.layoutMode,
                branchType = line.branchType,
                nodes = line.stations.map { it.toLineEditorNodeInput() },
            ).forEach(::add)
            line.stations.forEach { station ->
                if (archive.stationGroups.none { it.stationGroupId == station.stationGroupId }) {
                    add("站点 ${station.stationId} 引用了不存在的站点组 ${station.stationGroupId}")
                }
            }
        }

        val lineIds = archive.lines.map { it.lineId }.toSet()
        archive.transferRelations.forEach { transfer ->
            if (transfer.walkingMinutes < 0) {
                add("换乘关系 ${transfer.transferId} 的步行时间不能为负数")
            }
            if (transfer.fromStationId !in stationIds) {
                add("换乘关系 ${transfer.transferId} 引用了不存在的起点站 ${transfer.fromStationId}")
            }
            if (transfer.toStationId !in stationIds) {
                add("换乘关系 ${transfer.transferId} 引用了不存在的终点站 ${transfer.toStationId}")
            }
            if (transfer.fromLineId !in lineIds) {
                add("换乘关系 ${transfer.transferId} 引用了不存在的起点线路 ${transfer.fromLineId}")
            }
            if (transfer.toLineId !in lineIds) {
                add("换乘关系 ${transfer.transferId} 引用了不存在的终点线路 ${transfer.toLineId}")
            }
            if (stationLineIds[transfer.fromStationId] != null && stationLineIds[transfer.fromStationId] != transfer.fromLineId) {
                add("换乘关系 ${transfer.transferId} 的起点站 ${transfer.fromStationId} 不在线路 ${transfer.fromLineId} 上")
            }
            if (stationLineIds[transfer.toStationId] != null && stationLineIds[transfer.toStationId] != transfer.toLineId) {
                add("换乘关系 ${transfer.transferId} 的终点站 ${transfer.toStationId} 不在线路 ${transfer.toLineId} 上")
            }
        }

        timetableEditorValidator.validate(
            archive.toTimetableEditorDraft(),
            archive.lines.map { it.toTimetableEditorLineDraft() },
        ).forEach { add(it.message) }

        archive.directionOverrides.forEach { override ->
            if (override.selectedDirection.lowercase() !in VALID_DIRECTIONS) {
                add("方向覆盖 ${override.overrideId} 的方向无效: ${override.selectedDirection}")
            }
            if (override.lineId !in lineIds) {
                add("方向覆盖 ${override.overrideId} 引用了不存在的线路 ${override.lineId}")
            }
            if (override.fromStationId !in stationIds) {
                add("方向覆盖 ${override.overrideId} 引用了不存在的起点站 ${override.fromStationId}")
            }
            if (override.toStationId !in stationIds) {
                add("方向覆盖 ${override.overrideId} 引用了不存在的终点站 ${override.toStationId}")
            }
            if (stationLineIds[override.fromStationId] != null && stationLineIds[override.fromStationId] != override.lineId) {
                add("方向覆盖 ${override.overrideId} 的起点站 ${override.fromStationId} 不在线路 ${override.lineId} 上")
            }
            if (stationLineIds[override.toStationId] != null && stationLineIds[override.toStationId] != override.lineId) {
                add("方向覆盖 ${override.overrideId} 的终点站 ${override.toStationId} 不在线路 ${override.lineId} 上")
            }
        }

        archive.routePresets.forEach { route ->
            if (route.startStationId !in stationIds) {
                add("路线 ${route.routeId} 引用了不存在的起点站 ${route.startStationId}")
            }
            route.transferStationIds.forEach { stationId ->
                if (stationId !in stationIds) {
                    add("路线 ${route.routeId} 引用了不存在的换乘站 $stationId")
                }
            }
            if (route.endStationId !in stationIds) {
                add("路线 ${route.routeId} 引用了不存在的终点站 ${route.endStationId}")
            }
        }
    }

    private fun validateSettings(settings: ArchiveSettings): List<String> = buildList {
        if (settings.advanceStationCount <= 0) {
            add("设置中的提前提醒站数必须大于 0")
        }
        if (settings.locationTickSeconds <= 0) {
            add("设置中的定位间隔必须大于 0")
        }
        if (settings.transferAlertMode.lowercase() !in VALID_ALERT_MODES) {
            add("设置中的换乘提醒方式无效: ${settings.transferAlertMode}")
        }
        if (settings.destinationAlertMode.lowercase() !in VALID_ALERT_MODES) {
            add("设置中的终点提醒方式无效: ${settings.destinationAlertMode}")
        }
        if (settings.calendarMode.lowercase() !in VALID_CALENDAR_MODES) {
            add("设置中的日历模式无效: ${settings.calendarMode}")
        }
    }

    private fun MutableList<String>.addDuplicateErrors(label: String, values: List<String>) {
        values
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { add("重复的 ${label.duplicateFieldLabel()}：$it") }
    }

    private companion object {
        val SUPPORTED_SCHEMA_VERSIONS = setOf(1, 2)
        val VALID_ALERT_MODES = setOf("vibrate", "sound")
        val VALID_CALENDAR_MODES = setOf("auto", "weekday", "workday", "weekend", "holiday", "special")
        val VALID_DIRECTIONS = setOf("forward", "backward")
    }
}

private fun String.duplicateFieldLabel(): String =
    when (this) {
        "stationGroupId" -> "站点组编号"
        "lineId" -> "线路编号"
        "transferId" -> "换乘关系编号"
        "overrideId" -> "方向覆盖编号"
        "directionOverride" -> "方向覆盖组合"
        "routeId" -> "路线编号"
        "stationId" -> "站点编号"
        else -> this
    }

private fun SubwayBellArchive.toTimetableEditorDraft(): TimetableEditorDraft =
    TimetableEditorDraft(
        profiles = timetableProfiles.map {
            TimetableProfileDraft(
                profileId = it.profileId,
                name = it.name,
                ruleType = TimetableRuleType.fromStoredValue(it.ruleType),
                isDefault = it.isDefault,
            )
        },
        segments = timetableSegments.map {
            TimetableSegmentDraft(
                segmentId = it.segmentId,
                lineId = it.lineId,
                profileId = it.profileId,
                fromStationId = it.fromStationId,
                toStationId = it.toStationId,
                direction = it.direction,
                durationSeconds = it.durationSeconds,
            )
        },
    )

private fun ArchiveLine.toTimetableEditorLineDraft(): TimetableEditorLineDraft =
    TimetableEditorLineDraft(
        lineId = lineId,
        isLoop = isLoop,
        stationIdsByOrder = stations.sortedBy { it.order }.map { it.stationId },
    )

private fun ArchiveStation.toLineEditorNodeInput(): LineEditorNodeInput =
    ArchiveStationLineEditorNodeInput(
        stationId = stationId,
        order = order,
        latitude = latitude,
        longitude = longitude,
        radiusMeters = radiusMeters,
    )

private data class ArchiveStationLineEditorNodeInput(
    override val stationId: String,
    override val order: Int,
    override val latitude: Double?,
    override val longitude: Double?,
    override val radiusMeters: Int,
) : LineEditorNodeInput
