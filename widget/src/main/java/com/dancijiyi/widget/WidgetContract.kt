package com.dancijiyi.widget

import android.net.Uri

/**
 * 主 App 与桌面小组件之间的数据契约。
 *
 * 主 App 通过 ContentProvider 暴露聚合数据，小组件只依赖这些常量，
 * 不直接引用主 App 的 Room 实现。
 */
object WidgetContract {

    const val AUTHORITY = "com.dancijiyi.provider"

    /** ContentProvider 的 base Uri。 */
    val CONTENT_URI: Uri = Uri.parse("content://$AUTHORITY/words")

    /** 查询方法名：返回待复习数量与焦点单词。 */
    const val METHOD_SUMMARY = "summary"

    /** 写入方法名：把小组件当前展示的单词标记为已掌握。 */
    const val METHOD_MARK_MASTERED = "mark_mastered"

    const val KEY_DUE_COUNT = "dueCount"
    const val KEY_TOTAL_COUNT = "totalCount"
    const val KEY_WORD = "word"
    const val KEY_MEANING = "meaning"
    const val KEY_WORD_ID = "wordId"
    const val KEY_AFFECTED_ROWS = "affectedRows"

    /** 小组件直接写入主 App 数据的广播动作。 */
    const val ACTION_MARK_MASTERED = "com.dancijiyi.widget.ACTION_MARK_MASTERED"

    /** 点击小组件跳转主 App 的页面参数。 */
    const val EXTRA_DESTINATION = "destination"
    const val DESTINATION_REVIEW = "review"
    const val DESTINATION_ADD = "add"

    /** 主 App 的入口 Activity 类名，避免 widget 模块反向依赖 app 模块。 */
    const val MAIN_ACTIVITY_CLASS = "com.dancijiyi.MainActivity"
}
