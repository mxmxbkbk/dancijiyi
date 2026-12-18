package com.dancijiyi.data

import android.content.Context
import com.dancijiyi.data.network.DictionaryRepository
import com.dancijiyi.data.network.RemoteWordListRepository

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

    @Volatile
    private var dictionaryRepository: DictionaryRepository? = null

    @Volatile
    private var remoteWordListRepository: RemoteWordListRepository? = null

    @Volatile
    private var reviewLogRepository: ReviewLogRepository? = null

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

    /** 在线查词（带本地缓存与离线降级）。 */
    fun dictionaryRepository(context: Context): DictionaryRepository =
        dictionaryRepository ?: synchronized(this) {
            dictionaryRepository ?: DictionaryRepository(
                AppDatabase.getInstance(context.applicationContext).lookupCacheDao(),
            ).also { dictionaryRepository = it }
        }

    /** 在线词库下载。 */
    fun remoteWordListRepository(context: Context): RemoteWordListRepository =
        remoteWordListRepository ?: synchronized(this) {
            remoteWordListRepository ?: RemoteWordListRepository()
                .also { remoteWordListRepository = it }
        }

    /** 复习日志（统计与错题）。 */
    fun reviewLogRepository(context: Context): ReviewLogRepository =
        reviewLogRepository ?: synchronized(this) {
            reviewLogRepository ?: ReviewLogRepository(
                AppDatabase.getInstance(context.applicationContext).reviewLogDao(),
            ).also { reviewLogRepository = it }
        }
}