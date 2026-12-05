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
            Triple(7, "السؤال المشترك والسرعة", "SPEED" to "سؤال مشترك للفريقين أو تحدي السرعة"),
            Triple(8, "الفقرة القرآنية", "QURAN_COLLECTIVE" to "السؤال الجماعي القرآني وتحويل النقاط"),
            Triple(9, "الفقرة الختامية المفتوحة", "FINAL" to "السؤال الختامي التحليلي وتقييم المعايير")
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

        // 6. أسئلة نموذجية شاملة للفقرات التسع
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 1, 'ما هي السورة التي تُسمى قلب القرآن؟', 'سورة يس', '[]', 1, 2, 0, 'DIRECT', 'قرآن كريم')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 1, 'ما هي أطول سورة في القرآن الكريم؟', 'سورة البقرة', '[]', 1, 2, 0, 'DIRECT', 'قرآن كريم')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, correct_option_index) VALUES (1, 2, 'في أي سنة هجرية كانت غزوة بدر الكبرى؟', 'السنة الثانية للهجرة', '[\"السنة الأولى للهجرة\",\"السنة الثانية للهجرة\",\"السنة الثالثة للهجرة\",\"السنة الرابعة للهجرة\"]', 1, 2, 0, 'MCQ', 'السيرة النبوية', 1)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 2, 'ما اسم الغار الذي كان يتعبد فيه النبي ﷺ قبل البعثة؟', 'غار حراء', '[]', 1, 2, 0, 'DIRECT', 'السيرة النبوية')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, correct_option_index) VALUES (2, NULL, 'كم عدد أجزاء القرآن الكريم؟', '30 جزءاً', '[\"20 جزءاً\",\"25 جزءاً\",\"30 جزءاً\",\"40 جزءاً\"]', 1, 1, 0, 'MCQ', 'قرآن كريم', 2)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (3, NULL, 'من هو الصحابي الملقب بأمين هذه الأمة؟', 'أبو عبيدة بن الجراح', '[]', 2, 3, 0, 'GUESSING', 'إسلاميات')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (3, NULL, 'ما هي المدينة التي تُلقب بالشهباء؟', 'حلب', '[]', 2, 3, 0, 'GUESSING', 'تاريخ')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (4, NULL, 'من هو مؤلف كتاب المقدمة الشهير في علم الاجتماع والتاريخ؟', 'ابن خلدون', '[]', 2, 5, 0, 'DIRECT', 'تاريخ')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (4, NULL, 'ما هي الغزوة التي فُتحت فيها مكة المكرمة وفي أي سنة هجرية؟', 'فتح مكة في السنة الثامنة للهجرة', '[]', 2, 4, 0, 'DIRECT', 'السيرة النبوية')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (5, NULL, 'ليلة القدر خير من ألف شهر.', 'صح', '[\"صح\",\"خطأ\"]', 1, 1, 0, 'TRUE_FALSE', 'صح أم خطأ')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (5, NULL, 'عدد سور القرآن الكريم 115 سورة.', 'خطأ (114 سورة)', '[\"صح\",\"خطأ\"]', 1, 1, 0, 'TRUE_FALSE', 'صح أم خطأ')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (5, NULL, 'صيام يوم عاشوراء يكفّر السنة الماضية.', 'صح', '[\"صح\",\"خطأ\"]', 1, 1, 0, 'TRUE_FALSE', 'صح أم خطأ')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (6, NULL, 'رتب الخلفاء الراشدين الأربعة زمنياً في تولي الخلافة.', 'أبو بكر الصديق ← عمر بن الخطاب ← عثمان بن عفان ← علي بن أبي طالب', '[\"أبو بكر الصديق\",\"عمر بن الخطاب\",\"عثمان بن عفان\",\"علي بن أبي طالب\"]', 1, 5, 0, 'ORDERING', 'تاريخ')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (7, NULL, 'اذكر أركان الإسلام الخمسة بالترتيب كما وردت في الحديث النبوي.', 'الشهادتان، إقام الصلاة، إيتاء الزكاة، صوم رمضان، حج البيت لمن استطاع إليه سبيلاً', '[]', 1, 5, 0, 'SHARED', 'إسلاميات')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, surah_name, ayah_number, explanation) VALUES (8, NULL, 'اذكر الآية الكريمة التي تذكر فرضية الصيام والحكمة منه (التقوى).', 'يَا أَيُّهَا الَّذِينَ آمَنُوا كُتِبَ عَلَيْكُمُ الصِّيَامُ كَمَا كُتِبَ عَلَى الَّذِينَ مِن قَبْلِكُمْ لَعَلَّكُمْ تَتَّقُونَ', '[]', 2, 4, 0, 'QURAN', 'قرآن كريم', 'البقرة', '183', 'تأسيس مشروعية الصيام في الإسلام')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, explanation) VALUES (9, NULL, 'تحدث عن الدروس المستفادة من غزوة بدر الكبرى وأثرها في بناء المجتمع المسلم.', 'الشورى، التوكل مع الأخذ بالأسباب، الثبات، وحدة الصف، وحسن القيادة النبوية', '[]', 3, 10, 0, 'OPEN', 'السيرة النبوية', 'يُقيّم الفريق وفق شمول العناصر ودقة الاستدلال')"
        )
    }
}
