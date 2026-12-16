package com.dancijiyi.data.settings

import android.content.Context

/**
 * 应用级设置项，统一用 SharedPreferences 存储。
 *
 * 目前只有「复习提醒」开关；后续新增设置项集中在这里，避免各页面各存一份。
 */
class AppSettings(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 复习提醒是否开启，默认开启。 */
    fun isReminderEnabled(): Boolean =
        ReminderPreference.resolve(prefs.getBoolean(KEY_REMINDER_ENABLED, true))

    fun setReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER_ENABLED, enabled).apply()
    }

    private companion object {
        const val PREFS_NAME = "app_settings"
        const val KEY_REMINDER_ENABLED = "review_reminder_enabled"
    }
}

/**
 * 开关取值的纯逻辑，便于单元测试：默认开启，忽略历史脏数据。
 */
object ReminderPreference {
    fun resolve(stored: Boolean?): Boolean = stored ?: true
}