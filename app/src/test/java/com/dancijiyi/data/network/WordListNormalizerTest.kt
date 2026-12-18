package com.dancijiyi.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordListNormalizerTest {

    @Test
    fun convertsSpaceSeparatedLinesToTsv() {
        val raw = """
            大学英语四级大纲词汇表
            (共 4615 条)
            A

            abandon v. 放弃，抛弃
            ability n. 能力
        """.trimIndent()

        val result = WordListNormalizer.normalize(raw)
        assertEquals("abandon\tv. 放弃，抛弃\nability\tn. 能力\n", result)
    }

    @Test
    fun keepsExistingTsvAndDropsComments() {
        val raw = "# 注释\nfocus\tn. 焦点\n   \nbenefit\tn. 好处\n"
        val result = WordListNormalizer.normalize(raw)
        assertEquals("focus\tn. 焦点\nbenefit\tn. 好处\n", result)
    }

    @Test
    fun skipsTitleAndSingleLetterSections() {
        val raw = "B\nbenefit n. 好处\nC\n(共 3 条)\n"
        val result = WordListNormalizer.normalize(raw)
        assertEquals("benefit\tn. 好处\n", result)
    }

    @Test
    fun keepsHyphenatedAndApostropheWords() {
        val raw = "well-known adj. 著名的\ndon't v. 不要\n"
        val result = WordListNormalizer.normalize(raw)
        assertTrue(result.contains("well-known\tadj. 著名的"))
        assertTrue(result.contains("don't\tv. 不要"))
    }

    @Test
    fun ignoresLinesWithoutMeaning() {
        val raw = "abandon\nfocus n. 焦点\n"
        val result = WordListNormalizer.normalize(raw)
        assertEquals("focus\tn. 焦点\n", result)
    }
}