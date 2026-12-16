package com.dancijiyi.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.DueReviewWord
import com.dancijiyi.data.NewWordRepository
import com.dancijiyi.ui.common.toUserMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 新词学习页的一次性事件。 */
sealed interface StudyEvent {
    /** 本轮新词已全部浏览完，携带数量。 */
    data class Finished(val count: Int) : StudyEvent
}

/**
 * 新词学习页 ViewModel：查询还没有学习记录（复习等级为 0）的单词并管理队列。
 *
 * 本期只做加载与展示，不更新记忆等级。
 */
class StudyViewModel(
    private val repository: NewWordRepository,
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

    /** 队列内前进到下一张；最后一张之后发出完成事件。 */
    fun nextCard() {
        val state = _uiState.value
        if (state.currentCard == null) return

        val nextIndex = state.currentIndex + 1
        _uiState.update {
            it.copy(
                currentIndex = nextIndex,
                isAnswerRevealed = false,
            )
        }

        if (nextIndex >= state.queue.size) {
            _events.tryEmit(StudyEvent.Finished(state.queue.size))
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

        /** 复习等级 0 表示刚添加、尚未学习。 */
        const val NEW_WORD_LEVEL = 0
    }
}