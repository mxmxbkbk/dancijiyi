package com.dancijiyi.ui.quiz

import com.dancijiyi.data.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuizFocusTest {

    private fun word(id: Long, meaning: String, text: String = "word$id") = Word(
        id = id,
        word = text,
        meaning = meaning,
    )

    @Test
    fun focusedQuestionUsesRequestedWordAsCorrectAnswer() {
        val pool = listOf(
            word(1, "放弃；抛弃", "abandon"),
            word(2, "利益；好处", "benefit"),
            word(3, "焦点", "focus"),
            word(4, "能力", "ability"),
            word(5, "贡献", "contribute"),
        )

        val question = QuizViewModel.buildQuestion(pool.first(), pool, Random(7))

        assertEquals(1L, question.wordId)
        assertEquals("abandon", question.word)
        assertEquals("放弃；抛弃", question.correctMeaning)
        assertEquals("放弃；抛弃", question.options[question.correctIndex])
    }

    @Test
    fun focusedQuestionOffersFourDistinctOptions() {
        val pool = listOf(
            word(1, "放弃"),
            word(2, "利益"),
            word(3, "焦点"),
            word(4, "能力"),
            word(5, "贡献"),
        )

        val question = QuizViewModel.buildQuestion(pool.first(), pool, Random(11))

        assertEquals(4, question.options.size)
        assertEquals(4, question.options.distinct().size)
        assertTrue(question.correctIndex in question.options.indices)
    }

    @Test
    fun focusedQuestionWorksWhenPoolIsSmallerThanFour() {
        val pool = listOf(word(1, "放弃"), word(2, "利益"))

        val question = QuizViewModel.buildQuestion(pool.first(), pool, Random(3))

        assertEquals(2, question.options.size)
        assertEquals(2, question.options.distinct().size)
        assertEquals("放弃", question.options[question.correctIndex])
    }
}