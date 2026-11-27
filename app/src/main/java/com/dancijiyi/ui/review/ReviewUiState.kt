package com.dancijiyi.ui.review

import com.dancijiyi.data.DueReviewWord

/**
 * 复习队列中展示用的单词卡片数据。
 */
data class ReviewCard(
    val wordId: Long,
    val word: String,
    val meaning: String,
    val memoryLevel: Int,
    val nextReviewAt: Long,
    /** 是否已到复习时间（由 EbbinghausUtil 判定）。 */
    val isDue: Boolean,
)

/** 自评结果见 [ReviewRating]。 */
data class ReviewUiState(
    val isLoading: Boolean = true,
    /** 本次会话的复习队列，顺序固定。 */
    val queue: List<ReviewCard> = emptyList(),
    /** 当前卡片在队列中的下标。 */
    val currentIndex: Int = 0,
    /** 当前卡片是否已显示释义。 */
    val isAnswerRevealed: Boolean = false,
    /** 本次会话已完成的卡片数量。 */
    val completedCount: Int = 0,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
) {
    /** 今日待复习总数（本次会话队列长度）。 */
    val dueCount: Int
        get() = queue.size

    val currentCard: ReviewCard?
        get() = queue.getOrNull(currentIndex)

    /** 队列是否已全部遍历。 */
    val isFinished: Boolean
        get() = queue.isNotEmpty() && currentIndex >= queue.size

    /** 进度百分比，用于进度条。 */
    val progressPercent: Int
        get() = if (queue.isEmpty()) 0 else completedCount * 100 / queue.size
}

sealed interface ReviewEvent {
    /** 全部卡片复习完成，携带完成数量。 */
    data class Finished(val completedCount: Int) : ReviewEvent

    data class Error(val message: String) : ReviewEvent
}