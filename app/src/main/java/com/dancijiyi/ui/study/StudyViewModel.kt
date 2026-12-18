package com.dancijiyi.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.DueReviewWord
import com.dancijiyi.data.NewWordRepository
import com.dancijiyi.data.StudyRecordRepository
import com.dancijiyi.domain.ebbinghaus.EbbinghausUtil
import com.dancijiyi.ui.common.toUserMessage
import kotlinx.coroutines.Dispatchers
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

/** 新词学习页的一次性事件。 */
sealed interface StudyEvent {
    /** 本轮新词已全部浏览完并写入复习计划，携带数量。 */
    data class Finished(val count: Int) : StudyEvent
}

/** 一条新词写回计划。 */
data class NewWordSchedule(
    val wordId: Long,
    val memoryLevel: Int,
    val nextReviewAt: Long,
)

/**
 * 新词学习页 ViewModel：查询还没有学习记录（复习等级为 0）的单词并管理队列。
 *
 * 浏览队列不写库；在最后一张点击【完成本轮】时，把本次会话的全部新词
 * 写成等级 1、30 分钟后复习，让它们进入复习计划。
 */
class StudyViewModel(
    private val repository: NewWordRepository,
    private val studyRecordRepository: StudyRecordRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudyUiState())
    val uiState: StateFlow<StudyUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<StudyEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<StudyEvent> = _events.asSharedFlow()

    init {
        loadNewWords()
    }

    /** 加载新词队列。只读操作，不写任何复习记录。 */
    fun loadNewWords() {
        if (_uiState.value.queue.isNotEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val candidates = repository.observeNewWords().first()
                val queue = buildNewWordQueue(candidates)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        queue = queue,
                        currentIndex = 0,
                        isAnswerRevealed = false,
                    )
                }
            } catch (throwable: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = throwable.toUserMessage("加载新词失败"),
                    )
                }
            }
        }
    }

    /** 【看释义】：显示当前卡片释义，不做任何写入。 */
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
     * 队列内前进到下一张。
     *
     * 最后一张之后先把队列里每个单词写入复习计划（等级 1，30 分钟后复习），
     * 写回成功再发出 [StudyEvent.Finished]；失败则停留在最后一张并提示重试。
     */
    fun nextCard() {
        val state = _uiState.value
        if (state.currentCard == null || state.isSaving) return

        val nextIndex = state.currentIndex + 1
        if (nextIndex < state.queue.size) {
            _uiState.update {
                it.copy(
                    currentIndex = nextIndex,
                    isAnswerRevealed = false,
                )
            }
            return
        }

        finishSession(state)
    }

    private fun finishSession(state: StudyUiState) {
        // 同步置位，避免最后一张被连点时重复写回。
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val schedules = withContext(Dispatchers.IO) {
                    val plans = buildNewWordSchedule(
                        wordIds = state.queue.map { it.wordId },
                        now = now(),
                    )
                    plans.forEach { plan ->
                        studyRecordRepository.updateSchedule(
                            wordId = plan.wordId,
                            memoryLevel = plan.memoryLevel,
                            nextReviewAt = plan.nextReviewAt,
                        )
                    }
                    plans
                }

                _uiState.update {
                    it.copy(
                        isSaving = false,
                        currentIndex = it.queue.size,
                        isAnswerRevealed = false,
                    )
                }
                _events.emit(StudyEvent.Finished(schedules.size))
            } catch (throwable: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = throwable.toUserMessage("加入复习计划失败"),
                    )
                }
            }
        }
    }

    fun consumeError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        /** 过滤异常等级，生成按添加时间升序的新词队列。 */
        fun buildNewWordQueue(candidates: List<DueReviewWord>): List<NewWordCard> =
            candidates
                .asSequence()
                .filter { it.memoryLevel == NEW_WORD_LEVEL }
                .map { candidate ->
                    NewWordCard(
                        wordId = candidate.id,
                        word = candidate.word,
                        meaning = candidate.meaning,
                    )
                }
                .toList()

        /**
         * 会话结束时每个新词的写回计划：等级 1，下次复习时间为 now + 30 分钟。
         *
         * 抽成纯函数便于单测，也保证整轮会话共用一个基准时间。
         */
        fun buildNewWordSchedule(wordIds: List<Long>, now: Long): List<NewWordSchedule> {
            val nextReviewAt = requireNotNull(
                EbbinghausUtil.calculateNextReviewTime(LEARNED_LEVEL, now),
            ) { "level $LEARNED_LEVEL should always be schedulable" }
            return wordIds.map { wordId ->
                NewWordSchedule(
                    wordId = wordId,
                    memoryLevel = LEARNED_LEVEL,
                    nextReviewAt = nextReviewAt,
                )
            }
        }

        /** 复习等级 0 表示刚添加、尚未学习。 */
        const val NEW_WORD_LEVEL = 0

        /** 完成新词学习后的等级。 */
        const val LEARNED_LEVEL = 1
    }
}
