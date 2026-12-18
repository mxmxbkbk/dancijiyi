package com.dancijiyi.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

/**
 * P1 桌面小组件（2×2 紧凑版）：只展示待复习数量、单词与一个「开始复习」按钮。
 *
 * 与 3×2 版本共用 [WidgetViews]，数据来源与刷新机制完全一致。
 */
class WordWidgetSmallProvider : AppWidgetProvider() {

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
                    WidgetViews.build(context, snapshot, small = true),
                )
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WordWidgetProvider.ACTION_REFRESH) {
            WidgetViews.refreshAll(context)
        }
    }
}