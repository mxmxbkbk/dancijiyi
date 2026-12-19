package com.dancijiyi.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 数据层设备内测试：验证触发器、批量写回与错题聚合查询。
 *
 * 使用内存数据库，不依赖 App 的真实数据。
 */
@RunWith(AndroidJUnit4::class)
class StudyRecordDaoTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.STUDY_RECORD_CALLBACK)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insertWord(word: String, meaning: String = "释义"): Long =
        db.wordDao().insert(Word(word = word, meaning = meaning))

    @Test
    fun wordInsert_createsStudyRecordThroughTrigger() = runBlocking {
        val wordId = insertWord("trigger-check")

        assertEquals(0, db.studyRecordDao().levelOf(wordId))
    }

    @Test
    fun applySchedules_updatesEveryWordAndSyncsWordsTable() = runBlocking {
        val firstId = insertWord("batch-one")
        val secondId = insertWord("batch-two")

        val rows = db.studyRecordDao().applySchedules(
            listOf(
                StudyScheduleUpdate(firstId, 1, 1_000L, 1),
                StudyScheduleUpdate(secondId, 2, 2_000L, 2),
            ),
        )

        assertEquals(2, rows)
        val words = db.wordDao().getAll().associateBy { it.id }
        assertEquals(1_000L, words.getValue(firstId).reviewAt)
        assertEquals(1, words.getValue(firstId).memoryStage)
        assertEquals(2_000L, words.getValue(secondId).reviewAt)
        assertEquals(2, words.getValue(secondId).memoryStage)
        assertEquals(1, db.studyRecordDao().levelOf(firstId))
        assertEquals(2, db.studyRecordDao().levelOf(secondId))
    }

    @Test
    fun countMastered_onlyCountsMasteredWords() = runBlocking {
        insertWord("normal-word")
        db.wordDao().insert(Word(word = "mastered-word", meaning = "释义", mastered = true))

        assertEquals(1, db.wordDao().countMastered())
    }

    @Test
    fun markMastered_updatesOnceAndIsIdempotent() = runBlocking {
        val wordId = insertWord("from-widget")

        assertEquals(1, db.wordDao().markMastered(wordId))
        assertEquals(0, db.wordDao().markMastered(wordId))
        assertTrue(db.wordDao().getAll().first { it.id == wordId }.mastered)
    }

    @Test
    fun observeMistakes_aggregatesWrongLogsByWordAndLatestTime() = runBlocking {
        val firstId = insertWord("wrong-more")
        val secondId = insertWord("wrong-less")
        val dao = db.reviewLogDao()
        dao.insert(ReviewLog(wordId = firstId, reviewedAt = 1_000L, correct = false, source = "QUIZ"))
        dao.insert(ReviewLog(wordId = firstId, reviewedAt = 2_000L, correct = false, source = "REVIEW"))
        dao.insert(ReviewLog(wordId = firstId, reviewedAt = 3_000L, correct = true, source = "QUIZ"))
        dao.insert(ReviewLog(wordId = secondId, reviewedAt = 1_500L, correct = false, source = "QUIZ"))

        val mistakes = dao.observeMistakes().first()

        assertEquals(listOf(firstId, secondId), mistakes.map { it.wordId })
        assertEquals(2, mistakes.first { it.wordId == firstId }.wrongCount)
        assertEquals(2_000L, mistakes.first { it.wordId == firstId }.lastWrongAt)
        assertEquals(1, mistakes.first { it.wordId == secondId }.wrongCount)
        assertTrue(mistakes.none { it.wordId == firstId && it.wrongCount == 3 })
    }
}
