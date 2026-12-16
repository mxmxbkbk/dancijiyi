package com.dancijiyi.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSnapshotTest {

    @Test
    fun dueWords_showReviewState() {
        val snapshot = WidgetSnapshot(dueCount = 3, word = "abandon", meaning = "v. 放弃")

        assertEquals(WidgetDisplayState.DUE, snapshot.displayState())
    }

    @Test
    fun noDueWords_showLatestWord() {
        val snapshot = WidgetSnapshot(dueCount = 0, word = "focus", meaning = "n. 焦点")

        assertEquals(WidgetDisplayState.NO_DUE, snapshot.displayState())
    }

    @Test
    fun emptyVocabulary_showsEmptyState() {
        assertEquals(WidgetDisplayState.EMPTY, WidgetSnapshot().displayState())
        assertEquals(
            WidgetDisplayState.EMPTY,
            WidgetSnapshot(dueCount = 5, word = null, meaning = null).displayState(),
        )
    }

    @Test
    fun blankWord_isTreatedAsEmpty() {
        val snapshot = WidgetSnapshot(dueCount = 2, word = "   ", meaning = "")

        assertEquals(WidgetDisplayState.EMPTY, snapshot.displayState())
    }
}