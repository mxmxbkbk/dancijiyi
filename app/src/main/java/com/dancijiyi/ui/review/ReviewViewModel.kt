package com.dancijiyi.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.DueReviewWord
import com.dancijiyi.data.ReviewLogRepository
import com.dancijiyi.data.StudyRecordRepository
import com.dancijiyi.domain.ebbinghaus.EbbinghausUtil
import com.dancijiyi.ui.common.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 复习页 ViewModel。
 *
 * 1. 从 study_record 读取到期候选，用 [EbbinghausUtil] 完成到期过滤，生成顺序固定的会话队列；
 * 2. 用户点【认识】/【不认识】后调用 [EbbinghausUtil] 计算新等级与下次复习时间；
 * 3. 通过 Repository 在协程中写回 study_record，并把自评结果写入 review_log；
 * 4. 队列遍历完成后发出 [ReviewEvent.Finished]。
 */
class ReviewViewModel(
    private val repository: StudyRecordRepository,
    private val reviewLogRepository: ReviewLogRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewUiState())
    val uiState: StateFlow<ReviewUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ReviewEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<ReviewEvent> = _events.asSharedFlow()

    init {
        loadQueue()
    }

    /** 加载本次复习队列。只读操作：不会写回任何复习记录。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun loadQueue() {
        if (_uiState.value.queue.isNotEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val candidates = repository.observeDue().first()
                val queue = buildDueQueue(candidates, System.currentTimeMillis())
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        queue = queue,
                        currentIndex = 0,
                        isAnswerRevealed = false,
                        completedCount = 0,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = throwable.toUserMessage("加载待复习单词失败"),
                    )
                }
            }
        }
    }

    /** 出错页的「重试」/ 完成后的「继续复习」：清空队列并重新加载。 */
    fun restart() {
        _uiState.value = ReviewUiState(isLoading = true)
        loadQueue()
    }

    /** 【看释义】：显示当前卡片的释义，不做任何写入。 */
    fun revealAnswer() {
        _uiState.update { state ->
            if (state.currentCard == null || state.isAnswerRevealed) {
                state
            } else {
                state.copy(isAnswerRevealed = true)
            }
        }
    }

    /**
     * 【认识】/【不认识】。
     *
     * 调用 [EbbinghausUtil] 计算新等级与下次复习时间，在 IO 协程中写回 study_record，
     * 成功后推进到下一张；队列遍历完则发出完成事件。
     */
    fun submitRating(rating: ReviewRating) {
        val state = _uiState.value
        val card = state.currentCard ?: return
        if (state.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            try {
                val result = withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    val (nextLevel, nextReviewAt) = calculateSchedule(
                        memoryLevel = card.memoryLevel,
                        rating = rating,
                        now = now,
                    )
                    val rows = repository.updateSchedule(
                        wordId = card.wordId,
                        memoryLevel = nextLevel,
                        nextReviewAt = nextReviewAt,
                    )
                    if (rows > 0) {
                        // 自评结果同样进入复习日志，供统计与错题本使用。
                        runCatching {
                            reviewLogRepository.record(
                                wordId = card.wordId,
                                correct = rating == ReviewRating.KNOWN,
                                source = "REVIEW",
                            )
                        }
                    }
                    ScheduleResult(nextLevel, nextReviewAt, rows)
                }

                if (result.affectedRows == 0) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = "复习记录已不存在，单词可能已被删除",
                        )
                    }
                    return@launch
                }

                advanceToNextCard(result)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = throwable.toUserMessage("保存复习结果失败"),
                    )
                }
            }
        }
    }

    /** 结束本轮：跳过剩余卡片，不写入任何记录。 */
    suspend fun skipRemaining() {
        val state = _uiState.value
        if (state.queue.isEmpty() || state.isFinished) return
        val completed = state.completedCount
        _uiState.update {
            it.copy(
                currentIndex = it.queue.size,
                isAnswerRevealed = false,
            )
        }
        emitFinished(completed)
    }

    fun consumeError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private suspend fun advanceToNextCard(result: ScheduleResult) {
        val state = _uiState.value
        val updatedQueue = state.queue.toMutableList().apply {
            val index = state.currentIndex
            if (index in indices) {
                this[index] = this[index].copy(
                    memoryLevel = result.memoryLevel,
                    nextReviewAt = result.nextReviewAt,
                )
            }
        }
        val nextIndex = state.currentIndex + 1
        val completed = state.completedCount + 1

        _uiState.update {
            it.copy(
                queue = updatedQueue,
                currentIndex = nextIndex,
                isAnswerRevealed = false,
                completedCount = completed,
                isSaving = false,
            )
        }

        if (nextIndex >= updatedQueue.size) {
            emitFinished(completed)
        }
    }

    private suspend fun emitFinished(completedCount: Int) {
        _events.emit(ReviewEvent.Finished(completedCount))
    }

    private data class ScheduleResult(
        val memoryLevel: Int,
        val nextReviewAt: Long,
        val affectedRows: Int,
    )

    companion object {
        /**
         * 用 [EbbinghausUtil] 过滤到期候选：满级或非法等级不再复习，
         * 其余按下次复习时间与当前时间比较，并按时间升序生成队列。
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

        /**
         * 按评分计算新等级与下次复习时间：
         * 认识 → 等级 +1；不认识 → 重置为 0；满级不再安排复习（返回当前时间）。
         * [ReviewRating.FUZZY] 暂与「不认识」一致，后续接入模糊调度。
         */
        fun calculateSchedule(
            memoryLevel: Int,
            rating: ReviewRating,
            now: Long,
        ): Pair<Int, Long> {
            val nextLevel = when (rating) {
                ReviewRating.KNOWN -> EbbinghausUtil.onReviewCorrect(memoryLevel)
                ReviewRating.UNKNOWN, ReviewRating.FUZZY -> EbbinghausUtil.onReviewWrong()
            }
            val nextReviewAt = EbbinghausUtil.calculateNextReviewTime(nextLevel, now) ?: now
            return nextLevel to nextReviewAt
        }

        private fun isDue(memoryLevel: Int, nextReviewAt: Long, now: Long): Boolean {
            if (memoryLevel !in EbbinghausUtil.MIN_LEVEL..EbbinghausUtil.MAX_LEVEL) {
                return false
            }
            if (EbbinghausUtil.isMastered(memoryLevel)) return false
            return nextReviewAt <= now
        }
    }
}
