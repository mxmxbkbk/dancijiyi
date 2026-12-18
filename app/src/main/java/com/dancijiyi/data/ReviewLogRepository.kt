package com.dancijiyi.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

/** 一条统计结果。 */
data class StudyStats(
    val totalReviews: Int,
    val todayReviews: Int,
    val correctRate: Float,
    val streakDays: Int,
    val dailyCounts: List<DailyCount>,
)

data class DailyCount(val date: LocalDate, val count: Int)

/**
 * 复习日志仓库：负责写入日志，以及把时间戳聚合成统计数据。
 *
 * 日志量级很小（每天几十条），直接取时间戳在内存里按天聚合，避免为统计再建汇总表。
 */
class ReviewLogRepository(
    private val dao: ReviewLogDao,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val now: () -> Long = System::currentTimeMillis,
) {

    suspend fun record(wordId: Long, correct: Boolean, source: String) {
        dao.insert(
            ReviewLog(
                wordId = wordId,
                reviewedAt = now(),
                correct = correct,
                source = source,
            ),
        )
    }

    suspend fun recentWrongWordIds(limit: Int): List<Long> = dao.recentWrongWordIds(limit)

    /** 错题本列表：按单词聚合的答错记录，数据库变化时自动刷新。 */
    fun observeMistakes(): Flow<List<MistakeWord>> = dao.observeMistakes()

    suspend fun stats(days: Int = 7): StudyStats {
        val timestamps = dao.timestamps()
        val today = LocalDate.now(zoneId)
        val startOfToday = today.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val byDay = timestamps
            .map { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
            .groupingBy { it }
            .eachCount()

        val dailyCounts = (days - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            DailyCount(date = date, count = byDay[date] ?: 0)
        }

        val total = timestamps.size
        val correct = dao.correctCountSince(0)
        return StudyStats(
            totalReviews = total,
            todayReviews = timestamps.count { it >= startOfToday },
            correctRate = if (total == 0) 0f else correct.toFloat() / total,
            streakDays = calculateStreak(byDay.keys, today),
            dailyCounts = dailyCounts,
        )
    }

    /** 连续打卡天数：从今天（或昨天）往前数，遇到断档停止。 */
    private fun calculateStreak(activeDays: Set<LocalDate>, today: LocalDate): Int {
        if (activeDays.isEmpty()) return 0
        var cursor = if (today in activeDays) today else today.minusDays(1)
        if (cursor !in activeDays) return 0
        var streak = 0
        while (cursor in activeDays) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}
