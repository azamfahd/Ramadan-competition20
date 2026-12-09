package com.example.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE contestants ADD COLUMN display_number INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE contestants ADD COLUMN is_leader INTEGER NOT NULL DEFAULT 0")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE questions ADD COLUMN difficulty INTEGER NOT NULL DEFAULT 1")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE days ADD COLUMN current_section INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE days ADD COLUMN session_axis_id INTEGER DEFAULT NULL")
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE transfers ADD COLUMN related_answer_id INTEGER DEFAULT NULL")
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE questions ADD COLUMN question_type TEXT NOT NULL DEFAULT 'DIRECT'")
            db.execSQL("ALTER TABLE questions ADD COLUMN category TEXT NOT NULL DEFAULT 'منوعات'")
            db.execSQL("ALTER TABLE questions ADD COLUMN correct_option_index INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE questions ADD COLUMN required_letter TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE questions ADD COLUMN surah_name TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE questions ADD COLUMN ayah_number TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE questions ADD COLUMN explanation TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE questions ADD COLUMN source_reference TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE questions ADD COLUMN is_archived INTEGER NOT NULL DEFAULT 0")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS question_assignments (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    day_id INTEGER NOT NULL,
                    section_id INTEGER NOT NULL,
                    question_id INTEGER NOT NULL,
                    sequence_order INTEGER NOT NULL DEFAULT 0,
                    is_reserve INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY(day_id) REFERENCES days(id) ON DELETE CASCADE,
                    FOREIGN KEY(section_id) REFERENCES sections(id) ON DELETE CASCADE,
                    FOREIGN KEY(question_id) REFERENCES questions(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_question_assignments_day_id ON question_assignments(day_id)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_question_assignments_section_id ON question_assignments(section_id)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_question_assignments_question_id ON question_assignments(question_id)")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_question_assignments_day_id_section_id_question_id ON question_assignments(day_id, section_id, question_id)"
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS audit_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    operation TEXT NOT NULL,
                    entity_type TEXT NOT NULL,
                    entity_id TEXT NOT NULL,
                    details TEXT NOT NULL,
                    created_at INTEGER NOT NULL
                )
                """.trimIndent()
            )

            db.execSQL(
                "UPDATE sections SET name = 'السؤال المشترك والسرعة', description = 'سؤال مشترك للفريقين أو تحدي السرعة' WHERE id = 7"
            )
            db.execSQL(
                "UPDATE sections SET name = 'الفقرة القرآنية', description = 'السؤال الجماعي القرآني وتحويل النقاط' WHERE id = 8"
            )
            db.execSQL(
                "UPDATE sections SET name = 'الفقرة الختامية المفتوحة', description = 'السؤال الختامي التحليلي وتقييم المعايير' WHERE id = 9"
            )
        }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE sections ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 1")
            db.execSQL("UPDATE sections SET sort_order = id")
            db.execSQL("ALTER TABLE sections ADD COLUMN is_enabled INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE sections ADD COLUMN participation_mode TEXT NOT NULL DEFAULT 'COLLECTIVE'")
            db.execSQL("ALTER TABLE sections ADD COLUMN correct_points INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE sections ADD COLUMN wrong_penalty INTEGER NOT NULL DEFAULT -1")
            db.execSQL("ALTER TABLE sections ADD COLUMN guide_text TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE sections ADD COLUMN requirements_text TEXT NOT NULL DEFAULT ''")

            com.example.domain.model.SectionDefaults.defaultSections.forEach { sec ->
                db.execSQL(
                    """
                    UPDATE sections SET
                        name = ?,
                        description = ?,
                        type = ?,
                        sort_order = ?,
                        is_enabled = ?,
                        participation_mode = ?,
                        correct_points = ?,
                        wrong_penalty = ?,
                        guide_text = ?,
                        requirements_text = ?
                    WHERE id = ?
                    """.trimIndent(),
                    arrayOf<Any>(
                        sec.name,
                        sec.description,
                        sec.type.name,
                        sec.sortOrder,
                        if (sec.isEnabled) 1 else 0,
                        sec.participationMode.name,
                        sec.correctPoints,
                        sec.wrongPenalty,
                        sec.guideText,
                        sec.requirementsText,
                        sec.id
                    )
                )
            }

            com.example.domain.model.SectionDefaults.section1Themes.forEach { themeName ->
                db.execSQL(
                    "INSERT INTO axes (name, section_id) SELECT ?, 1 WHERE NOT EXISTS (SELECT 1 FROM axes WHERE section_id = 1 AND name = ?)",
                    arrayOf<Any>(themeName, themeName)
                )
            }
        }
    }

    val ALL: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7
    )
}
