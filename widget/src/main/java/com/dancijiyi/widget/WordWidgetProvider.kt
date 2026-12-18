package com.dancijiyi.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

/**
 * P1 桌面小组件（3×2）：展示待复习数量与今日单词，提供「添加单词」「开始复习」快捷入口。
 *
 * 数据通过主 App 的 ContentProvider 读取；读取失败时退化为空状态，不影响桌面渲染。
 */
class WordWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val snapshot = WidgetViews.readSnapshot(context)
        appWidgetIds.forEach { appWidgetId ->
            runCatching {
                appWidgetManager.updateAppWidget(
                    appWidgetId,
                    WidgetViews.build(context, snapshot, small = false),
                )
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            WidgetViews.refreshAll(context)
        }
    }

    companion object {
        /** 主 App 数据变更后广播该 action，触发小组件刷新。 */
        const val ACTION_REFRESH = "com.dancijiyi.widget.ACTION_REFRESH"

        /** 立即刷新所有已添加的小组件实例。 */
        fun refreshAll(context: Context) = WidgetViews.refreshAll(context)
    }
}