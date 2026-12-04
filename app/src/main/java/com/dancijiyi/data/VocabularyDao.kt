package com.dancijiyi.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VocabularyDao {

    /** 全部词库，最近导入的排在前面，并带上单词总数。 */
    @Query(
        """
        SELECT v.id AS id,
               v.name AS name,
               v.importedAt AS importedAt,
               (SELECT COUNT(*) FROM words w WHERE w.vocabularyId = v.id) AS wordCount
        FROM vocabulary v
        ORDER BY v.importedAt DESC, v.id DESC
        """,
    )
    fun observeAll(): Flow<List<VocabularySummary>>

    @Query("SELECT * FROM vocabulary WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<Vocabulary?>

    /** 该词库下的全部单词。 */
    @Query(
        """
        SELECT * FROM words
        WHERE vocabularyId = :vocabularyId
        ORDER BY word COLLATE NOCASE ASC, id ASC
        """,
    )
    fun observeWords(vocabularyId: Long): Flow<List<Word>>

    @Query("SELECT COUNT(*) FROM words WHERE vocabularyId = :vocabularyId")
    fun observeWordCount(vocabularyId: Long): Flow<Int>

    @Insert
    suspend fun insert(vocabulary: Vocabulary): Long

    @Query("DELETE FROM words WHERE vocabularyId = :vocabularyId")
    suspend fun deleteWords(vocabularyId: Long): Int

    @Query("DELETE FROM vocabulary WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT COUNT(*) FROM vocabulary")
    suspend fun count(): Int
}