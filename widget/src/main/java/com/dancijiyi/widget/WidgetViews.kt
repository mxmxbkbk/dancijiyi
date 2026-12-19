package com.dancijiyi.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews

/**
 * 小组件的视图构建与数据读取，供大小两种布局共用。
 *
 * - 大尺寸（3×2）：待复习数 + 单词 + 释义 + 添加/复习/标记掌握三个按钮；
 * - 小尺寸（2×2）：待复习数 + 单词 + 「复习」按钮。
 */
internal object WidgetViews {

    /** 构建 RemoteViews；`small = true` 使用 2×2 布局。 */
    fun build(context: Context, snapshot: WidgetSnapshot, small: Boolean): RemoteViews {
        val layout = if (small) R.layout.widget_word_small else R.layout.widget_word
        return RemoteViews(context.packageName, layout).apply {
            val state = snapshot.displayState()

            setTextViewText(
                R.id.widget_due_text,
                if (state == WidgetDisplayState.DUE) {
                    context.getString(R.string.widget_due_count, snapshot.dueCount)
                } else {
                    context.getString(R.string.widget_due_none)
                },
            )
            setTextViewText(
                R.id.widget_word_text,
                snapshot.word ?: context.getString(R.string.widget_empty_word),
            )
            if (!small) {
                setTextViewText(
                    R.id.widget_word_meaning,
                    snapshot.meaning ?: context.getString(R.string.widget_empty_meaning),
                )
                setTextViewText(
                    R.id.widget_action_add,
                    context.getString(R.string.widget_action_add),
                )
                setTextColor(R.id.widget_action_add, BUTTON_TEXT_COLOR)
                setOnClickPendingIntent(
                    R.id.widget_action_add,
                    appPendingIntent(context, WidgetContract.DESTINATION_ADD, REQUEST_CODE_ADD),
                )

                val wordId = snapshot.wordId
                setViewVisibility(
                    R.id.widget_action_master,
                    if (wordId != null) View.VISIBLE else View.GONE,
                )
                if (wordId != null) {
                    setTextViewText(
                        R.id.widget_action_master,
                        context.getString(R.string.widget_action_master),
                    )
                    setTextColor(R.id.widget_action_master, BUTTON_TEXT_COLOR)
                    setOnClickPendingIntent(
                        R.id.widget_action_master,
                        markMasteredPendingIntent(context, wordId),
                    )
                }
            }

            // 按钮文字与颜色在运行时显式设置，避免不同桌面默认样式差异导致文字不可见。
            setTextViewText(
                R.id.widget_action_review,
                context.getString(R.string.widget_action_review),
            )
            setTextColor(R.id.widget_action_review, BUTTON_TEXT_COLOR)

            setOnClickPendingIntent(
                R.id.widget_root,
                appPendingIntent(context, WidgetContract.DESTINATION_REVIEW, REQUEST_CODE_OPEN),
            )
            setOnClickPendingIntent(
                R.id.widget_action_review,
                appPendingIntent(context, WidgetContract.DESTINATION_REVIEW, REQUEST_CODE_REVIEW),
            )
        }
    }

    /** 通过主 App 的 ContentProvider 读取数据；任何异常都返回空快照。 */
    fun readSnapshot(context: Context): WidgetSnapshot = runCatching {
        val bundle: Bundle = context.contentResolver.call(
            WidgetContract.CONTENT_URI,
            WidgetContract.METHOD_SUMMARY,
            null,
            null,
        ) ?: return@runCatching EMPTY_SNAPSHOT

        WidgetSnapshot(
            dueCount = bundle.getInt(WidgetContract.KEY_DUE_COUNT, 0),
            word = bundle.getString(WidgetContract.KEY_WORD),
            meaning = bundle.getString(WidgetContract.KEY_MEANING),
            wordId = bundle.getLong(WidgetContract.KEY_WORD_ID, -1L).takeIf { it > 0 },
        )
    }.getOrDefault(EMPTY_SNAPSHOT)

    /** 刷新全部已添加的小组件实例（大小两种都覆盖）。 */
    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val snapshot = readSnapshot(context)

        listOf(
            WordWidgetProvider::class.java to false,
            WordWidgetSmallProvider::class.java to true,
        ).forEach { (providerClass, small) ->
            val ids = manager.getAppWidgetIds(ComponentName(context, providerClass))
            ids.forEach { id ->
                runCatching { manager.updateAppWidget(id, build(context, snapshot, small)) }
            }
        }
    }

    /** 打开主 App 指定页面。 */
    private fun appPendingIntent(
        context: Context,
        destination: String,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent().apply {
            setClassName(context.packageName, WidgetContract.MAIN_ACTIVITY_CLASS)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(WidgetContract.EXTRA_DESTINATION, destination)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** 小组件直接写入：把当前单词标记为已掌握。 */
    private fun markMasteredPendingIntent(context: Context, wordId: Long): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java).apply {
            action = WidgetContract.ACTION_MARK_MASTERED
            putExtra(WidgetContract.KEY_WORD_ID, wordId)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_MASTER + (wordId % 1000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private const val REQUEST_CODE_OPEN = 3001
    private const val REQUEST_CODE_REVIEW = 3002
    private const val REQUEST_CODE_ADD = 3003
    private const val REQUEST_CODE_MASTER = 4000
    private const val BUTTON_TEXT_COLOR = 0xFFFFFFFF.toInt()
}
