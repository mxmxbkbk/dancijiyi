package com.dancijiyi.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ReminderPlannerTest {

    private val now = 1_700_000_000_000L

    @Test
    fun notifiesOnlyWhenThereAreDueWords() {
        assertTrue(ReminderPlanner.shouldNotify(1))
        assertTrue(ReminderPlanner.shouldNotify(25))
        assertFalse(ReminderPlanner.shouldNotify(0))
        assertFalse(ReminderPlanner.shouldNotify(-1))
    }

    @Test
    fun nextDelay_isZeroWhenAlreadyDue() {
        val delay = ReminderPlanner.nextDelayMillis(now, now - TimeUnit.HOURS.toMillis(2))

        assertEquals(0L, delay)
    }

    @Test
    fun nextDelay_usesEarliestDueTime() {
        val earliest = now + TimeUnit.MINUTES.toMillis(30)

        assertEquals(TimeUnit.MINUTES.toMillis(30), ReminderPlanner.nextDelayMillis(now, earliest))
    }

    @Test
    fun nextDelay_isNullWithoutDueWords() {
        assertNull(ReminderPlanner.nextDelayMillis(now, null))
    }

    @Test
    fun content_usesSingularAndPlural() {
        assertEquals("有 1 个单词到复习时间了，点击开始复习", ReminderPlanner.content(1))
        assertEquals("有 7 个单词到复习时间了，点击开始复习", ReminderPlanner.content(7))
    }
}