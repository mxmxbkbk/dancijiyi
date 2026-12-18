package com.dancijiyi

import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dancijiyi.widget.WidgetContract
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
}