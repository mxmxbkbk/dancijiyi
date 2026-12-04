package com.dancijiyi.ui.vocabulary

import com.dancijiyi.data.VocabularySummary

data class VocabularyUiState(
    val isLoading: Boolean = true,
    val vocabularies: List<VocabularySummary> = emptyList(),
    val errorMessage: String? = null,
) {
    val isEmpty: Boolean
        get() = !isLoading && vocabularies.isEmpty()

    val totalWordCount: Int
        get() = vocabularies.sumOf { it.wordCount }
}

sealed interface VocabularyEvent {
    /** 词库删除成功，携带词库名称与被删除的单词数。 */
    data class Deleted(val name: String, val wordCount: Int) : VocabularyEvent

    data class Error(val message: String) : VocabularyEvent
}