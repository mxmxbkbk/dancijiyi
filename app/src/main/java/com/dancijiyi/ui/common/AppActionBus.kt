package com.dancijiyi.ui.common

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 跨页面的一次性动作，例如通知或小组件要求打开「添加单词」。 */
enum class AppAction {
    OPEN_ADD_WORD,
}

/**
 * 极简动作总线：外部入口（通知、小组件）投递动作，目标页面消费一次。
 *
 * 用 StateFlow 保存待处理动作，避免页面尚未 STARTED 时事件丢失。
 */
object AppActionBus {

    private val _pendingAction = MutableStateFlow<AppAction?>(null)
    val pendingAction: StateFlow<AppAction?> = _pendingAction.asStateFlow()

    fun post(action: AppAction) {
        _pendingAction.update { action }
    }

    fun consume(action: AppAction) {
        _pendingAction.update { current -> if (current == action) null else current }
    }
}