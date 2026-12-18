package com.dancijiyi.ui.wordlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.Word
import com.dancijiyi.data.WordRepository
import com.dancijiyi.ui.common.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 单词列表页 ViewModel：订阅 Room 列表、处理新增与本地筛选。
 */
class WordListViewModel(
    private val repository: WordRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WordListUiState())
    val uiState: StateFlow<WordListUiState> = _uiState.asStateFlow()

    private var allWords: List<Word> = emptyList()
    private var activeFilter: WordFilter = WordFilter.ALL
    private var searchQuery: String = ""
    private var observeJob: Job? = null

    init {
        observeWords()
    }

    private fun observeWords() {
        // 重试时先取消旧订阅，避免多个 Room Flow 同时收集。
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repository.observeAll()
                .catch { throwable ->
                    if (throwable is CancellationException) throw throwable
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = throwable.toUserMessage("加载单词失败"),
                        )
                    }
                }
                .collect { words ->
                    allWords = words
                    publish()
                }
        }
    }

    fun setFilter(filter: WordFilter) {
        if (activeFilter == filter) return
        activeFilter = filter
        publish()
    }

    /** 按单词或释义做大小写不敏感搜索；空白关键词视为清空搜索。 */
    fun setSearchQuery(query: String) {
        val normalized = query.trim()
        if (searchQuery == normalized) return
        searchQuery = normalized
        publish()
    }

    fun clearSearch() {
        setSearchQuery("")
    }

    /** 出错页的「重试」：清空错误并重新订阅数据。 */
    fun retry() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        observeWords()
    }

    fun addWord(word: String, meaning: String) {
        val cleanWord = word.trim()
        val cleanMeaning = meaning.trim()
        if (cleanWord.isEmpty() || cleanMeaning.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "单词和释义不能为空") }
            return
        }

        viewModelScope.launch {
            try {
                val rowId = repository.add(
                    Word(word = cleanWord, meaning = cleanMeaning),
                )
                if (rowId == -1L) {
                    _uiState.update { it.copy(errorMessage = "单词已存在，请勿重复添加") }
                } else {
                    // 新词默认未掌握；回到全部，避免新增后在当前筛选下“看不见”。
                    activeFilter = WordFilter.ALL
                    searchQuery = ""
                    publish()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Exception) {
                _uiState.update {
                    it.copy(errorMessage = throwable.toUserMessage("新增单词失败"))
                }
            }
        }
    }

    fun consumeError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun publish() {
        val now = System.currentTimeMillis()
        val visibleWords = visibleWords(allWords, activeFilter, searchQuery, now)

        _uiState.update {
            it.copy(
                isLoading = false,
                words = visibleWords,
                totalCount = allWords.size,
                dueCount = allWords.count { word -> !word.mastered && word.reviewAt <= now },
                filter = activeFilter,
                searchQuery = searchQuery,
            )
        }
    }

    companion object {
        /**
         * 组合筛选与搜索，纯函数便于单测。
         *
         * 搜索同时匹配单词与释义，不区分大小写；空白关键词不参与过滤。
         */
        fun visibleWords(
            words: List<Word>,
            filter: WordFilter,
            query: String,
            now: Long,
        ): List<Word> {
            val filtered = when (filter) {
                WordFilter.ALL -> words
                WordFilter.DUE -> words.filter { !it.mastered && it.reviewAt <= now }
                WordFilter.MASTERED -> words.filter { it.mastered }
            }
            val keyword = query.trim()
            if (keyword.isEmpty()) return filtered
            return filtered.filter { word ->
                word.word.contains(keyword, ignoreCase = true) ||
                    word.meaning.contains(keyword, ignoreCase = true)
            }
        }
    }
}
