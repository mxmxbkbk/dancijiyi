package com.dancijiyi.data.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.dancijiyi.data.AppContainer
import com.dancijiyi.widget.WidgetContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/**
 * 向桌面小组件暴露聚合数据，并接收小组件的「标记掌握」写入。
 *
 * 只实现 [call]；insert/update/delete 仍不可用。provider 不导出（exported=false），
 * 仅同应用的小组件可访问。
 */
class WordDataProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val context = context ?: return Bundle.EMPTY
        val wordRepository = AppContainer.wordRepository(context)

        return when (method) {
            WidgetContract.METHOD_SUMMARY -> {
                val studyRepository = AppContainer.studyRecordRepository(context)
                // provider 的 call 运行在 binder 线程，这里同步查询两个很轻的聚合结果。
                runBlocking {
                    val dueCount = runCatching { studyRepository.countDue() }.getOrDefault(0)
                    val focusWord = runCatching { wordRepository.focusWord() }.getOrNull()
                    val totalCount = runCatching { wordRepository.count() }.getOrDefault(0)

                    Bundle().apply {
                        putInt(WidgetContract.KEY_DUE_COUNT, dueCount)
                        putInt(WidgetContract.KEY_TOTAL_COUNT, totalCount)
                        putString(WidgetContract.KEY_WORD, focusWord?.word)
                        putString(WidgetContract.KEY_MEANING, focusWord?.meaning)
                        putLong(WidgetContract.KEY_WORD_ID, focusWord?.id ?: -1L)
                    }
                }
            }

            WidgetContract.METHOD_MARK_MASTERED -> {
                val wordId = extras?.getLong(WidgetContract.KEY_WORD_ID, -1L) ?: -1L
                if (wordId <= 0) return Bundle.EMPTY

                val rows = runBlocking(Dispatchers.IO) {
                    runCatching { wordRepository.markMastered(wordId) }.getOrDefault(0)
                }
                Bundle().apply {
                    putInt(WidgetContract.KEY_AFFECTED_ROWS, rows)
                }
            }

            else -> Bundle.EMPTY
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
