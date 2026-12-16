package com.dancijiyi.widgetsync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dancijiyi.widget.WordWidgetProvider
import java.util.concurrent.TimeUnit

/**
 * 定时刷新桌面小组件，保证长时间不打开 App 时数据也不会太旧。
 */
class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        WordWidgetProvider.refreshAll(applicationContext)
        return Result.success()
    }
}

/** 小组件刷新调度：注册周期任务，并在需要时立即刷新。 */
object WidgetRefreshScheduler {

    private const val WORK_NAME = "widget_refresh_periodic"

    fun ensurePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(
            30,
            TimeUnit.MINUTES,
        ).build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    /** 立即刷新一次（数据变更或回到前台时调用）。 */
    fun refreshNow(context: Context) {
        runCatching { WordWidgetProvider.refreshAll(context) }
    }

    fun cancel(context: Context) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME) }
    }
}