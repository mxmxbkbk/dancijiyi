package com.dancijiyi.widget

/**
 * 小组件一次刷新用的数据快照。
 */
data class WidgetSnapshot(
    val dueCount: Int = 0,
    val word: String? = null,
    val meaning: String? = null,
    /** 焦点单词 id，用于小组件直接写入主 App 数据。 */
    val wordId: Long? = null,
) {
    /** 小组件应展示的状态。 */
    fun displayState(): WidgetDisplayState = when {
        dueCount > 0 && !word.isNullOrBlank() -> WidgetDisplayState.DUE
        !word.isNullOrBlank() -> WidgetDisplayState.NO_DUE
        else -> WidgetDisplayState.EMPTY
    }
}

enum class WidgetDisplayState {
    /** 有待复习单词，且有焦点单词。 */
    DUE,

    /** 没有待复习单词，展示最近添加的单词。 */
    NO_DUE,

    /** 词库为空。 */
    EMPTY,
}

/** 组件的空状态快照。 */
val EMPTY_SNAPSHOT = WidgetSnapshot()
