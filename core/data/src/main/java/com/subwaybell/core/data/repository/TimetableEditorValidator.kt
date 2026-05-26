package com.subwaybell.core.data.repository

class TimetableEditorValidator {
    fun validate(
        draft: TimetableEditorDraft,
        lines: List<TimetableEditorLineDraft>,
    ): List<String> = buildList {
        addDuplicateErrors("profileId", draft.profiles.map { it.profileId })
        addDuplicateErrors("segmentId", draft.segments.map { it.segmentId })

        draft.profiles.forEach { profile ->
            if (!profile.ruleType.isValid) {
                add("Profile ${profile.profileId} has invalid ruleType ${profile.ruleType.storedValue}")
            }
        }

        val lineById = lines.associateBy { it.lineId }
        val stationIds = lines.flatMap { it.stationIdsByOrder }.toSet()
        val profileIds = draft.profiles.map { it.profileId }.toSet()

        draft.segments.forEach { segment ->
            val direction = segment.direction.lowercase()
            val line = lineById[segment.lineId]

            if (direction !in ValidDirections) {
                add("Segment ${segment.segmentId} has invalid direction ${segment.direction}")
            }
            if (line == null) {
                add("Segment ${segment.segmentId} references missing lineId ${segment.lineId}")
            }
            if (segment.profileId !in profileIds) {
                add("Segment ${segment.segmentId} references missing profileId ${segment.profileId}")
            }
            if (line == null && segment.fromStationId !in stationIds) {
                add("Segment ${segment.segmentId} references missing fromStationId ${segment.fromStationId}")
            }
            if (line == null && segment.toStationId !in stationIds) {
                add("Segment ${segment.segmentId} references missing toStationId ${segment.toStationId}")
            }
            if (line != null && segment.fromStationId !in line.stationIdsByOrder) {
                add("Segment ${segment.segmentId} references missing fromStationId ${segment.fromStationId} on lineId ${segment.lineId}")
            }
            if (line != null && segment.toStationId !in line.stationIdsByOrder) {
                add("Segment ${segment.segmentId} references missing toStationId ${segment.toStationId} on lineId ${segment.lineId}")
            }
            if (segment.durationSeconds <= 0) {
                add("Segment ${segment.segmentId} has non-positive duration")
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

    private fun MutableList<String>.addDuplicateErrors(label: String, values: List<String>) {
        values
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { add("Duplicate $label: $it") }
    }

    private fun validateConnectivity(
        draft: TimetableEditorDraft,
        lines: List<TimetableEditorLineDraft>,
    ): List<String> = buildList {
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

                    val expectedPairs = line.expectedPairs(direction)
                    val actualPairs = segments.map { it.fromStationId to it.toStationId }.toSet()

                    expectedPairs.forEach { pair ->
                        if (pair !in actualPairs) {
                            add(
                                "Missing $direction timetable segment for line ${line.lineId} profile $profileId: " +
                                    "${pair.first} -> ${pair.second}",
                            )
                        }
                    }
                    actualPairs
                        .filter { it !in expectedPairs }
                        .forEach { pair ->
                            add(
                                "Unexpected $direction timetable segment for line ${line.lineId} profile $profileId: " +
                                    "${pair.first} -> ${pair.second}",
                            )
                        }
                }
            }
        }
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
