package com.dancijiyi.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyRecordDao {

    /**
     * 待复习队列：study_record.nextReviewAt <= now，且单词未掌握。
     * ViewModel 还会用 EbbinghausUtil 做一次最终到期过滤。
     */
    @Query(
        """
        SELECT w.id AS id,
               w.word AS word,
               w.meaning AS meaning,
               s.memoryLevel AS memoryLevel,
               s.nextReviewAt AS nextReviewAt
        FROM study_record s
        INNER JOIN words w ON w.id = s.wordId
        WHERE s.nextReviewAt <= :now AND w.mastered = 0
        ORDER BY s.nextReviewAt ASC, w.id ASC
        """,
    )
    fun observeDue(now: Long): Flow<List<DueReviewWord>>

    /** 单个单词当前复习等级；没有记录时返回 null（按 0 处理）。 */
    @Query("SELECT memoryLevel FROM study_record WHERE wordId = :wordId LIMIT 1")
    suspend fun levelOf(wordId: Long): Int?

    /** 更新单词的复习等级与下次复习时间。 */
    @Query(
        """
        UPDATE study_record
        SET memoryLevel = :memoryLevel, nextReviewAt = :nextReviewAt
        WHERE wordId = :wordId
        """,
    )
    suspend fun updateSchedule(wordId: Long, memoryLevel: Int, nextReviewAt: Long): Int

    /** 同步 words.reviewAt 与记忆阶段，保证列表/详情与复习队列一致。 */
    @Query(
        """
        UPDATE words
        SET reviewAt = :nextReviewAt,
            memoryStage = :memoryStage
        WHERE id = :wordId
        """,
    )
    suspend fun syncWordSchedule(wordId: Long, nextReviewAt: Long, memoryStage: Int): Int

    /**
     * 一次复习的写回：study_record 保存等级与时间，words 同步复习时间与记忆阶段。
     * 两个动作放在同一事务内，避免列表页/详情页与复习队列数据不一致。
     */
    @Transaction
    suspend fun applyReview(
        wordId: Long,
        memoryLevel: Int,
        nextReviewAt: Long,
        memoryStage: Int,
    ): Int {
        val rows = updateSchedule(wordId, memoryLevel, nextReviewAt)
        if (rows > 0) {
            syncWordSchedule(wordId, nextReviewAt, memoryStage)
        }
        return rows
    }

    /**
     * 批量写回：所有单词在同一个事务内更新，减少多次提交与磁盘同步。
     *
     * 单个单词记录不存在时跳过该单词，不影响其余单词。
     *
     * @return 实际更新的 `study_record` 行数。
     */
    @Transaction
    suspend fun applySchedules(updates: List<StudyScheduleUpdate>): Int {
        var affected = 0
        updates.forEach { update ->
            val rows = updateSchedule(
                wordId = update.wordId,
                memoryLevel = update.memoryLevel,
                nextReviewAt = update.nextReviewAt,
            )
            if (rows > 0) {
                syncWordSchedule(
                    wordId = update.wordId,
                    nextReviewAt = update.nextReviewAt,
                    memoryStage = update.memoryStage,
                )
            }
            affected += rows
        }
        return affected
    }

    /** 已到期且仍需复习的单词数量（供提醒任务使用）。 */
    @Query(
        """
        SELECT COUNT(*)
        FROM study_record s
        INNER JOIN words w ON w.id = s.wordId
        WHERE s.nextReviewAt <= :now AND w.mastered = 0 AND s.memoryLevel < :maxLevel
        """,
    )
    suspend fun countDue(now: Long, maxLevel: Int): Int

    /** 最近一个待复习时间；没有待复习单词时返回 null。 */
    @Query(
        """
        SELECT MIN(s.nextReviewAt)
        FROM study_record s
        INNER JOIN words w ON w.id = s.wordId
        WHERE w.mastered = 0 AND s.memoryLevel < :maxLevel
        """,
    )
    suspend fun earliestDueAt(maxLevel: Int): Long?
}
