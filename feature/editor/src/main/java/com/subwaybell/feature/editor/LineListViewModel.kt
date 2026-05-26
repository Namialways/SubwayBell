package com.subwaybell.feature.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subwaybell.core.data.repository.SaveLineResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class LineListViewModel @Inject constructor(
    private val repository: LineEditorRepository,
) : ViewModel() {
    private val dispatcher = Dispatchers.Main.immediate
    private val mutableState = MutableStateFlow(LineListUiState())
    private var pendingDeleteLineId: String? = null
    val state: StateFlow<LineListUiState> = mutableState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch(dispatcher) {
            loadLines(clearConfirmation = true)
        }
    }

    private suspend fun loadLines(clearConfirmation: Boolean) {
        val previous = mutableState.value
        mutableState.value = previous.copy(
            isLoading = true,
            errorMessage = null,
            confirmation = if (clearConfirmation) null else previous.confirmation,
        )
        runCatching { repository.getLines() }
            .onSuccess { lines ->
                val current = mutableState.value
                mutableState.value = current.copy(
                    isLoading = false,
                    lines = lines,
                    selectedLineId = current.selectedLineId?.takeIf { selected ->
                        lines.any { it.lineId == selected }
                    } ?: lines.firstOrNull()?.lineId,
                    errorMessage = null,
                    confirmation = if (clearConfirmation) null else current.confirmation,
                )
            }
            .onFailure { throwable ->
                val current = mutableState.value
                mutableState.value = current.copy(
                    isLoading = false,
                    errorMessage = throwable.message ?: "Failed to load lines",
                )
            }
    }

    fun deleteLine(lineId: String) {
        viewModelScope.launch(dispatcher) {
            when (val result = repository.deleteLine(lineId, confirmDeletion = false)) {
                is SaveLineResult.Success -> {
                    pendingDeleteLineId = null
                    loadLines(clearConfirmation = true)
                }
                is SaveLineResult.RequiresConfirmation -> {
                    pendingDeleteLineId = lineId
                    mutableState.value = mutableState.value.copy(
                        confirmation = LineEditorConfirmation(
                            action = LineEditorAction.Delete,
                            impact = result.impact,
                        ),
                        errorMessage = null,
                    )
                }
                is SaveLineResult.Failure -> {
                    mutableState.value = mutableState.value.copy(
                        errorMessage = result.errors.joinToString(),
                    )
                }
            }
        }
    }

    fun confirmPendingAction() {
        val lineId = pendingDeleteLineId ?: return
        viewModelScope.launch(dispatcher) {
            when (val result = repository.deleteLine(lineId, confirmDeletion = true)) {
                is SaveLineResult.Success -> {
                    pendingDeleteLineId = null
                    loadLines(clearConfirmation = true)
                }
                is SaveLineResult.RequiresConfirmation -> {
                    mutableState.value = mutableState.value.copy(
                        confirmation = LineEditorConfirmation(LineEditorAction.Delete, result.impact),
                        errorMessage = null,
                    )
                }
                is SaveLineResult.Failure -> {
                    mutableState.value = mutableState.value.copy(
                        errorMessage = result.errors.joinToString(),
                    )
                }
            }
        }
    }

    fun dismissConfirmation() {
        pendingDeleteLineId = null
        mutableState.value = mutableState.value.copy(confirmation = null)
    }

    fun selectLine(lineId: String) {
        mutableState.value = mutableState.value.copy(
            selectedLineId = lineId.takeIf { selected ->
                mutableState.value.lines.any { it.lineId == selected }
            },
        )
    }
}
