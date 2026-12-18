package com.dancijiyi.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.ReviewLogRepository
import com.dancijiyi.data.StudyRecordRepository
import com.dancijiyi.data.StudyStats
import com.dancijiyi.data.WordRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class StatsUiState(
    val isLoading: Boolean = true,
    val totalWords: Int = 0,
    val masteredWords: Int = 0,
    val dueWords: Int = 0,
    val stats: StudyStats? = null,
    val message: String? = null,
)

/** 学习统计：词量、掌握度、复习日志聚合（连续打卡与近 7 天复习量）。 */
class StatsViewModel(
    private val wordRepository: WordRepository,
    private val studyRecordRepository: StudyRecordRepository,
    private val reviewLogRepository: ReviewLogRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _uiState.value = StatsUiState(isLoading = true)
            runCatching {
                val totalWords = wordRepository.count()
                val masteredWords = wordRepository.countMastered()
                val due = studyRecordRepository.countDue()
                val stats = reviewLogRepository.stats(days = 7)
                StatsUiState(
                    isLoading = false,
                    totalWords = totalWords,
                    masteredWords = masteredWords,
                    dueWords = due,
                    stats = stats,
                )
            }.fold(
                onSuccess = { _uiState.value = it },
                onFailure = { error ->
                    _uiState.value = StatsUiState(
                        isLoading = false,
                        message = error.message ?: "统计加载失败",
                    )
                },
            )
        }
    }
}
