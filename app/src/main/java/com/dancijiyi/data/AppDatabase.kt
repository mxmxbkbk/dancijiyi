package com.dancijiyi.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    entities = [Word::class, StudyRecord::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun wordDao(): WordDao

    abstract fun studyRecordDao(): StudyRecordDao

    abstract fun newWordDao(): NewWordDao

    /** 确保触发器与回填存在；新建库同样适用。 */
    internal fun ensureStudyRecordInfrastructure() {
        val database = openHelper.writableDatabase
        database.execSQL(STUDY_RECORD_TRIGGER_SQL)
        database.execSQL(BACKFILL_STUDY_RECORD_SQL)
    }

    companion object {
        private const val DATABASE_NAME = "dancijiyi.db"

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

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { database ->
                        database.ensureStudyRecordInfrastructure()
                        instance = database
                    }
            }
    }
}