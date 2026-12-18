package com.dancijiyi.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dancijiyi.data.network.DictionaryEntry
import com.dancijiyi.data.network.DictionaryRepository
import com.dancijiyi.ui.common.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 在线释义的页面状态。 */
data class OnlineLookupState(
    val isLoading: Boolean = false,
    val entry: DictionaryEntry? = null,
    val fromCache: Boolean = false,
    val message: String? = null,
)

/**
 * 在线查词 ViewModel。
 *
 * 结果优先来自本地缓存（7 天内），未命中才真正联网；联网失败时如果存在旧缓存，
 * 会带着 `fromCache = true` 返回，页面据此提示「离线，展示缓存」。
 */
class OnlineLookupViewModel(
    private val repository: DictionaryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnlineLookupState())
    val uiState: StateFlow<OnlineLookupState> = _uiState.asStateFlow()

    fun lookup(word: String, forceRefresh: Boolean = false) {
        val cleaned = word.trim()
        if (cleaned.isEmpty() || _uiState.value.isLoading) return

        _uiState.value = OnlineLookupState(isLoading = true)
        viewModelScope.launch {
            repository.lookup(cleaned, forceRefresh).fold(
                onSuccess = { result ->
                    _uiState.value = OnlineLookupState(
                        entry = result.entry,
                        fromCache = result.fromCache,
                    )
                },
                onFailure = { error ->
                    _uiState.value = OnlineLookupState(
                        message = error.message?.takeIf { it.isNotBlank() } ?: "查询失败",
                    )
                },
            )
        }
    }

    fun consumeMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }
}