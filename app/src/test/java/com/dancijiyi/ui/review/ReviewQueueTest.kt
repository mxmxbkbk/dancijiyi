package com.dancijiyi.ui.review

import com.dancijiyi.data.DueReviewWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
                candidate(1, memoryLevel = 6, nextReviewAt = now - 1_000),
                candidate(2, memoryLevel = 7, nextReviewAt = now - 1_000),
                candidate(3, memoryLevel = -1, nextReviewAt = now - 1_000),
                candidate(4, memoryLevel = 5, nextReviewAt = now - 1_000),
            ),
            now = now,
        )

        assertEquals(listOf(4L), queue.map { it.wordId })
    }

    @Test
    fun emptyCandidatesProduceEmptyQueue() {
        assertTrue(ReviewViewModel.buildDueQueue(emptyList(), now).isEmpty())
    }
}