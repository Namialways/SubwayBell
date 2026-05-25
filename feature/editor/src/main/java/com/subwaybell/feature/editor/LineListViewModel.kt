package com.subwaybell.feature.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    val state: StateFlow<LineListUiState> = mutableState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch(dispatcher) {
            mutableState.value = mutableState.value.copy(isLoading = true, errorMessage = null)
            runCatching { repository.getLines() }
                .onSuccess { lines ->
                    mutableState.value = mutableState.value.copy(
                        isLoading = false,
                        lines = lines,
                        selectedLineId = mutableState.value.selectedLineId?.takeIf { selected ->
                            lines.any { it.lineId == selected }
                        } ?: lines.firstOrNull()?.lineId,
                        errorMessage = null,
                    )
                }
                .onFailure { throwable ->
                    mutableState.value = mutableState.value.copy(
                        isLoading = false,
                        errorMessage = throwable.message ?: "Failed to load lines",
                    )
                }
        }
    }

    fun deleteLine(lineId: String) {
        viewModelScope.launch(dispatcher) {
            when (val result = repository.deleteLine(lineId)) {
                is com.subwaybell.core.data.repository.SaveLineResult.Success,
                is com.subwaybell.core.data.repository.SaveLineResult.RequiresConfirmation -> refresh()
                is com.subwaybell.core.data.repository.SaveLineResult.Failure -> {
                    mutableState.value = mutableState.value.copy(
                        errorMessage = result.errors.joinToString(),
                    )
                }
            }
        }
    }

    fun selectLine(lineId: String) {
        mutableState.value = mutableState.value.copy(
            selectedLineId = lineId.takeIf { selected ->
                mutableState.value.lines.any { it.lineId == selected }
            },
        )
    }
}
