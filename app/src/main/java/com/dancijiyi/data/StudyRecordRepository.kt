package com.dancijiyi.data

import kotlinx.coroutines.flow.Flow

/**
 * 复习记录仓库：按下次复习时间筛选到期待复习的单词。
 */
class StudyRecordRepository(private val studyRecordDao: StudyRecordDao) {

    fun observeDue(now: Long = System.currentTimeMillis()): Flow<List<DueReviewWord>> =
        studyRecordDao.observeDue(now)
}