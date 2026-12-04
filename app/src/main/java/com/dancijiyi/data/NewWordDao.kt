package com.dancijiyi.data

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * 新词（尚未开始学习）查询。
 *
 * 单词插入时会由触发器自动创建 `study_record`，因此「没有学习记录」在本项目里
 * 等价于「复习等级仍为 0，从未复习过」。同时排除已掌握单词。
 */
@Dao
interface NewWordDao {

    @Query(
        """
        SELECT w.id AS id,
               w.word AS word,
               w.meaning AS meaning,
               s.memoryLevel AS memoryLevel,
               s.nextReviewAt AS nextReviewAt
        FROM words w
        INNER JOIN study_record s ON s.wordId = w.id
        WHERE s.memoryLevel = 0 AND w.mastered = 0
        ORDER BY w.addedAt ASC, w.id ASC
        """,
    )
    fun observeNewWords(): Flow<List<DueReviewWord>>

    /** 今日剩余新词数量。 */
    @Query(
        """
        SELECT COUNT(*)
        FROM words w
        INNER JOIN study_record s ON s.wordId = w.id
        WHERE s.memoryLevel = 0 AND w.mastered = 0
        """,
    )
    fun observeNewWordCount(): Flow<Int>
}