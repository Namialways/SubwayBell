package com.subwaybell.feature.editor

import com.subwaybell.core.data.repository.TimetableEditorDraft
import com.subwaybell.core.data.repository.TimetableProfileDraft
import com.subwaybell.core.data.repository.TimetableRuleType
import com.subwaybell.core.data.repository.TimetableSegmentDraft
import com.subwaybell.core.domain.model.Line
import com.subwaybell.core.domain.model.Station

object TimetableEditorRouteArgs {
    const val LineId = "lineId"
}

data class TimetableEditorProfileUiState(
    val profileId: String,
    val name: String,
    val ruleType: TimetableRuleType,
    val isDefault: Boolean = false,
)

data class TimetableEditorSegmentUiState(
    val segmentId: String,
    val lineId: String,
    val profileId: String,
    val fromStationId: String,
    val toStationId: String,
    val direction: String,
    val durationSeconds: Int,
    val sourceType: String = "unknown",
    val isUserCalibrated: Boolean = false,
)

data class TimetableEditorPendingLineSwitch(
    val lineId: String,
)

data class TimetableEditorPendingProfileSwitch(
    val profileId: String,
)

sealed interface TimetableEditorPendingContinuityAction {
    data class DeleteSegment(val segmentId: String) : TimetableEditorPendingContinuityAction
    data class ReplaceSegmentEndpoints(
        val segmentId: String,
        val fromStationId: String,
        val toStationId: String,
    ) : TimetableEditorPendingContinuityAction
}

data class TimetableEditorImpactWarning(
    val message: String,
    val segmentId: String? = null,
)

data class TimetableEditorUiState(
    val isLoading: Boolean = true,
    val lines: List<Line> = emptyList(),
    val selectedLineId: String? = null,
    val profiles: List<TimetableEditorProfileUiState> = emptyList(),
    val selectedProfileId: String? = null,
    val segments: List<TimetableEditorSegmentUiState> = emptyList(),
    val selectedSegmentId: String? = null,
    val stationSearchQuery: String = "",
    val stationSearchResults: List<Station> = emptyList(),
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val pendingLineSwitch: TimetableEditorPendingLineSwitch? = null,
    val pendingProfileSwitch: TimetableEditorPendingProfileSwitch? = null,
    val continuityWarning: TimetableEditorImpactWarning? = null,
) {
    val selectedLine: Line?
        get() = selectedLineId?.let { lineId -> lines.firstOrNull { it.lineId == lineId } }

    val selectedProfile: TimetableEditorProfileUiState?
        get() = selectedProfileId?.let { profileId -> profiles.firstOrNull { it.profileId == profileId } }

    val selectedSegment: TimetableEditorSegmentUiState?
        get() = selectedSegmentId?.let { segmentId -> segments.firstOrNull { it.segmentId == segmentId } }

    val selectedProfileSegments: List<TimetableEditorSegmentUiState>
        get() = segments.filter { it.profileId == selectedProfileId }

    val selectedProfileIndex: Int
        get() = profiles.indexOfFirst { it.profileId == selectedProfileId }

    fun stationName(stationId: String): String =
        selectedLine?.stations
            ?.firstOrNull { station -> station.stationId == stationId }
            ?.name
            ?.takeIf { it.isNotBlank() }
            ?: "未知站点"

    fun stationSummary(stationId: String): String =
        selectedLine?.stations
            ?.firstOrNull { station -> station.stationId == stationId }
            ?.userVisibleSummary()
            ?: "未匹配到当前线路站点"
}

data class TimetableEditorCallbacks(
    val onBack: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onRequestLineChange: (String) -> Unit = {},
    val onConfirmLineSwitch: () -> Unit = {},
    val onDismissLineSwitch: () -> Unit = {},
    val onRequestProfileChange: (String) -> Unit = {},
    val onConfirmProfileSwitch: () -> Unit = {},
    val onDismissProfileSwitch: () -> Unit = {},
    val onUpdateSelectedProfileName: (String) -> Unit = {},
    val onUpdateSelectedProfileRuleType: (TimetableRuleType) -> Unit = {},
    val onToggleSelectedProfileDefault: (Boolean) -> Unit = {},
    val onAddProfile: () -> Unit = {},
    val onCopySelectedProfile: () -> Unit = {},
    val onDeleteSelectedProfile: () -> Unit = {},
    val onSelectSegment: (String) -> Unit = {},
    val onUpdateSelectedSegmentFromStationId: (String) -> Unit = {},
    val onUpdateSelectedSegmentToStationId: (String) -> Unit = {},
    val onUpdateSelectedSegmentDurationSeconds: (String) -> Unit = {},
    val onUpdateStationSearchQuery: (String) -> Unit = {},
    val onJumpToSearchResult: (String) -> Unit = {},
    val onSetSearchResultAsFrom: (String) -> Unit = {},
    val onSetSearchResultAsTo: (String) -> Unit = {},
    val onAddSegment: () -> Unit = {},
    val onInsertSegmentBefore: () -> Unit = {},
    val onInsertSegmentAfter: () -> Unit = {},
    val onCopyPreviousSegment: () -> Unit = {},
    val onCopyNextSegment: () -> Unit = {},
    val onDeleteSelectedSegment: () -> Unit = {},
    val onConfirmContinuityWarning: () -> Unit = {},
    val onDismissContinuityWarning: () -> Unit = {},
)

fun TimetableProfileDraft.toUiState(): TimetableEditorProfileUiState =
    TimetableEditorProfileUiState(
        profileId = profileId,
        name = name,
        ruleType = ruleType,
        isDefault = isDefault,
    )

fun TimetableSegmentDraft.toUiState(): TimetableEditorSegmentUiState =
    TimetableEditorSegmentUiState(
        segmentId = segmentId,
        lineId = lineId,
        profileId = profileId,
        fromStationId = fromStationId,
        toStationId = toStationId,
        direction = direction,
        durationSeconds = durationSeconds,
        sourceType = sourceType,
        isUserCalibrated = isUserCalibrated,
    )

fun TimetableEditorProfileUiState.toDraft(): TimetableProfileDraft =
    TimetableProfileDraft(
        profileId = profileId,
        name = name.trim(),
        ruleType = ruleType,
        isDefault = isDefault,
    )

fun TimetableEditorSegmentUiState.toDraft(): TimetableSegmentDraft =
    TimetableSegmentDraft(
        segmentId = segmentId,
        lineId = lineId,
        profileId = profileId,
        fromStationId = fromStationId.trim(),
        toStationId = toStationId.trim(),
        direction = direction.lowercase(),
        durationSeconds = durationSeconds,
        sourceType = sourceType,
        isUserCalibrated = isUserCalibrated,
    )

fun TimetableEditorUiState.toDraft(): TimetableEditorDraft =
    TimetableEditorDraft(
        profiles = profiles.map { it.toDraft() },
        segments = segments.map { it.toDraft() },
    )

fun TimetableEditorSegmentUiState.stationPairLabel(state: TimetableEditorUiState): String =
    "${state.stationName(fromStationId)} -> ${state.stationName(toStationId)}"

fun TimetableRuleType.userVisibleLabel(): String =
    when (semantic) {
        TimetableRuleType.Semantic.Weekday -> "工作日"
        TimetableRuleType.Semantic.Weekend -> "周末"
        TimetableRuleType.Semantic.Holiday -> "节假日"
        TimetableRuleType.Semantic.Special -> "特殊日"
        TimetableRuleType.Semantic.Unknown -> "未知日历"
    }

fun String.toSegmentSourceLabel(): String =
    when (this) {
        "timeDelta" -> "官方推导"
        "distanceEstimate" -> "站间距估算"
        "manualFallback" -> "兜底估算"
        "userCalibration" -> "用户校准"
        else -> "未知来源"
    }
