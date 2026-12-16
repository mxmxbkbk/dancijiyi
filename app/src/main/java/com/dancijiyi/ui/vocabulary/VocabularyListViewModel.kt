package com.dancijiyi.ui.vocabulary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.VocabularyRepository
import com.dancijiyi.data.VocabularySummary
import com.dancijiyi.ui.common.toUserMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 词库管理 ViewModel：展示全部词库（名称、单词总数、导入时间），支持删除。
 */
class VocabularyListViewModel(
    private val repository: VocabularyRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VocabularyUiState())
    val uiState: StateFlow<VocabularyUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<VocabularyEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<VocabularyEvent> = _events.asSharedFlow()

    /** 供删除确认弹窗展示词库名称。 */
    fun findVocabulary(id: Long): VocabularySummary? =
        _uiState.value.vocabularies.firstOrNull { it.id == id }

    init {
        observeVocabularies()
    }

    /** 出错页的「重试」：清空错误并重新订阅词库列表。 */
    fun retry() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        observeVocabularies()
    }

    private fun observeVocabularies() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.observeAll()
                .catch { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = throwable.toUserMessage("加载词库失败"),
                        )
                    }
                }
                .collect { vocabularies ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            vocabularies = vocabularies,
                        )
                    }
                }
        }
    }

    /** 删除词库及其全部单词；UI 层负责二次确认。 */
    fun deleteVocabulary(vocabulary: VocabularySummary) {
        viewModelScope.launch {
            try {
                val removedWords = withContext(Dispatchers.IO) {
                    repository.deleteVocabulary(vocabulary.id)
                }
                _events.emit(VocabularyEvent.Deleted(vocabulary.name, removedWords))
            } catch (throwable: Exception) {
                _events.emit(VocabularyEvent.Error(throwable.toUserMessage("删除词库失败")))
            }
        }
    }

    fun consumeError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}