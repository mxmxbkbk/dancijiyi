package com.dancijiyi.ui.wordlist

import com.dancijiyi.data.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordListSearchTest {

    private val now = 1_700_000_000_000L

    private fun word(
        id: Long,
        text: String,
        meaning: String,
        mastered: Boolean = false,
        reviewAt: Long = now,
    ) = Word(
        id = id,
        word = text,
        meaning = meaning,
        mastered = mastered,
        reviewAt = reviewAt,
    )

    private val words = listOf(
        word(1, "abandon", "v. 放弃；抛弃"),
        word(2, "Benefit", "n. 利益；好处"),
        word(3, "focus", "n. 焦点；集中"),
        word(4, "mastered", "adj. 已掌握的", mastered = true),
    )

    @Test
    fun searchMatchesWordIgnoringCase() {
        val result = WordListViewModel.visibleWords(words, WordFilter.ALL, "ABAN", now)

        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun searchMatchesMeaning() {
        val result = WordListViewModel.visibleWords(words, WordFilter.ALL, "利益", now)

        assertEquals(listOf(2L), result.map { it.id })
    }

    @Test
    fun searchCombinesWithDueFilter() {
        val dueWords = listOf(
            word(1, "abandon", "v. 放弃", reviewAt = now - 1_000),
            word(2, "abandoned", "adj. 被放弃的", reviewAt = now + 1_000),
        )

        val result = WordListViewModel.visibleWords(dueWords, WordFilter.DUE, "abandon", now)

        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun blankQueryKeepsFilterResult() {
        val result = WordListViewModel.visibleWords(words, WordFilter.ALL, "   ", now)

        assertEquals(words.map { it.id }, result.map { it.id })
    }

    @Test
    fun noMatchReturnsEmptyList() {
        assertTrue(
            WordListViewModel.visibleWords(words, WordFilter.ALL, "not-found", now).isEmpty(),
        )
    }
}