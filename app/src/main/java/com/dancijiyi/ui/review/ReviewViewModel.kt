package com.dancijiyi.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.DueReviewWord
import com.dancijiyi.data.StudyRecordRepository
import com.dancijiyi.domain.ebbinghaus.EbbinghausUtil
import com.dancijiyi.ui.common.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 复习页 ViewModel：从 study_record 读取候选队列，
 * 再用 [EbbinghausUtil] 完成最终的到期筛选。
 *
 * 当前阶段只展示待复习总数与单词卡片，不做对错判断、不更新记忆等级。
 */
class ReviewViewModel(
    private val repository: StudyRecordRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    init {
        startReview()
    }

    fun startReview() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.observeDue()
                .catch { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = throwable.toUserMessage("加载待复习单词失败"),
                        )
                    }
                }
                .collect { candidates ->
                    val cards = buildDueQueue(candidates, System.currentTimeMillis())
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            dueWords = cards,
                        )
                    }
                }
        }
    }

    fun consumeError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        /**
         * 调用 [EbbinghausUtil] 判断候选单词是否已到期：
         * 满级单词不再复习；其余按下次复习时间与当前时间比较。
         */
        fun buildDueQueue(
            candidates: List<DueReviewWord>,
            now: Long,
        ): List<ReviewCard> = candidates
            .asSequence()
            .map { candidate ->
                ReviewCard(
                    wordId = candidate.id,
                    word = candidate.word,
                    meaning = candidate.meaning,
                    memoryLevel = candidate.memoryLevel,
                    nextReviewAt = candidate.nextReviewAt,
                    isDue = isDue(candidate.memoryLevel, candidate.nextReviewAt, now),
                )
            }
            .filter { it.isDue }
            .sortedBy { it.nextReviewAt }
            .toList()

        private fun isDue(memoryLevel: Int, nextReviewAt: Long, now: Long): Boolean {
            if (memoryLevel !in EbbinghausUtil.MIN_LEVEL..EbbinghausUtil.MAX_LEVEL) {
                return false
            }
            if (EbbinghausUtil.isMastered(memoryLevel)) return false
            return nextReviewAt <= now
        }
    }
}