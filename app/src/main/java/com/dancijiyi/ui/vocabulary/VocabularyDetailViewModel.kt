package com.dancijiyi.ui.vocabulary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.Vocabulary
import com.dancijiyi.data.VocabularyRepository
import com.dancijiyi.data.Word
import com.dancijiyi.ui.common.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VocabularyDetailUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val words: List<Word> = emptyList(),
    val errorMessage: String? = null,
) {
    val isEmpty: Boolean
        get() = !isLoading && words.isEmpty()
}

/**
 * 词库详情 ViewModel：查看某个词库下的全部单词。
 */
class VocabularyDetailViewModel(
    private val repository: VocabularyRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VocabularyDetailUiState())
    val uiState: StateFlow<VocabularyDetailUiState> = _uiState.asStateFlow()

    private var loadedVocabularyId: Long? = null

    /** 出错页的「重试」：清空错误并重新订阅。 */
    fun retry() {
        val id = loadedVocabularyId ?: return
        loadedVocabularyId = null
        load(id)
    }

    fun load(vocabularyId: Long) {
        if (loadedVocabularyId == vocabularyId) return
        loadedVocabularyId = vocabularyId
        _uiState.value = VocabularyDetailUiState(isLoading = true)

        viewModelScope.launch {
            combine(
                repository.observeById(vocabularyId),
                repository.observeWords(vocabularyId),
            ) { vocabulary: Vocabulary?, words: List<Word> ->
                vocabulary to words
            }
                .catch { throwable ->
                    loadedVocabularyId = null
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = throwable.toUserMessage("加载词库单词失败"),
                        )
                    }
                }
                .collect { (vocabulary, words) ->
                    _uiState.value = VocabularyDetailUiState(
                        isLoading = false,
                        name = vocabulary?.name.orEmpty(),
                        words = words,
                    )
                }
        }
    }

    fun consumeError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}