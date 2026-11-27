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

data class ReviewUiState(
    val isLoading: Boolean = true,
    val dueWords: List<ReviewCard> = emptyList(),
    val errorMessage: String? = null,
) {
    /** 顶部展示的今日待复习数量。 */
    val dueCount: Int
        get() = dueWords.size
}