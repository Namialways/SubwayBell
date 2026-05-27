package com.subwaybell.core.data.repository

class TimetableEditorValidator {
    fun validate(
        draft: TimetableEditorDraft,
        lines: List<TimetableEditorLineDraft>,
    ): List<TimetableValidationError> = buildList {
        addDuplicateErrors("profileId", draft.profiles.map { it.profileId })
        addDuplicateErrors("segmentId", draft.segments.map { it.segmentId })

        draft.profiles.forEach { profile ->
            if (!profile.ruleType.isValid) {
                addError(
                    code = TimetableValidationErrorCode.InvalidRuleType,
                    message = "时刻表 ${profile.profileId} 的规则类型无效: ${profile.ruleType.storedValue}",
                    entityId = profile.profileId,
                    profileId = profile.profileId,
                )
            }
        }

        val lineById = lines.associateBy { it.lineId }
        val stationIds = lines.flatMap { it.stationIdsByOrder }.toSet()
        val profileIds = draft.profiles.map { it.profileId }.toSet()

        draft.segments.forEach { segment ->
            val direction = segment.direction.lowercase()
            val line = lineById[segment.lineId]

            if (direction !in ValidDirections) {
                addError(
                    code = TimetableValidationErrorCode.InvalidDirection,
                    message = "区间 ${segment.segmentId} 的方向无效: ${segment.direction}",
                    entityId = segment.segmentId,
                    lineId = segment.lineId,
                    profileId = segment.profileId,
                )
            }
            if (line == null) {
                addError(
                    code = TimetableValidationErrorCode.MissingLineId,
                    message = "区间 ${segment.segmentId} 引用了不存在的线路 ${segment.lineId}",
                    entityId = segment.segmentId,
                    lineId = segment.lineId,
                    profileId = segment.profileId,
                )
            }
            if (segment.profileId !in profileIds) {
                addError(
                    code = TimetableValidationErrorCode.MissingProfileId,
                    message = "区间 ${segment.segmentId} 引用了不存在的时刻表 ${segment.profileId}",
                    entityId = segment.segmentId,
                    lineId = segment.lineId,
                    profileId = segment.profileId,
                )
            }
            if (line == null && segment.fromStationId !in stationIds) {
                addError(
                    code = TimetableValidationErrorCode.MissingFromStationId,
                    message = "区间 ${segment.segmentId} 引用了不存在的起点站 ${segment.fromStationId}",
                    entityId = segment.segmentId,
                    lineId = segment.lineId,
                    profileId = segment.profileId,
                    stationId = segment.fromStationId,
                )
            }
            if (line == null && segment.toStationId !in stationIds) {
                addError(
                    code = TimetableValidationErrorCode.MissingToStationId,
                    message = "区间 ${segment.segmentId} 引用了不存在的终点站 ${segment.toStationId}",
                    entityId = segment.segmentId,
                    lineId = segment.lineId,
                    profileId = segment.profileId,
                    stationId = segment.toStationId,
                )
            }
            if (line != null && segment.fromStationId !in line.stationIdsByOrder) {
                addError(
                    code = TimetableValidationErrorCode.MissingFromStationId,
                    message = "区间 ${segment.segmentId} 的起点站 ${segment.fromStationId} 不在线路 ${segment.lineId} 上",
                    entityId = segment.segmentId,
                    lineId = segment.lineId,
                    profileId = segment.profileId,
                    stationId = segment.fromStationId,
                )
            }
            if (line != null && segment.toStationId !in line.stationIdsByOrder) {
                addError(
                    code = TimetableValidationErrorCode.MissingToStationId,
                    message = "区间 ${segment.segmentId} 的终点站 ${segment.toStationId} 不在线路 ${segment.lineId} 上",
                    entityId = segment.segmentId,
                    lineId = segment.lineId,
                    profileId = segment.profileId,
                    stationId = segment.toStationId,
                )
            }
            if (segment.durationSeconds <= 0) {
                addError(
                    code = TimetableValidationErrorCode.NonPositiveDuration,
                    message = "区间 ${segment.segmentId} 的耗时必须大于 0",
                    entityId = segment.segmentId,
                    lineId = segment.lineId,
                    profileId = segment.profileId,
                )
            }
        }

        validateConnectivity(draft, lines).forEach(::add)
    }

    fun validateForSave(
        draft: TimetableEditorDraft,
        lines: List<TimetableEditorLineDraft>,
    ): SaveTimetableResult {
        val normalized = normalizeRuleTypes(draft)
        val errors = validate(normalized, lines)
        return if (errors.isEmpty()) {
            SaveTimetableResult.Success(normalized)
        } else {
            SaveTimetableResult.Failure(errors)
        }
    }

    fun normalizeRuleTypes(draft: TimetableEditorDraft): TimetableEditorDraft =
        draft.copy(
            profiles = draft.profiles.map { profile ->
                profile.copy(ruleType = TimetableRuleType.fromStoredValue(profile.ruleType.storedValue))
            },
        )

    private fun MutableList<TimetableValidationError>.addDuplicateErrors(label: String, values: List<String>) {
        values
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach {
                addError(
                    code = when (label) {
                        "profileId" -> TimetableValidationErrorCode.DuplicateProfileId
                        "segmentId" -> TimetableValidationErrorCode.DuplicateSegmentId
                        else -> TimetableValidationErrorCode.DuplicateProfileId
                    },
                    message = "重复的 ${label.duplicateFieldLabel()}：$it",
                    entityId = it,
                    profileId = if (label == "profileId") it else null,
                )
            }
    }

    private fun validateConnectivity(
        draft: TimetableEditorDraft,
        lines: List<TimetableEditorLineDraft>,
    ): List<TimetableValidationError> = buildList {
        val profileIds = draft.profiles.map { it.profileId }.toSet()
        val linesById = lines.associateBy { it.lineId }

        lines.forEach { line ->
            if (line.stationIdsByOrder.size < 2) return@forEach

            profileIds.forEach { profileId ->
                ValidDirections.forEach { direction ->
                    val segments = draft.segments.filter {
                        it.lineId == line.lineId &&
                            it.profileId == profileId &&
                            it.direction.lowercase() == direction &&
                            linesById[it.lineId]?.stationIdsByOrder?.contains(it.fromStationId) == true &&
                            linesById[it.lineId]?.stationIdsByOrder?.contains(it.toStationId) == true
                    }
                    if (segments.isEmpty()) return@forEach

                    val pairCounts = segments.groupingBy { it.fromStationId to it.toStationId }.eachCount()
                    pairCounts.filterValues { it > 1 }.forEach { (pair, _) ->
                        addError(
                            code = TimetableValidationErrorCode.DuplicateSegmentPair,
                            message = "线路 ${line.lineId} 的时刻表 $profileId 存在重复的 ${direction.directionLabel()} 区间: " +
                                "${pair.first} -> ${pair.second}",
                            lineId = line.lineId,
                            profileId = profileId,
                            stationId = pair.first,
                            entityId = "${line.lineId}|$profileId|$direction|${pair.first}|${pair.second}",
                        )
                    }

                    val expectedPairs = line.expectedPairs(direction)
                    val actualPairs = pairCounts.keys

                    expectedPairs.forEach { pair ->
                        if (pair !in actualPairs) {
                            addError(
                                code = TimetableValidationErrorCode.MissingSegmentPair,
                                message = "线路 ${line.lineId} 的时刻表 $profileId 缺少 ${direction.directionLabel()} 区间: " +
                                    "${pair.first} -> ${pair.second}",
                                lineId = line.lineId,
                                profileId = profileId,
                                stationId = pair.first,
                            )
                        }
                    }
                    actualPairs
                        .filter { it !in expectedPairs }
                        .forEach { pair ->
                            addError(
                                code = TimetableValidationErrorCode.UnexpectedSegmentPair,
                                message = "线路 ${line.lineId} 的时刻表 $profileId 包含多余的 ${direction.directionLabel()} 区间: " +
                                    "${pair.first} -> ${pair.second}",
                                lineId = line.lineId,
                                profileId = profileId,
                                stationId = pair.first,
                            )
                        }
                }
            }
        }
    }

    private fun MutableList<TimetableValidationError>.addError(
        code: TimetableValidationErrorCode,
        message: String,
        entityId: String? = null,
        lineId: String? = null,
        profileId: String? = null,
        stationId: String? = null,
    ) {
        add(
            TimetableValidationError(
                code = code,
                message = message,
                entityId = entityId,
                lineId = lineId,
                profileId = profileId,
                stationId = stationId,
            ),
        )
    }

    private fun TimetableEditorLineDraft.expectedPairs(direction: String): Set<Pair<String, String>> {
        val stations = if (direction == "forward") stationIdsByOrder else stationIdsByOrder.asReversed()
        val pairs = stations.zipWithNext().toMutableList()
        if (isLoop && stations.size > 1) {
            pairs += stations.last() to stations.first()
        }
        return pairs.toSet()
    }

    companion object {
        val ValidDirections = setOf("forward", "backward")
    }
}

private fun String.directionLabel(): String =
    when (this) {
        "forward" -> "正向"
        "backward" -> "反向"
        else -> this
    }

private fun String.duplicateFieldLabel(): String =
    when (this) {
        "profileId" -> "时刻表编号"
        "segmentId" -> "区间编号"
        else -> this
    }
