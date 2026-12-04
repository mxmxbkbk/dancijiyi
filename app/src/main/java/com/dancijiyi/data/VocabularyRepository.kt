package com.dancijiyi.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

/**
 * 词库仓库：词库列表、词库内单词与删除。
 *
 * 删除词库时先删该词库下的单词，再删词库本身，两步在同一事务内完成；
 * 单词删除后，其 study_record 由外键级联清理。
 */
class VocabularyRepository(
    private val database: AppDatabase,
    private val vocabularyDao: VocabularyDao,
    private val wordDao: WordDao,
) {

    fun observeAll(): Flow<List<VocabularySummary>> = vocabularyDao.observeAll()

    fun observeById(id: Long): Flow<Vocabulary?> = vocabularyDao.observeById(id)

    fun observeWords(vocabularyId: Long): Flow<List<Word>> =
        vocabularyDao.observeWords(vocabularyId)

    fun observeWordCount(vocabularyId: Long): Flow<Int> =
        vocabularyDao.observeWordCount(vocabularyId)

    /** 创建词库并返回 id。 */
    suspend fun create(name: String, importedAt: Long = System.currentTimeMillis()): Long =
        vocabularyDao.insert(
            Vocabulary(
                name = name,
                importedAt = importedAt,
            ),
        )

    /** 向词库批量写入单词；冲突项返回 -1。 */
    suspend fun addWords(vocabularyId: Long, words: List<Word>): List<Long> =
        wordDao.insertAll(words.map { it.copy(vocabularyId = vocabularyId) })

    /**
     * 删除词库及其全部单词。
     *
     * @return 被删除的单词数量；词库本身不存在时返回 0。
     */
    suspend fun deleteVocabulary(vocabularyId: Long): Int = database.withTransaction {
        val removedWords = vocabularyDao.deleteWords(vocabularyId)
        val removedVocabulary = vocabularyDao.deleteById(vocabularyId)
        if (removedVocabulary == 0) 0 else removedWords
    }

    suspend fun deleteEmptyVocabulary(vocabularyId: Long): Int =
        database.withTransaction {
            if (vocabularyDao.deleteWords(vocabularyId) > 0) {
                0
            } else {
                vocabularyDao.deleteById(vocabularyId)
            }
        }

    suspend fun count(): Int = vocabularyDao.count()
}