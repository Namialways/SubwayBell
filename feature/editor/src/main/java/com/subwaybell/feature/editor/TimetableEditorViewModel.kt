package com.subwaybell.feature.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subwaybell.core.data.repository.SaveTimetableResult
import com.subwaybell.core.data.repository.TimetableRuleType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class TimetableEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: TimetableEditorRepository,
) : ViewModel() {
    private val dispatcher = Dispatchers.Main.immediate
    private val mutableState = MutableStateFlow(TimetableEditorUiState())
    private val initialLineId = savedStateHandle.get<String>(TimetableEditorRouteArgs.LineId)?.takeIf { it.isNotBlank() }

    val state: StateFlow<TimetableEditorUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch(dispatcher) {
            loadInitialState()
        }
    }

    fun requestLineChange(lineId: String) {
        if (lineId == mutableState.value.selectedLineId) return
        if (mutableState.value.isDirty) {
            mutableState.value = mutableState.value.copy(
                pendingLineSwitch = TimetableEditorPendingLineSwitch(lineId),
                pendingProfileSwitch = null,
                continuityWarning = null,
                errorMessage = null,
            )
        } else {
            viewModelScope.launch(dispatcher) {
                loadLine(lineId)
            }
        }
    }

    fun confirmLineSwitch() {
        val pendingLineId = mutableState.value.pendingLineSwitch?.lineId ?: return
        mutableState.value = mutableState.value.copy(pendingLineSwitch = null)
        viewModelScope.launch(dispatcher) {
            loadLine(pendingLineId)
        }
    }

    fun confirmPendingLineSwitch() {
        confirmLineSwitch()
    }

    fun dismissLineSwitch() {
        mutableState.value = mutableState.value.copy(pendingLineSwitch = null)
    }

    fun dismissPendingLineSwitch() {
        dismissLineSwitch()
    }

    fun requestProfileChange(profileId: String) {
        if (profileId == mutableState.value.selectedProfileId) return
        if (mutableState.value.isDirty) {
            mutableState.value = mutableState.value.copy(
                pendingProfileSwitch = TimetableEditorPendingProfileSwitch(profileId),
                pendingLineSwitch = null,
                continuityWarning = null,
                errorMessage = null,
            )
        } else {
            selectProfileInternal(profileId)
        }
    }

    fun confirmProfileSwitch() {
        val profileId = mutableState.value.pendingProfileSwitch?.profileId ?: return
        mutableState.value = mutableState.value.copy(pendingProfileSwitch = null)
        selectProfileInternal(profileId)
    }

    fun dismissProfileSwitch() {
        mutableState.value = mutableState.value.copy(pendingProfileSwitch = null)
    }

    fun updateSelectedProfileName(name: String) {
        updateSelectedProfile { copy(name = name) }
    }

    fun updateSelectedProfileRuleType(ruleType: TimetableRuleType) {
        updateSelectedProfile { copy(ruleType = ruleType) }
    }

    fun toggleSelectedProfileDefault(isDefault: Boolean) {
        val selectedProfileId = mutableState.value.selectedProfileId ?: return
        mutateDraft {
            val preferredDefaultProfileId = if (isDefault) {
                selectedProfileId
            } else {
                profiles.firstOrNull { it.isDefault && it.profileId != selectedProfileId }?.profileId
            }
            copy(
                profiles = normalizeProfiles(
                    profiles = profiles.map { profile ->
                        when {
                            profile.profileId == selectedProfileId -> profile.copy(isDefault = isDefault)
                            isDefault && profile.isDefault -> profile.copy(isDefault = false)
                            else -> profile
                        }
                    },
                    preferredDefaultProfileId = preferredDefaultProfileId,
                    avoidProfileId = if (isDefault) null else selectedProfileId,
                ),
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun addProfile() {
        val profileId = generateProfileId()
        mutateDraft {
            val updatedProfiles = profiles + TimetableEditorProfileUiState(
                profileId = profileId,
                name = "时刻表 ${profiles.size + 1}",
                ruleType = TimetableRuleType.Weekday,
                isDefault = profiles.isEmpty(),
            )
            copy(
                profiles = normalizeProfiles(
                    profiles = updatedProfiles,
                    preferredDefaultProfileId = profiles.firstOrNull { it.isDefault }?.profileId ?: profileId,
                ),
                selectedProfileId = profileId,
                selectedSegmentId = segments.firstOrNull { it.profileId == profileId }?.segmentId,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun copySelectedProfile() {
        val selected = mutableState.value.selectedProfile ?: return
        val profileId = generateProfileId()
        val selectedSegments = mutableState.value.segments
            .filter { it.profileId == selected.profileId }
            .map { segment ->
                segment.copy(
                    segmentId = generateSegmentId(),
                    profileId = profileId,
                )
            }
        mutateDraft {
            copy(
                profiles = profiles + selected.copy(
                    profileId = profileId,
                    name = "${selected.name} 副本",
                    isDefault = false,
                ),
                segments = segments + selectedSegments,
                selectedProfileId = profileId,
                selectedSegmentId = selectedSegments.firstOrNull()?.segmentId,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun deleteSelectedProfile() {
        val selectedProfileId = mutableState.value.selectedProfileId ?: return
        if (mutableState.value.profiles.size <= 1) {
            mutableState.value = mutableState.value.copy(errorMessage = "至少需要保留一个时刻表")
            return
        }
        mutateDraft {
            val remainingProfiles = profiles.filterNot { it.profileId == selectedProfileId }
            val remainingSegments = segments.filterNot { it.profileId == selectedProfileId }
            val normalizedProfiles = normalizeProfiles(
                profiles = remainingProfiles,
                preferredDefaultProfileId = remainingProfiles.firstOrNull { it.isDefault }?.profileId
                    ?: remainingProfiles.firstOrNull()?.profileId,
            )
            val selectedRemainingProfileId = normalizedProfiles.firstOrNull { it.isDefault }?.profileId
                ?: normalizedProfiles.firstOrNull()?.profileId
            copy(
                profiles = normalizedProfiles,
                segments = remainingSegments,
                selectedProfileId = selectedRemainingProfileId,
                selectedSegmentId = remainingSegments.firstOrNull { it.profileId == selectedRemainingProfileId }?.segmentId,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun selectSegment(segmentId: String) {
        if (mutableState.value.segments.any { it.segmentId == segmentId }) {
            mutableState.value = mutableState.value.copy(selectedSegmentId = segmentId, errorMessage = null)
        }
    }

    fun updateSelectedSegmentFromStationId(stationId: String) {
        requestSelectedSegmentEndpointChange(fromStationId = stationId)
    }

    fun updateSelectedSegmentToStationId(stationId: String) {
        requestSelectedSegmentEndpointChange(toStationId = stationId)
    }

    fun updateSelectedSegmentDurationSeconds(durationText: String) {
        val duration = durationText.toIntOrNull()
        if (duration == null || duration <= 0) {
            mutableState.value = mutableState.value.copy(errorMessage = "耗时必须大于 0")
            return
        }
        updateSelectedSegment {
            copy(
                durationSeconds = duration,
                sourceType = UserCalibrationSourceType,
                isUserCalibrated = true,
            )
        }
    }

    fun updateStationSearchQuery(query: String) {
        mutableState.value = mutableState.value.copy(stationSearchQuery = query, errorMessage = null)
        viewModelScope.launch(dispatcher) {
            val results = if (query.isBlank()) emptyList() else repository.searchStations(query)
            mutableState.value = mutableState.value.copy(stationSearchResults = results)
        }
    }

    fun jumpToSearchResult(stationId: String) {
        val matchingSegment = mutableState.value.segments.firstOrNull { segment ->
            segment.profileId == mutableState.value.selectedProfileId &&
                (segment.fromStationId == stationId || segment.toStationId == stationId)
        }
        if (matchingSegment != null) {
            mutableState.value = mutableState.value.copy(
                selectedSegmentId = matchingSegment.segmentId,
                errorMessage = null,
            )
        }
    }

    fun setSearchResultAsFrom(stationId: String) {
        requestSelectedSegmentEndpointChange(fromStationId = stationId)
    }

    fun setSearchResultAsTo(stationId: String) {
        requestSelectedSegmentEndpointChange(toStationId = stationId)
    }

    fun addSegment() {
        val lineId = mutableState.value.selectedLineId ?: return
        val profileId = mutableState.value.selectedProfileId ?: return
        val segmentId = generateSegmentId()
        val selectedProfileSegments = mutableState.value.selectedProfileSegments
        val template = selectedProfileSegments.lastOrNull()
            ?: TimetableEditorSegmentUiState(
                segmentId = segmentId,
                lineId = lineId,
                profileId = profileId,
                fromStationId = "",
                toStationId = "",
                direction = "forward",
                durationSeconds = 120,
                sourceType = UserCalibrationSourceType,
                isUserCalibrated = true,
            )
        mutateDraft {
            copy(
                segments = segments + template.copy(
                    segmentId = segmentId,
                    profileId = profileId,
                    lineId = lineId,
                ),
                selectedSegmentId = segmentId,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun insertSegmentBefore() {
        val selectedSegment = mutableState.value.selectedSegment ?: return addSegment()
        val insertIndex = mutableState.value.segments.indexOfFirst { it.segmentId == selectedSegment.segmentId }
        if (insertIndex < 0) return addSegment()
        val inserted = selectedSegment.copy(
            segmentId = generateSegmentId(),
            sourceType = UserCalibrationSourceType,
            isUserCalibrated = true,
        )
        mutateDraft {
            val updatedSegments = segments.toMutableList().also { list ->
                list.add(insertIndex, inserted)
            }
            copy(
                segments = updatedSegments,
                selectedSegmentId = inserted.segmentId,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun insertSegmentAfter() {
        val selectedSegment = mutableState.value.selectedSegment ?: return addSegment()
        val insertIndex = mutableState.value.segments.indexOfFirst { it.segmentId == selectedSegment.segmentId }
        if (insertIndex < 0) return addSegment()
        val inserted = selectedSegment.copy(
            segmentId = generateSegmentId(),
            sourceType = UserCalibrationSourceType,
            isUserCalibrated = true,
        )
        mutateDraft {
            val updatedSegments = segments.toMutableList().also { list ->
                list.add((insertIndex + 1).coerceAtMost(list.size), inserted)
            }
            copy(
                segments = updatedSegments,
                selectedSegmentId = inserted.segmentId,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun copyPreviousSegment() {
        val selectedIndex = mutableState.value.segments.indexOfFirst { it.segmentId == mutableState.value.selectedSegmentId }
        if (selectedIndex <= 0) return addSegment()
        val previous = mutableState.value.segments[selectedIndex - 1]
        if (previous.profileId != mutableState.value.selectedProfileId) return addSegment()
        val inserted = previous.copy(
            segmentId = generateSegmentId(),
            sourceType = UserCalibrationSourceType,
            isUserCalibrated = true,
        )
        mutateDraft {
            val updatedSegments = segments.toMutableList().also { list ->
                list.add(selectedIndex, inserted)
            }
            copy(
                segments = updatedSegments,
                selectedSegmentId = inserted.segmentId,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun copyNextSegment() {
        val selectedIndex = mutableState.value.segments.indexOfFirst { it.segmentId == mutableState.value.selectedSegmentId }
        if (selectedIndex < 0 || selectedIndex >= mutableState.value.segments.lastIndex) return addSegment()
        val next = mutableState.value.segments[selectedIndex + 1]
        if (next.profileId != mutableState.value.selectedProfileId) return addSegment()
        val inserted = next.copy(
            segmentId = generateSegmentId(),
            sourceType = UserCalibrationSourceType,
            isUserCalibrated = true,
        )
        mutateDraft {
            val updatedSegments = segments.toMutableList().also { list ->
                list.add((selectedIndex + 1).coerceAtMost(list.size), inserted)
            }
            copy(
                segments = updatedSegments,
                selectedSegmentId = inserted.segmentId,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun deleteSelectedSegment() {
        val segment = mutableState.value.selectedSegment ?: return
        if (mutableState.value.selectedProfileSegments.size > 1) {
            mutableState.value = mutableState.value.copy(
                continuityWarning = TimetableEditorImpactWarning(
                    message = "删除这个区间可能破坏站点连续性",
                    segmentId = segment.segmentId,
                ),
                errorMessage = null,
            )
            pendingContinuityAction = TimetableEditorPendingContinuityAction.DeleteSegment(segment.segmentId)
            return
        }
        mutateDraft {
            val remainingSegments = segments.filterNot { it.segmentId == segment.segmentId }
            copy(
                segments = remainingSegments,
                selectedSegmentId = remainingSegments.firstOrNull { it.profileId == selectedProfileId }?.segmentId,
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    fun confirmContinuityWarning() {
        when (val pending = pendingContinuityAction) {
            is TimetableEditorPendingContinuityAction.DeleteSegment -> {
                pendingContinuityAction = null
                mutableState.value = mutableState.value.copy(continuityWarning = null)
                mutateDraft {
                    val remainingSegments = segments.filterNot { it.segmentId == pending.segmentId }
                    copy(
                        segments = remainingSegments,
                        selectedSegmentId = remainingSegments.firstOrNull { it.profileId == selectedProfileId }?.segmentId,
                        isDirty = true,
                        errorMessage = null,
                    )
                }
            }
            is TimetableEditorPendingContinuityAction.ReplaceSegmentEndpoints -> {
                pendingContinuityAction = null
                mutableState.value = mutableState.value.copy(continuityWarning = null)
                mutateDraft {
                    val updatedSegments = segments.map { segment ->
                        if (segment.segmentId == pending.segmentId) {
                            segment.copy(
                                fromStationId = pending.fromStationId,
                                toStationId = pending.toStationId,
                                sourceType = UserCalibrationSourceType,
                                isUserCalibrated = true,
                            )
                        } else {
                            segment
                        }
                    }
                    copy(
                        segments = updatedSegments,
                        isDirty = true,
                        errorMessage = null,
                    )
                }
            }
            null -> Unit
        }
    }

    fun dismissContinuityWarning() {
        pendingContinuityAction = null
        mutableState.value = mutableState.value.copy(continuityWarning = null)
    }

    fun save() {
        val lineId = mutableState.value.selectedLineId ?: return
        viewModelScope.launch(dispatcher) {
            mutableState.value = mutableState.value.copy(isSaving = true, errorMessage = null)
            val normalizedState = mutableState.value.copy(
                profiles = normalizeProfiles(mutableState.value.profiles),
            )
            when (val result = repository.saveTimetableDraft(lineId, normalizedState.toDraft())) {
                is SaveTimetableResult.Success -> {
                    val savedDraft = result.draft
                    mutableState.value = mutableState.value.copy(
                        profiles = savedDraft.profiles.map { it.toUiState() },
                        segments = savedDraft.segments.map { it.toUiState() },
                        selectedProfileId = mutableState.value.selectedProfileId?.takeIf { selected ->
                            savedDraft.profiles.any { it.profileId == selected }
                        } ?: savedDraft.profiles.firstOrNull()?.profileId,
                        selectedSegmentId = mutableState.value.selectedSegmentId?.takeIf { selected ->
                            savedDraft.segments.any { it.segmentId == selected }
                        } ?: savedDraft.segments.firstOrNull()?.segmentId,
                        isDirty = false,
                        isSaving = false,
                        errorMessage = null,
                    )
                }
                is SaveTimetableResult.Failure -> {
                    mutableState.value = mutableState.value.copy(
                        isSaving = false,
                        errorMessage = result.errors.joinToString { it.message },
                    )
                }
            }
        }
    }

    private var pendingContinuityAction: TimetableEditorPendingContinuityAction? = null

    private suspend fun loadInitialState() {
        val lines = repository.getLines()
        val selectedLineId = initialLineId?.takeIf { id -> lines.any { it.lineId == id } }
            ?: lines.firstOrNull()?.lineId
        if (selectedLineId == null) {
            mutableState.value = TimetableEditorUiState(isLoading = false, lines = lines)
            return
        }
        loadLine(selectedLineId, lines)
    }

    private suspend fun loadLine(lineId: String, lines: List<com.subwaybell.core.domain.model.Line> = mutableState.value.lines) {
        val draft = repository.loadTimetableDraft(lineId)
        val normalizedProfiles = normalizeProfiles(draft.profiles.map { it.toUiState() })
        val selectedProfileId = normalizedProfiles.firstOrNull { it.isDefault }?.profileId
            ?: normalizedProfiles.firstOrNull()?.profileId
        mutableState.value = TimetableEditorUiState(
            isLoading = false,
            lines = lines.ifEmpty { repository.getLines() },
            selectedLineId = lineId,
            profiles = normalizedProfiles,
            selectedProfileId = selectedProfileId,
            segments = draft.segments.map { it.toUiState() },
            selectedSegmentId = draft.segments.firstOrNull { it.profileId == selectedProfileId }?.segmentId
                ?: draft.segments.firstOrNull()?.segmentId,
        )
        pendingContinuityAction = null
    }

    private fun selectProfileInternal(profileId: String) {
        if (mutableState.value.profiles.none { it.profileId == profileId }) return
        mutableState.value = mutableState.value.copy(
            selectedProfileId = profileId,
            selectedSegmentId = mutableState.value.segments.firstOrNull { it.profileId == profileId }?.segmentId,
            pendingLineSwitch = null,
            errorMessage = null,
        )
    }

    private fun updateSelectedProfile(block: TimetableEditorProfileUiState.() -> TimetableEditorProfileUiState) {
        val selectedProfileId = mutableState.value.selectedProfileId ?: return
        mutateDraft {
            copy(
                profiles = profiles.map { profile ->
                    if (profile.profileId == selectedProfileId) profile.block() else profile
                },
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    private fun updateSelectedSegment(block: TimetableEditorSegmentUiState.() -> TimetableEditorSegmentUiState) {
        val selectedSegmentId = mutableState.value.selectedSegmentId ?: return
        mutateDraft {
            copy(
                segments = segments.map { segment ->
                    if (segment.segmentId == selectedSegmentId) segment.block() else segment
                },
                isDirty = true,
                errorMessage = null,
            )
        }
    }

    private fun requestSelectedSegmentEndpointChange(
        fromStationId: String = mutableState.value.selectedSegment?.fromStationId.orEmpty(),
        toStationId: String = mutableState.value.selectedSegment?.toStationId.orEmpty(),
    ) {
        val selectedSegment = mutableState.value.selectedSegment ?: return
        if (
            selectedSegment.fromStationId == fromStationId &&
            selectedSegment.toStationId == toStationId
        ) {
            return
        }
        if (mutableState.value.selectedProfileSegments.size > 1) {
            pendingContinuityAction = TimetableEditorPendingContinuityAction.ReplaceSegmentEndpoints(
                segmentId = selectedSegment.segmentId,
                fromStationId = fromStationId,
                toStationId = toStationId,
            )
            mutableState.value = mutableState.value.copy(
                continuityWarning = TimetableEditorImpactWarning(
                    message = "修改这些端点可能破坏站点连续性",
                    segmentId = selectedSegment.segmentId,
                ),
                errorMessage = null,
            )
            return
        }
        updateSelectedSegment {
            copy(
                fromStationId = fromStationId,
                toStationId = toStationId,
                sourceType = UserCalibrationSourceType,
                isUserCalibrated = true,
            )
        }
    }

    private fun mutateDraft(block: TimetableEditorUiState.() -> TimetableEditorUiState) {
        mutableState.value = mutableState.value.block()
    }

    private fun normalizeProfiles(
        profiles: List<TimetableEditorProfileUiState>,
        preferredDefaultProfileId: String? = null,
        avoidProfileId: String? = null,
    ): List<TimetableEditorProfileUiState> {
        if (profiles.isEmpty()) return profiles
        val preferredProfile = preferredDefaultProfileId
            ?.let { preferredId -> profiles.firstOrNull { it.profileId == preferredId && it.profileId != avoidProfileId } }
        val existingDefault = profiles.firstOrNull { it.isDefault && it.profileId != avoidProfileId }
        val fallbackProfile = profiles.firstOrNull { it.profileId != avoidProfileId } ?: profiles.first()
        val defaultProfileId = preferredProfile?.profileId
            ?: existingDefault?.profileId
            ?: fallbackProfile.profileId
        return profiles.map { profile ->
            profile.copy(isDefault = profile.profileId == defaultProfileId)
        }
    }

    private fun generateProfileId(): String = "profile-${UUID.randomUUID()}"

    private fun generateSegmentId(): String = "segment-${UUID.randomUUID()}"

    private companion object {
        const val UserCalibrationSourceType = "userCalibration"
    }
}
