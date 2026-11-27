package com.dancijiyi.data

/**
 * 待复习单词投影：单词内容 + 当前复习等级 + 下次复习时间。
 */
data class DueReviewWord(
    val id: Long,
    val word: String,
    val meaning: String,
    val memoryLevel: Int,
    val nextReviewAt: Long,
)
