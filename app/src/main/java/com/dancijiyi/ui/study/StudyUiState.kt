package com.dancijiyi.ui.study

import com.dancijiyi.data.DueReviewWord

/**
 * 新词学习队列中的卡片数据。
 */
data class NewWordCard(
    val wordId: Long,
    val word: String,
    val meaning: String,
)

data class StudyUiState(
    val isLoading: Boolean = true,
    /** 本次学习会话的队列，顺序固定（按添加时间升序）。 */
    val queue: List<NewWordCard> = emptyList(),
    val currentIndex: Int = 0,
    /** 当前卡片是否已显示释义。 */
    val isAnswerRevealed: Boolean = false,
    /** 完成会话时正在把新词写入复习计划。 */
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
) {
    /** 今日剩余新词数量（队列长度）。 */
    val remainingCount: Int
        get() = (queue.size - currentIndex).coerceAtLeast(0)

    val currentCard: NewWordCard?
        get() = queue.getOrNull(currentIndex)

    /** 队列是否已全部遍历。 */
    val isFinished: Boolean
        get() = queue.isNotEmpty() && currentIndex >= queue.size

    /** 无新词可学。 */
    val isEmpty: Boolean
        get() = !isLoading && queue.isEmpty()

    val progressText: String
        get() = "${(currentIndex + 1).coerceAtMost(queue.size)} / ${queue.size}"
}
