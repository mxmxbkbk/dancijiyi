package com.dancijiyi.data

import android.content.Context

/**
 * 轻量应用容器：为 ViewModel 提供进程级单例 Repository。
 */
object AppContainer {

    @Volatile
    private var repository: WordRepository? = null

    @Volatile
    private var studyRepository: StudyRecordRepository? = null

    @Volatile
    private var newWordRepository: NewWordRepository? = null

    @Volatile
    private var vocabularyRepository: VocabularyRepository? = null

    fun wordRepository(context: Context): WordRepository =
        repository ?: synchronized(this) {
            repository ?: WordRepository(
                AppDatabase.getInstance(context.applicationContext).wordDao(),
            ).also { repository = it }
        }

    fun studyRecordRepository(context: Context): StudyRecordRepository =
        studyRepository ?: synchronized(this) {
            studyRepository ?: StudyRecordRepository(
                AppDatabase.getInstance(context.applicationContext).studyRecordDao(),
            ).also { studyRepository = it }
        }

    fun newWordRepository(context: Context): NewWordRepository =
        newWordRepository ?: synchronized(this) {
            newWordRepository ?: NewWordRepository(
                AppDatabase.getInstance(context.applicationContext).newWordDao(),
            ).also { newWordRepository = it }
        }

    fun vocabularyRepository(context: Context): VocabularyRepository =
        vocabularyRepository ?: synchronized(this) {
            vocabularyRepository ?: AppDatabase.getInstance(context.applicationContext).let { db ->
                VocabularyRepository(
                    database = db,
                    vocabularyDao = db.vocabularyDao(),
                    wordDao = db.wordDao(),
                )
            }.also { vocabularyRepository = it }
        }
}