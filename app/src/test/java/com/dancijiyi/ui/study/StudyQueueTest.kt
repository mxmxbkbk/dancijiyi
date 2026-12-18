package com.dancijiyi.ui.study

import com.dancijiyi.data.DueReviewWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class StudyQueueTest {

    private val now = 1_700_000_000_000L

    private fun candidate(
        id: Long,
        word: String = "word$id",
        memoryLevel: Int = 0,
    ) = DueReviewWord(
        id = id,
        word = word,
        meaning = "meaning$id",
        memoryLevel = memoryLevel,
        nextReviewAt = 0L,
    )

    @Test
    fun keepsOnlyWordsWithoutLearningRecord() {
        val queue = StudyViewModel.buildNewWordQueue(
            listOf(
                candidate(1, memoryLevel = 0),
                candidate(2, memoryLevel = 1),
                candidate(3, memoryLevel = 6),
            ),
        )

        assertEquals(listOf(1L), queue.map { it.wordId })
    }

    @Test
    fun queueKeepsSourceOrder() {
        val queue = StudyViewModel.buildNewWordQueue(
            listOf(candidate(3), candidate(1), candidate(2)),
        )

        assertEquals(listOf(3L, 1L, 2L), queue.map { it.wordId })
    }

    @Test
    fun emptyCandidatesProduceEmptyQueue() {
        assertTrue(StudyViewModel.buildNewWordQueue(emptyList()).isEmpty())
    }

    @Test
    fun uiState_tracksRemainingAndProgress() {
        val queue = StudyViewModel.buildNewWordQueue(listOf(candidate(1), candidate(2)))

        val state = StudyUiState(isLoading = false, queue = queue)
        assertEquals(2, state.remainingCount)
        assertEquals("1 / 2", state.progressText)
        assertEquals(1L, state.currentCard?.wordId)
        assertFalse(state.isFinished)
        assertFalse(state.isEmpty)

        val advanced = state.copy(currentIndex = 1)
        assertEquals(1, advanced.remainingCount)
        assertEquals("2 / 2", advanced.progressText)

        val done = state.copy(currentIndex = 2)
        assertTrue(done.isFinished)
        assertEquals(0, done.remainingCount)
        assertNull(done.currentCard)
    }

    @Test
    fun loadingIsNotTreatedAsEmpty() {
        val state = StudyUiState(isLoading = true, queue = emptyList())

        assertFalse(state.isEmpty)

        val loaded = StudyUiState(isLoading = false, queue = emptyList())
        assertTrue(loaded.isEmpty)
        assertEquals(0, loaded.remainingCount)
    }

    @Test
    fun finishingSessionSchedulesEveryQueuedWordAtLevelOne() {
        val queue = StudyViewModel.buildNewWordQueue(
            listOf(candidate(7), candidate(3), candidate(9)),
        )

        val schedules = StudyViewModel.buildNewWordSchedule(
            wordIds = queue.map { it.wordId },
            now = now,
        )

        // 会话按队列顺序逐个写回，一个都不能漏。
        assertEquals(listOf(7L, 3L, 9L), schedules.map { it.wordId })
        assertTrue(schedules.all { it.memoryLevel == 1 })
        assertTrue(
            schedules.all { it.nextReviewAt == now + TimeUnit.MINUTES.toMillis(30) },
        )
    }

    @Test
    fun finishingSessionUsesOneBaseTimeForAllWords() {
        val schedules = StudyViewModel.buildNewWordSchedule(
            wordIds = listOf(1L, 2L),
            now = now,
        )

        assertEquals(1, schedules.map { it.nextReviewAt }.distinct().size)
        assertEquals(now + TimeUnit.MINUTES.toMillis(30), schedules.first().nextReviewAt)
    }

    @Test
    fun emptySessionProducesNoScheduleWrites() {
        assertTrue(StudyViewModel.buildNewWordSchedule(emptyList(), now).isEmpty())
    }
}
