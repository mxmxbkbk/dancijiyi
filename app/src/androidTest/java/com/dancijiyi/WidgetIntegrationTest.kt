package com.dancijiyi

import android.widget.FrameLayout
import android.widget.RemoteViews
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dancijiyi.data.AppContainer
import com.dancijiyi.data.Word
import com.dancijiyi.widget.WidgetActionReceiver
import com.dancijiyi.widget.WidgetContract
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 设备内验证：主 App 通过 ContentProvider 向小组件暴露的数据，以及小组件布局可被 RemoteViews 渲染。
 */
@RunWith(AndroidJUnit4::class)
class WidgetIntegrationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun summaryCall_returnsWidgetKeys() {
        val bundle = context.contentResolver.call(
            WidgetContract.CONTENT_URI,
            WidgetContract.METHOD_SUMMARY,
            null,
            null,
        )

        assertNotNull("provider 必须返回 Bundle", bundle)
        bundle!!
        assertTrue(bundle.containsKey(WidgetContract.KEY_DUE_COUNT))
        assertTrue(bundle.containsKey(WidgetContract.KEY_TOTAL_COUNT))
        assertTrue(bundle.containsKey(WidgetContract.KEY_WORD_ID))
        assertTrue(bundle.getInt(WidgetContract.KEY_DUE_COUNT) >= 0)
        assertTrue(bundle.getInt(WidgetContract.KEY_TOTAL_COUNT) >= 0)
    }

    @Test
    fun widgetLayout_inflatesAsRemoteViews() {
        val views = RemoteViews(context.packageName, com.dancijiyi.widget.R.layout.widget_word)
        views.setTextViewText(
            com.dancijiyi.widget.R.id.widget_due_text,
            context.getString(com.dancijiyi.widget.R.string.widget_due_count, 3),
        )

        // apply 会真正走一遍 RemoteViews 支持的布局解析，布局里出现不支持的控件会在这里失败。
        val inflated = views.apply(context, FrameLayout(context))

        assertNotNull(inflated)
    }

    @Test
    fun smallWidgetLayout_inflatesAsRemoteViews() {
        val views = RemoteViews(
            context.packageName,
            com.dancijiyi.widget.R.layout.widget_word_small,
        )
        views.setTextViewText(
            com.dancijiyi.widget.R.id.widget_due_text,
            context.getString(com.dancijiyi.widget.R.string.widget_due_count, 2),
        )

        val inflated = views.apply(context, FrameLayout(context))
        assertNotNull(inflated)
    }

    @Test
    fun bothWidgetSizesAreRegistered() {
        val manager = context.packageManager
        listOf(
            "com.dancijiyi.widget.WordWidgetProvider",
            "com.dancijiyi.widget.WordWidgetSmallProvider",
        ).forEach { className ->
            val info = manager.getReceiverInfo(
                android.content.ComponentName(context.packageName, className),
                0,
            )
            assertNotNull("$className 必须在 Manifest 中注册", info)
        }
    }

    @Test
    fun markMasteredCall_writesToMainAppDatabase() = runBlocking {
        val repository = AppContainer.wordRepository(context)
        val wordId = repository.add(
            Word(word = "widget-write-${System.currentTimeMillis()}", meaning = "小组件写入测试"),
        )
        try {
            val result = context.contentResolver.call(
                WidgetContract.CONTENT_URI,
                WidgetContract.METHOD_MARK_MASTERED,
                null,
                android.os.Bundle().apply { putLong(WidgetContract.KEY_WORD_ID, wordId) },
            )

            assertNotNull(result)
            assertTrue((result?.getInt(WidgetContract.KEY_AFFECTED_ROWS, 0) ?: 0) > 0)
            assertTrue(repository.getAll().first { it.id == wordId }.mastered)
        } finally {
            repository.removeById(wordId)
        }
    }

    @Test
    fun widgetActionReceiver_marksWordMastered() = runBlocking {
        val repository = AppContainer.wordRepository(context)
        val wordId = repository.add(
            Word(word = "widget-receiver-${System.currentTimeMillis()}", meaning = "小组件写操作测试"),
        )
        try {
            context.sendBroadcast(
                Intent(context, WidgetActionReceiver::class.java).apply {
                    action = WidgetContract.ACTION_MARK_MASTERED
                    putExtra(WidgetContract.KEY_WORD_ID, wordId)
                },
            )

            val mastered = withTimeoutOrNull(5_000) {
                while (repository.getAll().first { it.id == wordId }.mastered.not()) {
                    delay(50)
                }
                true
            } ?: false

            assertTrue(mastered)
        } finally {
            repository.removeById(wordId)
        }
    }
}
