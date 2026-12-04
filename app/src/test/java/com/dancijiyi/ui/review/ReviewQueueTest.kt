package com.dancijiyi.ui.review

import com.dancijiyi.data.DueReviewWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ReviewQueueTest {

    private val now = 1_700_000_000_000L

    private fun candidate(
        id: Long,
        word: String = "word$id",
        memoryLevel: Int = 0,
        nextReviewAt: Long,
    ) = DueReviewWord(
        id = id,
        word = word,
        meaning = "meaning$id",
        memoryLevel = memoryLevel,
        nextReviewAt = nextReviewAt,
    )

    @Test
    fun keepsOnlyWordsDueAtOrBeforeNow() {
        val queue = ReviewViewModel.buildDueQueue(
            candidates = listOf(
                candidate(1, nextReviewAt = now - 1_000),
                candidate(2, nextReviewAt = now),
                candidate(3, nextReviewAt = now + 1_000),
            ),
            now = now,
        )

        assertEquals(listOf(1L, 2L), queue.map { it.wordId })
        assertTrue(queue.all { it.isDue })
    }

    @Test
    fun queueIsOrderedByEarliestReviewTime() {
        val queue = ReviewViewModel.buildDueQueue(
            candidates = listOf(
                candidate(1, nextReviewAt = now - 500),
                candidate(2, nextReviewAt = now - 9_000),
                candidate(3, nextReviewAt = now - 1_000),
            ),
            now = now,
        )

        assertEquals(listOf(2L, 3L, 1L), queue.map { it.wordId })
    }

    @Test
    fun masteredAndOutOfRangeLevelsAreExcluded() {
        val queue = ReviewViewModel.buildDueQueue(
            candidates = listOf(
                // 7 为满级，不再复习
                candidate(1, memoryLevel = 7, nextReviewAt = now - 1_000),
                // 越界等级直接忽略
                candidate(2, memoryLevel = 8, nextReviewAt = now - 1_000),
                candidate(3, memoryLevel = -1, nextReviewAt = now - 1_000),
                // 6 级仍可复习（7 天才到期）
                candidate(4, memoryLevel = 6, nextReviewAt = now - 1_000),
            ),
            now = now,
        )

        assertEquals(listOf(4L), queue.map { it.wordId })
    }

    @Test
    fun emptyCandidatesProduceEmptyQueue() {
        assertTrue(ReviewViewModel.buildDueQueue(emptyList(), now).isEmpty())
    }

    @Test
    fun known_upgradesLevelAndSchedulesNextInterval() {
        val (level, nextReviewAt) = ReviewViewModel.calculateSchedule(
            memoryLevel = 0,
            rating = ReviewRating.KNOWN,
            now = now,
        )

        assertEquals(1, level)
        // 新等级 1 的间隔是 30 分钟
        assertEquals(now + TimeUnit.MINUTES.toMillis(30), nextReviewAt)
    }

    @Test
    fun unknown_resetsLevelToZeroAndSchedules5Minutes() {
        val (level, nextReviewAt) = ReviewViewModel.calculateSchedule(
            memoryLevel = 4,
            rating = ReviewRating.UNKNOWN,
            now = now,
        )

        assertEquals(0, level)
        assertEquals(now + TimeUnit.MINUTES.toMillis(5), nextReviewAt)
    }

    @Test
    fun known_beforeLastLevel_schedulesNextInterval() {
        val (level, nextReviewAt) = ReviewViewModel.calculateSchedule(
            memoryLevel = 5,
            rating = ReviewRating.KNOWN,
            now = now,
        )

        assertEquals(6, level)
        // 等级 6 的间隔是 7 天
        assertEquals(now + TimeUnit.DAYS.toMillis(7), nextReviewAt)
    }

    @Test
    fun known_atLastLevel_stopsScheduling() {
        val (level, nextReviewAt) = ReviewViewModel.calculateSchedule(
            memoryLevel = 6,
            rating = ReviewRating.KNOWN,
            now = now,
        )

        assertEquals(7, level)
        assertEquals(now, nextReviewAt)
    }

    @Test
    fun known_atMaxLevel_staysAndStopsScheduling() {
        val (level, nextReviewAt) = ReviewViewModel.calculateSchedule(
            memoryLevel = 7,
            rating = ReviewRating.KNOWN,
            now = now,
        )

        assertEquals(7, level)
        assertEquals(now, nextReviewAt)
    }

    @Test
    fun uiState_tracksProgress() {
        val queue = listOf(
            candidate(1, nextReviewAt = now - 2_000),
            candidate(2, nextReviewAt = now - 1_000),
        ).let { ReviewViewModel.buildDueQueue(it, now) }

        val state = ReviewUiState(
            isLoading = false,
            queue = queue,
            currentIndex = 1,
            completedCount = 1,
        )

        assertEquals(2, state.dueCount)
        // 队列按应复习时间升序：id 1 更早到期，排在第 0 张；index 1 是第 2 张
        assertEquals(2L, state.currentCard?.wordId)
        assertFalse(state.isFinished)
        assertEquals(50, state.progressPercent)

        val done = state.copy(currentIndex = 2, completedCount = 2)
        assertTrue(done.isFinished)
        assertEquals(100, done.progressPercent)
    }
}