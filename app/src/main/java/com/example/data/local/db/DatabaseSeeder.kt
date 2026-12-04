package com.example.data.local.db

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

class DatabaseSeeder : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)

        // 1. الفريقان الافتراضيان
        db.execSQL("INSERT INTO teams (id, name, color, total_points) VALUES (1, 'فريق الهلال', '#0B6E4F', 0)")
        db.execSQL("INSERT INTO teams (id, name, color, total_points) VALUES (2, 'فريق النور', '#B8860B', 0)")

        // 2. الفقرات التسع
        val sections = listOf(
            Triple(1, "الفقرة الجماعية", "COLLECTIVE" to "أسئلة جماعية لكل متسابقي الفريق"),
            Triple(2, "الفقرة الفردية", "INDIVIDUAL" to "تحدي فردي مباشر لكل متسابق"),
            Triple(3, "فقرة المحاور", "AXES" to "اختيار محور معرفي والإجابة عن أسئلته"),
            Triple(4, "الفقرة الخاصة", "SPECIAL" to "فقرة الأسئلة الاستراتيجية عالية النقاط"),
            Triple(5, "صح أم خطأ", "TRUE_FALSE" to "سلسلة أسئلة سريعة بنظام الصح والخطأ"),
            Triple(6, "فقرة الترتيب", "ORDERING" to "ترتيب الأحداث أو العناصر بشكل صحيح"),
            Triple(7, "فقرة السرعة", "SPEED" to "الأسرع في الإجابة يحصد النقاط"),
            Triple(8, "تحويل النقاط", "TRANSFER" to "تحدي تحويل واستثمار النقاط بين الفرق"),
            Triple(9, "الفقرة الختامية", "FINAL" to "الجولة الحاسمة لختام اليوم الرمضاني")
        )
        sections.forEach { (id, name, typeAndDesc) ->
            val (type, desc) = typeAndDesc
            db.execSQL(
                "INSERT INTO sections (id, name, description, type) VALUES (?, ?, ?, ?)",
                arrayOf<Any>(id, name, desc, type)
            )
        }

        // 3. الأيام 1..30
        for (i in 1..30) {
            db.execSQL(
                "INSERT INTO days (id, title, status) VALUES (?, ?, 'pending')",
                arrayOf<Any>(i, "اليوم $i من رمضان")
            )
        }

        // 4. محاور أولية للفقرة الأولى (الجماعية)
        db.execSQL("INSERT INTO axes (id, name, section_id) VALUES (1, 'القرآن وعلومه', 1)")
        db.execSQL("INSERT INTO axes (id, name, section_id) VALUES (2, 'السيرة النبوية', 1)")
        db.execSQL("INSERT INTO axes (id, name, section_id) VALUES (3, 'الفقه والعقيدة', 1)")
        db.execSQL("INSERT INTO axes (id, name, section_id) VALUES (4, 'الثقافة العامة', 1)")

        // 5. متسابقون افتراضيون للبداية السريعة
        db.execSQL("INSERT INTO contestants (name, team_id, display_number, is_leader, total_points, is_active) VALUES ('أحمد محمد', 1, 1, 1, 0, 1)")
        db.execSQL("INSERT INTO contestants (name, team_id, display_number, is_leader, total_points, is_active) VALUES ('عمر خالد', 1, 2, 0, 0, 1)")
        db.execSQL("INSERT INTO contestants (name, team_id, display_number, is_leader, total_points, is_active) VALUES ('يوسف علي', 2, 1, 1, 0, 1)")
        db.execSQL("INSERT INTO contestants (name, team_id, display_number, is_leader, total_points, is_active) VALUES ('سعد عبدالله', 2, 2, 0, 0, 1)")

        // 6. أسئلة نموذجية للبدء
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (1, 1, 'ما هي السورة التي تُسمى قلب القرآن؟', 'سورة يس', '[]', 1, 2, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (1, 1, 'ما هي أطول سورة في القرآن الكريم؟', 'سورة البقرة', '[]', 1, 2, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (1, 2, 'في أي سنة هجرية كانت غزوة بدر الكبرى؟', 'السنة الثانية للهجرة', '[]', 1, 2, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (1, 2, 'ما اسم الغار الذي كان يتعبد فيه النبي ﷺ قبل البعثة؟', 'غار حراء', '[]', 1, 2, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (2, NULL, 'كم عدد أجزاء القرآن الكريم؟', '30 جزءاً', '[]', 1, 1, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (3, NULL, 'من هو الصحابي الملقب بأمين هذه الأمة؟', 'أبو عبيدة بن الجراح', '[]', 2, 3, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (3, NULL, 'ما هي المدينة التي تُلقب بالشهباء؟', 'حلب', '[]', 2, 3, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (4, NULL, 'من هو مؤلف كتاب المقدمة الشهير في علم الاجتماع والتاريخ؟', 'ابن خلدون', '[]', 2, 5, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (4, NULL, 'ما هي الغزوة التي فُتحت فيها مكة المكرمة وفي أي سنة هجرية؟', 'فتح مكة في السنة الثامنة للهجرة', '[]', 2, 4, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (5, NULL, 'ليلة القدر خير من ألف شهر.', 'صح', '[\"صح\",\"خطأ\"]', 1, 1, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (5, NULL, 'عدد سور القرآن الكريم 115 سورة.', 'خطأ (114 سورة)', '[\"صح\",\"خطأ\"]', 1, 1, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (5, NULL, 'صيام يوم عاشوراء يكفّر السنة الماضية.', 'صح', '[\"صح\",\"خطأ\"]', 1, 1, 0)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used) VALUES (6, NULL, 'رتب الخلفاء الراشدين الأربعة زمنياً في تولي الخلافة.', 'أبو بكر الصديق ← عمر بن الخطاب ← عثمان بن عفان ← علي بن أبي طالب', '[]', 1, 5, 0)"
        )
    }
}
