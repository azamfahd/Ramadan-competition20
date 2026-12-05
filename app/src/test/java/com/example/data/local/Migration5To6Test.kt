package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.Migrations
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.QuestionAssignmentEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration5To6Test {

    private lateinit var context: Context
    private val dbName = "migration_5_6_test.db"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migrate from v5 to v6 preserves existing questions and validates Room schema`() = runTest {
        // 1. Create a real v5 SQLite database
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `teams` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `color` TEXT NOT NULL, `total_points` INTEGER NOT NULL DEFAULT 0)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `contestants` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `team_id` INTEGER NOT NULL, `display_number` INTEGER NOT NULL DEFAULT 1, `is_leader` INTEGER NOT NULL DEFAULT 0, `total_points` INTEGER NOT NULL DEFAULT 0, `is_active` INTEGER NOT NULL DEFAULT 1, FOREIGN KEY(`team_id`) REFERENCES `teams`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_contestants_team_id` ON `contestants` (`team_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `days` (`id` INTEGER NOT NULL, `title` TEXT NOT NULL, `status` TEXT NOT NULL DEFAULT 'pending', `current_section` INTEGER NOT NULL DEFAULT 1, `session_axis_id` INTEGER, `started_at` INTEGER, `finished_at` INTEGER, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `sections` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `type` TEXT NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `axes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `section_id` INTEGER NOT NULL, FOREIGN KEY(`section_id`) REFERENCES `sections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_axes_section_id` ON `axes` (`section_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `questions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `section_id` INTEGER NOT NULL, `axis_id` INTEGER, `text` TEXT NOT NULL, `answer` TEXT NOT NULL, `options` TEXT NOT NULL, `difficulty` INTEGER NOT NULL DEFAULT 1, `points` INTEGER NOT NULL DEFAULT 1, `is_used` INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(`section_id`) REFERENCES `sections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_questions_section_id` ON `questions` (`section_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_questions_axis_id` ON `questions` (`axis_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `session_answers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day_id` INTEGER NOT NULL, `section_id` INTEGER NOT NULL, `question_id` INTEGER NOT NULL, `team_id` INTEGER, `contestant_id` INTEGER, `is_correct` INTEGER NOT NULL, `points_awarded` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, FOREIGN KEY(`day_id`) REFERENCES `days`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`section_id`) REFERENCES `sections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_session_answers_day_id` ON `session_answers` (`day_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_session_answers_section_id` ON `session_answers` (`section_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_session_answers_team_id` ON `session_answers` (`team_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_session_answers_contestant_id` ON `session_answers` (`contestant_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `score_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day_id` INTEGER NOT NULL, `section_id` INTEGER NOT NULL, `team_id` INTEGER, `contestant_id` INTEGER, `delta` INTEGER NOT NULL, `reason` TEXT NOT NULL, `related_answer_id` INTEGER, `is_reversed` INTEGER NOT NULL DEFAULT 0, `created_at` INTEGER NOT NULL, FOREIGN KEY(`day_id`) REFERENCES `days`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`team_id`) REFERENCES `teams`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`contestant_id`) REFERENCES `contestants`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_score_transactions_day_id` ON `score_transactions` (`day_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_score_transactions_team_id` ON `score_transactions` (`team_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_score_transactions_contestant_id` ON `score_transactions` (`contestant_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `transfers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day_id` INTEGER NOT NULL, `section_id` INTEGER NOT NULL, `from_team_id` INTEGER NOT NULL, `to_team_id` INTEGER NOT NULL, `points` INTEGER NOT NULL, `reason` TEXT NOT NULL, `related_answer_id` INTEGER, `created_at` INTEGER NOT NULL, FOREIGN KEY(`day_id`) REFERENCES `days`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`from_team_id`) REFERENCES `teams`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`to_team_id`) REFERENCES `teams`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_day_id` ON `transfers` (`day_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_from_team_id` ON `transfers` (`from_team_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_to_team_id` ON `transfers` (`to_team_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `order_submissions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day_id` INTEGER NOT NULL, `section_id` INTEGER NOT NULL, `team_id` INTEGER NOT NULL, `submitted_order` TEXT NOT NULL, `is_correct` INTEGER NOT NULL, `rank` INTEGER NOT NULL, `points_awarded` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, FOREIGN KEY(`day_id`) REFERENCES `days`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`team_id`) REFERENCES `teams`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_order_submissions_day_id` ON `order_submissions` (`day_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_order_submissions_team_id` ON `order_submissions` (`team_id`)")

                    // Seed legacy rows
                    db.execSQL("INSERT INTO sections (id, name, description, type) VALUES (1, 'الجماعية', 'محاور', 'COLLECTIVE')")
                    db.execSQL("INSERT INTO sections (id, name, description, type) VALUES (7, 'المستقبلية 7', 'قريباً', 'SPEED')")
                    db.execSQL("INSERT INTO sections (id, name, description, type) VALUES (8, 'المستقبلية 8', 'قريباً', 'QURAN_COLLECTIVE')")
                    db.execSQL("INSERT INTO sections (id, name, description, type) VALUES (9, 'المستقبلية 9', 'قريباً', 'FINAL')")
                    db.execSQL("INSERT INTO questions (id, section_id, text, answer, options, difficulty, points, is_used) VALUES (1, 1, 'سؤال قديم محفوظ', 'جواب قديم', '[]', 2, 3, 0)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        FrameworkSQLiteOpenHelperFactory().create(helperConfig).use { helper ->
            helper.writableDatabase.close()
        }

        // 2. Open with Room v6 and MIGRATION_5_6 (validates every column/index/FK)
        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()

        try {
            val q1 = migratedDb.questionDao().getById(1)!!
            assertEquals("سؤال قديم محفوظ", q1.text)
            assertEquals("DIRECT", q1.questionType)
            assertEquals("منوعات", q1.category)
            assertFalse(q1.isArchived)

            val sections = migratedDb.sectionDao().observeAll().first()
            assertEquals("السؤال المشترك والسرعة", sections.first { it.id == 7 }.name)
            assertEquals("الفقرة القرآنية", sections.first { it.id == 8 }.name)
            assertEquals("الفقرة الختامية المفتوحة", sections.first { it.id == 9 }.name)

            migratedDb.dayDao().insertAll(listOf(DayEntity(id = 1, title = "اليوم 1")))
            migratedDb.questionAssignmentDao().insert(
                QuestionAssignmentEntity(dayId = 1, sectionId = 1, questionId = 1, sequenceOrder = 1)
            )
            assertEquals(1, migratedDb.questionAssignmentDao().observeByDay(1).first().size)

            migratedDb.auditLogDao().insert(
                AuditLogEntity(operation = "TEST", entityType = "migration", entityId = "6", details = "ok")
            )
            assertTrue(migratedDb.auditLogDao().observeRecent(10).first().isNotEmpty())
        } finally {
            migratedDb.close()
        }
    }
}
