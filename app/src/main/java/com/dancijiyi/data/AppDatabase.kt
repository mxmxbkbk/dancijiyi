package com.dancijiyi.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dancijiyi.data.network.LookupCache
import com.dancijiyi.data.network.LookupCacheDao

/** 新单词插入后自动补一条复习记录。 */
private const val STUDY_RECORD_TRIGGER_SQL = """
    CREATE TRIGGER IF NOT EXISTS trig_words_insert_study_record
    AFTER INSERT ON words
    BEGIN
        INSERT OR IGNORE INTO study_record (wordId, memoryLevel, nextReviewAt)
        VALUES (NEW.id, 0, NEW.reviewAt);
    END
"""

/** 为缺少复习记录的单词回填（等级 0，沿用单词的 reviewAt）。 */
private const val BACKFILL_STUDY_RECORD_SQL = """
    INSERT OR IGNORE INTO study_record (wordId, memoryLevel, nextReviewAt)
    SELECT id, 0, reviewAt FROM words
"""

@Database(
    entities = [Word::class, StudyRecord::class, Vocabulary::class, LookupCache::class, ReviewLog::class],
    version = 6,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun wordDao(): WordDao

    abstract fun studyRecordDao(): StudyRecordDao

    abstract fun newWordDao(): NewWordDao

    abstract fun vocabularyDao(): VocabularyDao

    abstract fun lookupCacheDao(): LookupCacheDao

    abstract fun reviewLogDao(): ReviewLogDao

    companion object {
        private const val DATABASE_NAME = "dancijiyi.db"

        /**
         * 触发器只在数据库打开时确保存在。
         *
         * 不再每次启动都执行全量回填：v1→v2 迁移已回填过历史数据，
         * 之后的单词由触发器自动补记录，避免冷启动全表扫描。
         */
        internal val STUDY_RECORD_CALLBACK = object : RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                db.execSQL(STUDY_RECORD_TRIGGER_SQL)
            }
        }

        /**
         * v1 -> v2：新增 study_record 表，为已有单词回填复习记录，
         * 并注册触发器保证之后新增的单词自动拥有复习记录。
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_record` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `wordId` INTEGER NOT NULL,
                        `memoryLevel` INTEGER NOT NULL,
                        `nextReviewAt` INTEGER NOT NULL,
                        FOREIGN KEY(`wordId`) REFERENCES `words`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_study_record_wordId` " +
                        "ON `study_record` (`wordId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_study_record_nextReviewAt` " +
                        "ON `study_record` (`nextReviewAt`)",
                )
                db.execSQL(BACKFILL_STUDY_RECORD_SQL)
                db.execSQL(STUDY_RECORD_TRIGGER_SQL)
            }
        }

        /**
         * v2 -> v3：新增 vocabulary 表，并给 words 增加可空的 vocabularyId。
         *
         * 历史单词没有词库归属（vocabularyId 为 NULL），不出现在词库管理列表中。
         * 这里不使用外键约束：SQLite 无法通过 ALTER TABLE 追加外键，
         * 词库删除由 VocabularyRepository 在事务内先删单词再删词库。
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vocabulary` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `importedAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_vocabulary_importedAt` " +
                        "ON `vocabulary` (`importedAt`)",
                )
                db.execSQL("ALTER TABLE `words` ADD COLUMN `vocabularyId` INTEGER")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_words_vocabularyId` " +
                        "ON `words` (`vocabularyId`)",
                )
            }
        }

        /**
         * v3 -> v4：纯数据修复，表结构不变。
         *
         * 早期版本复习只更新 study_record，导致 words.reviewAt 与实际复习计划不一致，
         * 列表页「待复习」数量因此偏大。这里用 study_record 回填一次。
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    UPDATE words
                    SET reviewAt = (
                        SELECT s.nextReviewAt FROM study_record s WHERE s.wordId = words.id
                    )
                    WHERE EXISTS (
                        SELECT 1 FROM study_record s WHERE s.wordId = words.id
                    )
                    """.trimIndent(),
                )
            }
        }

        /**
         * v4 -> v5：纯数据修复，表结构不变。
         *
         * 早期版本复习只写 study_record，`words.memoryStage` 一直停留在 0，
         * 导致详情页把复习过的单词显示成「新词」。这里按等级回填一次（上限 5）。
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    UPDATE words
                    SET memoryStage = MIN(
                        (SELECT s.memoryLevel FROM study_record s WHERE s.wordId = words.id),
                        5
                    )
                    WHERE EXISTS (
                        SELECT 1 FROM study_record s WHERE s.wordId = words.id
                    )
                    """.trimIndent(),
                )
            }
        }

        /**
         * v5 -> v6：新增在线查词缓存表与复习日志表，已有数据保持不变。
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lookup_cache` (
                        `word` TEXT NOT NULL,
                        `payload` TEXT NOT NULL,
                        `fetchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`word`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `review_log` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `wordId` INTEGER NOT NULL,
                        `reviewedAt` INTEGER NOT NULL,
                        `correct` INTEGER NOT NULL,
                        `source` TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_review_log_reviewedAt` " +
                        "ON `review_log` (`reviewedAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_review_log_wordId` " +
                        "ON `review_log` (`wordId`)",
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .addCallback(STUDY_RECORD_CALLBACK)
                    .build()
                    .also { instance = it }
            }
    }
}
