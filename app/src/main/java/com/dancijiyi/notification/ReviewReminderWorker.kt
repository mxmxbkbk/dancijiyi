package com.dancijiyi.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dancijiyi.data.AppContainer

/**
 * 复习提醒任务：查询到期单词数量，有到期单词时发通知，否则取消已有通知。
 *
 * 所有数据库访问都在协程中完成；异常不会让任务崩溃，交给 WorkManager 重试策略处理。
 */
class ReviewReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val notifier = ReviewReminderNotifier(applicationContext)
        return try {
            val repository = AppContainer.studyRecordRepository(applicationContext)
            val dueCount = repository.countDue()
            notifier.notifyDue(dueCount)
            Result.success()
        } catch (throwable: Exception) {
            // 数据库暂时不可用等场景：记录后让 WorkManager 稍后重试。
            Result.retry()
        }
    }
}