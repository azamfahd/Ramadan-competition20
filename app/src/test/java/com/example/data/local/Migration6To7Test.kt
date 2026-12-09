package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.Migrations
import com.example.domain.model.SectionDefaults
import com.example.domain.model.SectionParticipationMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration6To7Test {

    private lateinit var context: Context
    private val dbName = "migration_6_7_test.db"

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
    fun `migrate from v6 to v7 adds flexible section columns and seeds 5 section-1 axes`() = runTest {
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `teams` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `color` TEXT NOT NULL, `total_points` INTEGER NOT NULL DEFAULT 0)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `contestants` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `team_id` INTEGER NOT NULL, `display_number` INTEGER NOT NULL DEFAULT 1, `is_leader` INTEGER NOT NULL DEFAULT 0, `total_points` INTEGER NOT NULL DEFAULT 0, `is_active` INTEGER NOT NULL DEFAULT 1, FOREIGN KEY(`team_id`) REFERENCES `teams`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_contestants_team_id` ON `contestants` (`team_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `days` (`id` INTEGER NOT NULL, `title` TEXT NOT NULL, `status` TEXT NOT NULL DEFAULT 'pending', `current_section` INTEGER NOT NULL DEFAULT 1, `session_axis_id` INTEGER, `started_at` INTEGER, `finished_at` INTEGER, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `sections` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `type` TEXT NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `axes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `section_id` INTEGER NOT NULL, FOREIGN KEY(`section_id`) REFERENCES `sections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_axes_section_id` ON `axes` (`section_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `questions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `section_id` INTEGER NOT NULL, `axis_id` INTEGER, `text` TEXT NOT NULL, `answer` TEXT NOT NULL, `options` TEXT NOT NULL, `difficulty` INTEGER NOT NULL DEFAULT 1, `points` INTEGER NOT NULL DEFAULT 1, `is_used` INTEGER NOT NULL DEFAULT 0, `question_type` TEXT NOT NULL DEFAULT 'DIRECT', `category` TEXT NOT NULL DEFAULT 'منوعات', `correct_option_index` INTEGER, `required_letter` TEXT, `surah_name` TEXT, `ayah_number` TEXT, `explanation` TEXT, `source_reference` TEXT, `is_archived` INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(`section_id`) REFERENCES `sections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_questions_section_id` ON `questions` (`section_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_questions_axis_id` ON `questions` (`axis_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `question_assignments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day_id` INTEGER NOT NULL, `section_id` INTEGER NOT NULL, `question_id` INTEGER NOT NULL, `sequence_order` INTEGER NOT NULL DEFAULT 0, `is_reserve` INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(`day_id`) REFERENCES `days`(`id`) ON DELETE CASCADE, FOREIGN KEY(`section_id`) REFERENCES `sections`(`id`) ON DELETE CASCADE, FOREIGN KEY(`question_id`) REFERENCES `questions`(`id`) ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_question_assignments_day_id` ON `question_assignments` (`day_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_question_assignments_section_id` ON `question_assignments` (`section_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_question_assignments_question_id` ON `question_assignments` (`question_id`)")
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_question_assignments_day_id_section_id_question_id` ON `question_assignments` (`day_id`, `section_id`, `question_id`)")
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
                    db.execSQL("CREATE TABLE IF NOT EXISTS `audit_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `operation` TEXT NOT NULL, `entity_type` TEXT NOT NULL, `entity_id` TEXT NOT NULL, `details` TEXT NOT NULL, `created_at` INTEGER NOT NULL)")

                    (1..9).forEach { id ->
                        db.execSQL("INSERT INTO sections (id, name, description, type) VALUES ($id, 'فقرة $id', 'وصف', 'COLLECTIVE')")
                    }
                    // Pre-seed one existing theme to verify idempotency
                    db.execSQL("INSERT INTO axes (name, section_id) VALUES ('إسلاميات', 1)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        FrameworkSQLiteOpenHelperFactory().create(helperConfig).use { helper ->
            helper.writableDatabase.close()
        }

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()

        try {
            val sections = migratedDb.sectionDao().getAll()
            assertEquals(9, sections.size)
            val s1 = sections.first { it.id == 1 }
            assertEquals(1, s1.sortOrder)
            assertTrue(s1.isEnabled)
            assertEquals(SectionParticipationMode.COLLECTIVE.name, s1.participationMode)
            assertEquals(2, s1.correctPoints)
            assertEquals(-1, s1.wrongPenalty)
            assertTrue(s1.guideText.isNotBlank())
            assertTrue(s1.requirementsText.isNotBlank())

            val s2 = sections.first { it.id == 2 }
            assertEquals(SectionParticipationMode.INDIVIDUAL.name, s2.participationMode)

            val axes = migratedDb.axisDao().observeBySection(1).first()
            SectionDefaults.section1Themes.forEach { expectedTheme ->
                assertEquals(1, axes.count { it.name == expectedTheme })
            }
        } finally {
            migratedDb.close()
        }
    }
}
