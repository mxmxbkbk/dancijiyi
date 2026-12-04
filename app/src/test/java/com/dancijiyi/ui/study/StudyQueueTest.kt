package com.dancijiyi.ui.study

import com.dancijiyi.data.DueReviewWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyQueueTest {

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
}