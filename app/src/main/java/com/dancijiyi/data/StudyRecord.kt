package com.dancijiyi.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 复习调度记录：每个单词一条，独立于单词内容。
 *
 * study_record 只保存复习等级与下次复习时间；当前阶段不更新等级。
 */
@Entity(
    tableName = "study_record",
    foreignKeys = [
        ForeignKey(
            entity = Word::class,
            parentColumns = ["id"],
            childColumns = ["wordId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["wordId"], unique = true),
        Index(value = ["nextReviewAt"]),
    ],
)
data class StudyRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,

    val wordId: Long,

    val memoryLevel: Int = 0,

    val nextReviewAt: Long = System.currentTimeMillis(),
)

/** 一次批量写回中的单项调度结果。 */
data class StudySchedule(
    val wordId: Long,
    val memoryLevel: Int,
    val nextReviewAt: Long,
)

/** 已映射 `words.memoryStage` 的单项写回参数，供 DAO 事务使用。 */
data class StudyScheduleUpdate(
    val wordId: Long,
    val memoryLevel: Int,
    val nextReviewAt: Long,
    val memoryStage: Int,
)
