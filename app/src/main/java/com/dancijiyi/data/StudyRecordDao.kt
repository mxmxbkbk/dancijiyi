package com.dancijiyi.data

import androidx.room.Dao
import androidx.room.Query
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

    /** 更新单词的复习等级与下次复习时间。 */
    @Query(
        """
        UPDATE study_record
        SET memoryLevel = :memoryLevel, nextReviewAt = :nextReviewAt
        WHERE wordId = :wordId
        """,
    )
    suspend fun updateSchedule(wordId: Long, memoryLevel: Int, nextReviewAt: Long): Int
}