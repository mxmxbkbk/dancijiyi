package com.dancijiyi.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews

/**
 * P1 桌面小组件：展示待复习数量与今日单词，点击进入主 App 复习页。
 *
 * 数据通过主 App 的 ContentProvider 读取；读取失败时退化为空状态，不影响桌面渲染。
 */
class WordWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val snapshot = readSnapshot(context)
        appWidgetIds.forEach { appWidgetId ->
            appWidgetManager.updateAppWidget(appWidgetId, buildViews(context, snapshot))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            refreshAll(context)
        }
    }

    private fun buildViews(context: Context, snapshot: WidgetSnapshot): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_word).apply {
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
            setTextViewText(
                R.id.widget_word_meaning,
                snapshot.meaning ?: context.getString(R.string.widget_empty_meaning),
            )
            setOnClickPendingIntent(
                R.id.widget_root,
                appPendingIntent(context, WidgetContract.DESTINATION_REVIEW, REQUEST_CODE_OPEN),
            )
            setOnClickPendingIntent(
                R.id.widget_action_review,
                appPendingIntent(context, WidgetContract.DESTINATION_REVIEW, REQUEST_CODE_REVIEW),
            )
            setOnClickPendingIntent(
                R.id.widget_action_add,
                appPendingIntent(context, WidgetContract.DESTINATION_ADD, REQUEST_CODE_ADD),
            )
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

    /** 通过主 App 的 ContentProvider 读取数据；任何异常都返回空快照。 */
    private fun readSnapshot(context: Context): WidgetSnapshot = runCatching {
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
        )
    }.getOrDefault(EMPTY_SNAPSHOT)

    companion object {
        /** 主 App 数据变更后广播该 action，触发小组件刷新。 */
        const val ACTION_REFRESH = "com.dancijiyi.widget.ACTION_REFRESH"

        private const val REQUEST_CODE_OPEN = 3001
        private const val REQUEST_CODE_REVIEW = 3002
        private const val REQUEST_CODE_ADD = 3003

        /** 立即刷新所有已添加的小组件实例。 */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, WordWidgetProvider::class.java),
            )
            if (ids.isEmpty()) return

            val provider = WordWidgetProvider()
            val snapshot = provider.readSnapshot(context)
            ids.forEach { id ->
                manager.updateAppWidget(id, provider.buildViews(context, snapshot))
            }
        }
    }
}