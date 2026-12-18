package com.dancijiyi.data

/**
 * 错题本条目：一个答错过的单词，以及错误次数与最近一次答错时间。
 *
 * 由 `review_log.correct = 0` 的记录关联 `words` 聚合得到。
 */
data class MistakeWord(
    val wordId: Long,
    val word: String,
    val meaning: String,
    val wrongCount: Int,
    val lastWrongAt: Long,
)
