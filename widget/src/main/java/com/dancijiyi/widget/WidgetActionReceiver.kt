package com.dancijiyi.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 小组件的写操作入口：把当前展示的单词标记为已掌握。
 *
 * 小组件模块通过 ContentProvider 的 `mark_mastered` 方法写入主 App 数据，
 * 写入成功后刷新全部组件实例。接收器不导出，只接受同应用内的 PendingIntent。
 */
class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WidgetContract.ACTION_MARK_MASTERED) return
        val wordId = intent.getLongExtra(WidgetContract.KEY_WORD_ID, -1L)
        if (wordId <= 0) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val rows = runCatching {
                    context.contentResolver.call(
                        WidgetContract.CONTENT_URI,
                        WidgetContract.METHOD_MARK_MASTERED,
                        null,
                        Bundle().apply { putLong(WidgetContract.KEY_WORD_ID, wordId) },
                    )?.getInt(WidgetContract.KEY_AFFECTED_ROWS, 0) ?: 0
                }.getOrDefault(0)

                withContext(Dispatchers.Main) {
                    WidgetViews.refreshAll(context)
                    Toast.makeText(
                        context,
                        if (rows > 0) R.string.widget_marked_mastered else R.string.widget_mark_failed,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}