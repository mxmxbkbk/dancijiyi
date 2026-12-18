package com.dancijiyi.data

import com.dancijiyi.domain.ebbinghaus.EbbinghausUtil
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
     * 同时更新 study_record 与 words.reviewAt/memoryStage，
     * 保证列表统计、详情页记忆阶段与复习队列一致。
     *
     * @return 受影响行数；0 表示复习记录已不存在（单词可能已被删除）。
     */
    suspend fun updateSchedule(
        wordId: Long,
        memoryLevel: Int,
        nextReviewAt: Long,
    ): Int = studyRecordDao.applyReview(
        wordId = wordId,
        memoryLevel = memoryLevel,
        nextReviewAt = nextReviewAt,
        memoryStage = EbbinghausUtil.memoryStageFor(memoryLevel),
    )

    /**
     * 批量写回复习计划：在一个事务内更新全部单词。
     *
     * 用于新词学习结束时整轮写回，避免每个单词单独提交事务。
     *
     * @return 实际更新的 `study_record` 行数。
     */
    suspend fun updateSchedules(schedules: List<StudySchedule>): Int =
        studyRecordDao.applySchedules(
            schedules.map { schedule ->
                StudyScheduleUpdate(
                    wordId = schedule.wordId,
                    memoryLevel = schedule.memoryLevel,
                    nextReviewAt = schedule.nextReviewAt,
                    memoryStage = EbbinghausUtil.memoryStageFor(schedule.memoryLevel),
                )
            },
        )

    /** 当前已到期的待复习数量。 */
    suspend fun countDue(now: Long = System.currentTimeMillis()): Int =
        studyRecordDao.countDue(now, EbbinghausUtil.MAX_LEVEL)

    /** 最近一个待复习时间，用于安排一次性提醒。 */
    suspend fun earliestDueAt(): Long? =
        studyRecordDao.earliestDueAt(EbbinghausUtil.MAX_LEVEL)

    /** 单词当前复习等级；没有记录按 0（新词）处理。 */
    suspend fun levelOf(wordId: Long): Int = studyRecordDao.levelOf(wordId) ?: 0
}
