package com.dancijiyi.notification

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.dancijiyi.data.AppContainer
import com.dancijiyi.data.settings.AppSettings
import java.util.concurrent.TimeUnit

/**
 * 复习提醒调度：
 * - 每小时一次的周期任务，兜底检查到期单词；
 * - 每次刷新时按「最近到期时间」安排一次性任务，尽量贴近实际复习时间提醒。
 */
object ReviewReminderScheduler {

    private const val PERIODIC_WORK_NAME = "review_reminder_periodic"
    private const val ONE_TIME_WORK_NAME = "review_reminder_next"

    /** 注册周期检查；已存在时保留原任务。 */
    fun ensurePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReviewReminderWorker>(
            1,
            TimeUnit.HOURS,
        ).build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    /**
     * 按当前数据刷新下一次提醒：有最近到期时间就安排一次性任务，
     * 否则取消待执行的一次性任务。
     */
    suspend fun refreshNext(context: Context) {
        val repository = AppContainer.studyRecordRepository(context)
        val earliest = runCatching { repository.earliestDueAt() }.getOrNull()
        val delay = ReminderPlanner.nextDelayMillis(System.currentTimeMillis(), earliest)

        val workManager = WorkManager.getInstance(context)
        if (delay == null) {
            runCatching { workManager.cancelUniqueWork(ONE_TIME_WORK_NAME) }
            return
        }

        val request = OneTimeWorkRequestBuilder<ReviewReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        runCatching {
            workManager.enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }

    /** 应用启动时调用：注册周期任务并刷新一次性任务。 */
    suspend fun schedule(context: Context) {
        // 设置里关闭复习提醒后，不再注册任务，并清掉已排期的提醒。
        if (!AppSettings(context).isReminderEnabled()) {
            cancelAll(context)
            return
        }
        ensurePeriodic(context)
        refreshNext(context)
    }

    fun cancelAll(context: Context) {
        runCatching {
            val workManager = WorkManager.getInstance(context)
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            workManager.cancelUniqueWork(ONE_TIME_WORK_NAME)
        }
    }
}