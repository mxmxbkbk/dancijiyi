package com.dancijiyi.data

import org.junit.Assert.assertEquals
import org.junit.Test

class VocabularyNameTest {

    @Test
    fun stripsCsvAndTxtExtensions() {
        assertEquals("CET4 核心词", VocabularyName.fromFileName("CET4 核心词.csv"))
        assertEquals("考研词汇", VocabularyName.fromFileName("考研词汇.TXT"))
        assertEquals("words", VocabularyName.fromFileName("words.text"))
    }

    @Test
    fun keepsPlainNames() {
        assertEquals("四级词汇", VocabularyName.fromFileName("四级词汇"))
    }

    @Test
    fun fallsBackWhenNameIsBlank() {
        assertEquals(VocabularyName.FALLBACK, VocabularyName.fromFileName(null))
        assertEquals(VocabularyName.FALLBACK, VocabularyName.fromFileName("   "))
        assertEquals(VocabularyName.FALLBACK, VocabularyName.fromFileName(".csv"))
    }
}