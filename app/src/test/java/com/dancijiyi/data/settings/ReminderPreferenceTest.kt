package com.dancijiyi.data.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPreferenceTest {

    @Test
    fun defaultsToEnabled() {
        assertTrue(ReminderPreference.resolve(null))
    }

    @Test
    fun respectsStoredValue() {
        assertTrue(ReminderPreference.resolve(true))
        assertFalse(ReminderPreference.resolve(false))
    }
}