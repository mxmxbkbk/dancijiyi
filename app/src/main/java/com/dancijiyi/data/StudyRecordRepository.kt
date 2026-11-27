package com.dancijiyi.data

import kotlinx.coroutines.flow.Flow

/**
 * 复习记录仓库：筛选到期待复习的单词，并写回复习调度结果。
 */
class StudyRecordRepository(private val studyRecordDao: StudyRecordDao) {

    fun observeDue(now: Long = System.currentTimeMillis()): Flow<List<DueReviewWord>> =
        studyRecordDao.observeDue(now)

    /**
     * 写回复习结果。
     *
     * @return 受影响行数；0 表示复习记录已不存在（单词可能已被删除）。
     */
    suspend fun updateSchedule(
        wordId: Long,
        memoryLevel: Int,
        nextReviewAt: Long,
    ): Int = studyRecordDao.updateSchedule(
        wordId = wordId,
        memoryLevel = memoryLevel,
        nextReviewAt = nextReviewAt,
    )
}