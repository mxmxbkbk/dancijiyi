package com.dancijiyi.ui.mistake

import com.dancijiyi.data.MistakeWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MistakeStateTest {

    private fun mistake(wordId: Long, wrongCount: Int) = MistakeWord(
        wordId = wordId,
        word = "word$wordId",
        meaning = "meaning$wordId",
        wrongCount = wrongCount,
        lastWrongAt = 0L,
    )

    @Test
    fun totalWrongCountSumsEveryWord() {
        val state = MistakeUiState(
            isLoading = false,
            mistakes = listOf(mistake(1, 3), mistake(2, 1)),
        )

        assertEquals(2, state.mistakes.size)
        assertEquals(4, state.totalWrongCount)
        assertFalse(state.isEmpty)
    }

    @Test
    fun emptyAfterLoadingWithNoMistakes() {
        val loaded = MistakeUiState(isLoading = false, mistakes = emptyList())

        assertTrue(loaded.isEmpty)
        assertEquals(0, loaded.totalWrongCount)
    }

    @Test
    fun loadingIsNotTreatedAsEmpty() {
        assertFalse(MistakeUiState(isLoading = true).isEmpty)
    }
}