package com.dancijiyi

import android.app.Application
import android.util.Log

/**
 * 应用入口：安装全局未捕获异常日志，方便排查线上崩溃。
 *
 * 只记录日志后交回系统默认处理，不吞异常、不改变崩溃行为。
 */
class DancijiyiApp : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashLogger()
    }

    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e(TAG, "未捕获异常：thread=${thread.name}", throwable)
            previous?.uncaughtException(thread, throwable)
        }
    }

    private companion object {
        const val TAG = "DancijiyiApp"
    }
}