package com.dancijiyi.ui.mistake

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.MistakeWord
import com.dancijiyi.data.ReviewLogRepository
import com.dancijiyi.ui.common.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 错题本页面状态。 */
data class MistakeUiState(
    val isLoading: Boolean = true,
    val mistakes: List<MistakeWord> = emptyList(),
    val errorMessage: String? = null,
) {
    /** 加载完成后没有任何错题。 */
    val isEmpty: Boolean get() = !isLoading && mistakes.isEmpty()

    /** 所有单词累计答错次数。 */
    val totalWrongCount: Int get() = mistakes.sumOf { it.wrongCount }
}

/**
 * 错题本 ViewModel：订阅 `review_log.correct = 0` 的聚合结果。
 *
 * 使用 Flow 订阅，测验/复习再次答错或从测验页返回时列表会自动刷新。
 */
class MistakeViewModel(
    private val repository: ReviewLogRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MistakeUiState())
    val uiState: StateFlow<MistakeUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadMistakes()
    }

    /** 开始/重试订阅错题列表。 */
    fun loadMistakes() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repository.observeMistakes().collect { mistakes ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            mistakes = mistakes,
                            errorMessage = null,
                        )
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = throwable.toUserMessage("加载错题失败"),
                    )
                }
            }
        }
    }

    fun consumeError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}