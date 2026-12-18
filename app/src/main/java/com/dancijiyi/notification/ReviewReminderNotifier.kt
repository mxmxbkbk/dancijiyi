package com.dancijiyi.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.dancijiyi.MainActivity
import com.dancijiyi.R

/**
 * 复习提醒通知：创建渠道、发送/取消通知、跳转复习页。
 *
 * 未获得通知权限时不抛异常，只是静默降级。
 */
class ReviewReminderNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    /** 创建通知渠道（Android 8+）。重复调用是安全的。 */
    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    /** 是否有通知权限（Android 13 以下默认有）。 */
    fun canNotify(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

    /**
     * 发送待复习提醒；无权限或无到期单词时不做任何事。
     *
     * 已在 [canNotify] 中显式检查运行时权限，并对系统调用做了兜底，
     * 因此这里抑制 Lint 的静态权限推断告警。
     */
    @SuppressLint("MissingPermission")
    fun notifyDue(dueCount: Int) {
        if (!ReminderPlanner.shouldNotify(dueCount)) {
            cancel()
            return
        }
        if (!canNotify()) return

        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_review)
            .setContentTitle(ReminderPlanner.title())
            .setContentText(ReminderPlanner.content(dueCount))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(reviewPendingIntent())
            .build()

        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    fun cancel() {
        runCatching { manager.cancel(NOTIFICATION_ID) }
    }

    private fun reviewPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_DESTINATION, MainActivity.DESTINATION_REVIEW)
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "review_reminder"
        const val NOTIFICATION_ID = 1001
        private const val REQUEST_CODE = 2001
    }
}
