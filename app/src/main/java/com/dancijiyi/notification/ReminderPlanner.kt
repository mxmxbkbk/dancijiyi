package com.dancijiyi.notification

/**
 * 复习提醒的纯逻辑：决定是否提醒、延迟多久、文案是什么。
 * 与 Android 框架无关，方便单元测试。
 */
object ReminderPlanner {

    /** 有待复习单词才提醒。 */
    fun shouldNotify(dueCount: Int): Boolean = dueCount > 0

    /**
     * 下一次提醒的延迟时间。
     *
     * @param earliestDueAt 最近一个应复习时间；null 表示没有待复习单词。
     * @return 延迟毫秒；null 表示无需安排提醒。
     */
    fun nextDelayMillis(now: Long, earliestDueAt: Long?): Long? {
        if (earliestDueAt == null) return null
        return (earliestDueAt - now).coerceAtLeast(0L)
    }

    fun title(): String = "该复习单词啦"

    fun content(dueCount: Int): String =
        if (dueCount == 1) {
            "有 1 个单词到复习时间了，点击开始复习"
        } else {
            "有 $dueCount 个单词到复习时间了，点击开始复习"
        }
}