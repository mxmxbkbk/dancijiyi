package com.dancijiyi.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * 复习日志：每次「认识 / 不认识 / 测验作答」都记一条。
 *
 * 用于学习统计（连续打卡、每日复习量、正确率）与错题回看；
 * 与 `study_record`（只保留当前状态）互补，保留历史轨迹。
 */
@Entity(
    tableName = "review_log",
    indices = [Index("reviewedAt"), Index("wordId")],
)
data class ReviewLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wordId: Long,
    val reviewedAt: Long,
    val correct: Boolean,
    /** REVIEW（复习自评）/ QUIZ（选择题测验）。 */
    val source: String,
)

@Dao
interface ReviewLogDao {

    @Insert
    suspend fun insert(log: ReviewLog): Long

    @Query("SELECT COUNT(*) FROM review_log")
    suspend fun totalCount(): Int

    @Query("SELECT COUNT(*) FROM review_log WHERE reviewedAt >= :since")
    suspend fun countSince(since: Long): Int

    @Query("SELECT COUNT(*) FROM review_log WHERE correct = 1 AND reviewedAt >= :since")
    suspend fun correctCountSince(since: Long): Int

    /** 按时间倒序取出全部时间戳，统计连续打卡时在内存里按天聚合。 */
    @Query("SELECT reviewedAt FROM review_log ORDER BY reviewedAt DESC")
    suspend fun timestamps(): List<Long>

    @Query("SELECT wordId FROM review_log WHERE correct = 0 ORDER BY reviewedAt DESC LIMIT :limit")
    suspend fun recentWrongWordIds(limit: Int): List<Long>
}