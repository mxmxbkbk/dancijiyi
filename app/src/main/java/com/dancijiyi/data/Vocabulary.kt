package com.dancijiyi.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 词库：一次导入产生一个词库，用来把来自同一文件的单词归为一组。
 *
 * 单词总数不落在本表，避免与 words 表不一致；由查询时统计。
 */
@Entity(
    tableName = "vocabulary",
    indices = [Index(value = ["importedAt"])],
)
data class Vocabulary(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,

    val name: String,

    val importedAt: Long = System.currentTimeMillis(),
)

/** 词库列表投影：词库基本信息 + 单词总数。 */
data class VocabularySummary(
    val id: Long,
    val name: String,
    val importedAt: Long,
    val wordCount: Int,
)

/** 由导入文件名推导词库名称。 */
object VocabularyName {

    const val FALLBACK = "导入词库"

    private val EXTENSIONS = listOf(".csv", ".txt", ".text")

    fun fromFileName(fileName: String?): String {
        val raw = fileName?.trim().orEmpty()
        if (raw.isEmpty()) return FALLBACK

        val lower = raw.lowercase()
        val extension = EXTENSIONS.firstOrNull { lower.endsWith(it) }
        val base = if (extension != null) raw.dropLast(extension.length) else raw
        return base.trim().ifEmpty { FALLBACK }
    }
}