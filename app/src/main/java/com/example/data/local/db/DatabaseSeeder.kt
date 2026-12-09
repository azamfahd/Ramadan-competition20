package com.example.data.local.db

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.model.SectionDefaults

class DatabaseSeeder : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)

        // 1. الفريقان الافتراضيان
        db.execSQL("INSERT INTO teams (id, name, color, total_points) VALUES (1, 'فريق الهلال', '#0B6E4F', 0)")
        db.execSQL("INSERT INTO teams (id, name, color, total_points) VALUES (2, 'فريق النور', '#B8860B', 0)")

        // 2. الفقرات التسع حسب خطة المسابقة الرمضانية (إعداد حمزة الفهيدي)
        SectionDefaults.defaultSections.forEach { sec ->
            db.execSQL(
                """
                INSERT INTO sections (
                    id, name, description, type, sort_order, is_enabled,
                    participation_mode, correct_points, wrong_penalty, guide_text, requirements_text
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any>(
                    sec.id,
                    sec.name,
                    sec.description,
                    sec.type.name,
                    sec.sortOrder,
                    if (sec.isEnabled) 1 else 0,
                    sec.participationMode.name,
                    sec.correctPoints,
                    sec.wrongPenalty,
                    sec.guideText,
                    sec.requirementsText
                )
            )
        }

        // 3. الأيام 1..30
        for (i in 1..30) {
            db.execSQL(
                "INSERT INTO days (id, title, status) VALUES (?, ?, 'pending')",
                arrayOf<Any>(i, "اليوم $i من رمضان")
            )
        }

        // 4. المحاور الخمسة للفقرة الأولى (إسلاميات، إجابة تبدأ بحرف، منوعات، تاريخ، اليمن)
        SectionDefaults.section1Themes.forEachIndexed { index, themeName ->
            db.execSQL(
                "INSERT INTO axes (id, name, section_id) VALUES (?, ?, 1)",
                arrayOf<Any>(index + 1, themeName)
            )
        }

        // 5. متسابقون افتراضيون للبداية السريعة (قابلة للتعديل إلى 12 أو 14 متسابقاً)
        db.execSQL("INSERT INTO contestants (name, team_id, display_number, is_leader, total_points, is_active) VALUES ('أحمد محمد', 1, 1, 1, 0, 1)")
        db.execSQL("INSERT INTO contestants (name, team_id, display_number, is_leader, total_points, is_active) VALUES ('عمر خالد', 1, 2, 0, 0, 1)")
        db.execSQL("INSERT INTO contestants (name, team_id, display_number, is_leader, total_points, is_active) VALUES ('يوسف علي', 2, 1, 1, 0, 1)")
        db.execSQL("INSERT INTO contestants (name, team_id, display_number, is_leader, total_points, is_active) VALUES ('سعد عبدالله', 2, 2, 0, 0, 1)")

        // 6. أسئلة الفقرة 1 (سؤالان مختلفان رقم 1 و 2 لكل محور من المحاور الخمسة = 10 أسئلة)
        // المحور 1: إسلاميات
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 1, 'ما هي السورة التي تُسمى قلب القرآن؟', 'سورة يس', '[]', 1, 2, 0, 'DIRECT', 'إسلاميات')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 1, 'ما هي أطول سورة في القرآن الكريم؟', 'سورة البقرة', '[]', 1, 2, 0, 'DIRECT', 'إسلاميات')"
        )
        // المحور 2: إجابة تبدأ بحرف
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, required_letter) VALUES (1, 2, 'نبيّ أرسله الله إلى قوم ثمود وناقته آية؟ (يبدأ بحرف ص)', 'صالح عليه السلام', '[]', 1, 2, 0, 'LETTER', 'أسئلة الحروف', 'ص')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, required_letter) VALUES (1, 2, 'أول خليفة للمسلمين بعد رسول الله ﷺ؟ (يبدأ بحرف أ)', 'أبو بكر الصديق', '[]', 1, 2, 0, 'LETTER', 'أسئلة الحروف', 'أ')"
        )
        // المحور 3: منوعات
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 3, 'ما هو الكوكب الذي يُعرف بالكوكب الأحمر؟', 'المريخ', '[]', 1, 2, 0, 'DIRECT', 'منوعات')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 3, 'كم عدد القارات في العالم؟', '7 قارات', '[]', 1, 2, 0, 'DIRECT', 'منوعات')"
        )
        // المحور 4: تاريخ
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 4, 'في أي سنة هجرية كانت غزوة بدر الكبرى؟', 'السنة الثانية للهجرة', '[]', 1, 2, 0, 'DIRECT', 'تاريخ')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 4, 'من هو القائد المسلم الذي فتح بيت المقدس في عهد الصليبيين؟', 'صلاح الدين الأيوبي', '[]', 1, 2, 0, 'DIRECT', 'تاريخ')"
        )
        // المحور 5: اليمن
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 5, 'في أي مدينة يمنية يقع سد مأرب التاريخي؟', 'مأرب', '[]', 1, 2, 0, 'DIRECT', 'تاريخ اليمن')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (1, 5, 'ما هي المدينة اليمنية التي تُلقب بمدينة المآذن وكانت عاصمة الدولة الطاهرية؟', 'زبيد / جبلة (مدينة جبلة - ذي السفال)', '[]', 1, 2, 0, 'DIRECT', 'تاريخ اليمن')"
        )

        // 7. أسئلة الفقرة 2 (4 أنماط: حرف، 3 اختيارات، أمثال، قرآن)
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, required_letter) VALUES (2, NULL, 'سورة قصيرة تبدأ بحرف (ق) في الجزء الثلاثين أو السادس والعشرين؟', 'سورة ق أو قريش أو القارعة', '[]', 1, 1, 0, 'LETTER', 'أسئلة الحروف', 'ق')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, correct_option_index) VALUES (2, NULL, 'كم عدد أجزاء القرآن الكريم؟', '30 جزءاً', '[\"20 جزءاً\",\"30 جزءاً\",\"40 جزءاً\"]', 1, 1, 0, 'MCQ', 'قرآن كريم', 1)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (2, NULL, 'أكمل المثل العربي: الصبر مفتاح ...', 'الفرج', '[]', 1, 1, 0, 'DIRECT', 'أمثال')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, surah_name, ayah_number) VALUES (2, NULL, 'ما هي السورة التي نزلت كاملة في ليلة واحدة وشيعها سبعون ألف ملك؟', 'سورة الأنعام', '[]', 1, 1, 0, 'QURAN', 'قرآن كريم', 'الأنعام', 'كاملة')"
        )

        // 8. أسئلة الفقرة 3 (التخمين)
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (3, NULL, 'خمن: صحابي جليل لُقّب بأمين هذه الأمة؟', 'أبو عبيدة بن الجراح', '[]', 2, 1, 0, 'GUESSING', 'تخمين')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (3, NULL, 'خمن: مدينة عربية تُلقب بالشهباء وتشتهر بقلعتها التاريخية؟', 'حلب', '[]', 2, 1, 0, 'GUESSING', 'تخمين')"
        )

        // 9. أسئلة الفقرة 4 (جماعية المحاور وتبادل الدور — 4 اختيارات في إسلاميات وتاريخ ومنوعات)
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, correct_option_index) VALUES (4, NULL, 'من هو الصحابي الذي اهتز لموته عرش الرحمن؟', 'سعد بن معاذ رضي الله عنه', '[\"مصعب بن عمير\",\"سعد بن معاذ\",\"حمزة بن عبد المطلب\",\"جعفر بن أبي طالب\"]', 2, 1, 0, 'MCQ', 'إسلاميات', 1)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, correct_option_index) VALUES (4, NULL, 'من هو مؤلف كتاب المقدمة الشهير في علم الاجتماع والتاريخ؟', 'ابن خلدون', '[\"ابن بطوطة\",\"المسعودي\",\"ابن خلدون\",\"الطبري\"]', 2, 1, 0, 'MCQ', 'تاريخ', 2)"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, correct_option_index) VALUES (4, NULL, 'ما هو أطول نهر في قارة أفريقيا والعالم؟', 'نهر النيل', '[\"نهر الأمازون\",\"نهر النيل\",\"نهر دجلة\",\"نهر الكونغو\"]', 1, 1, 0, 'MCQ', 'منوعات', 1)"
        )

        // 10. أسئلة الفقرة 5 (صح أم خطأ — 5 أسئلة سريعة يومية)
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
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (5, NULL, 'غزوة تبوك وقعت في السنة التاسعة للهجرة.', 'صح', '[\"صح\",\"خطأ\"]', 1, 1, 0, 'TRUE_FALSE', 'صح أم خطأ')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (5, NULL, 'أول مسجد بُني في الإسلام هو المسجد النبوي.', 'خطأ (مسجد قباء)', '[\"صح\",\"خطأ\"]', 1, 1, 0, 'TRUE_FALSE', 'صح أم خطأ')"
        )

        // 11. فقرات 6..9
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (6, NULL, 'رتب الخلفاء والغزوات والأحداث العشرة التالية زمنياً من الأقدم إلى الأحدث.', 'الهجرة ← بدر ← أحد ← الخندق ← الحديبية ← خيبر ← فتح مكة ← حنين ← تبوك ← حجة الوداع', '[\"الهجرة النبوية\",\"غزوة بدر\",\"غزوة أحد\",\"غزوة الخندق\",\"صلح الحديبية\",\"فتح خيبر\",\"فتح مكة\",\"غزوة حنين\",\"غزوة تبوك\",\"حجة الوداع\"]', 2, 5, 0, 'ORDERING', 'ترتيب')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category) VALUES (7, NULL, 'اذكر أركان الإسلام الخمسة بالترتيب كما وردت في الحديث النبوي.', 'الشهادتان، إقام الصلاة، إيتاء الزكاة، صوم رمضان، حج البيت لمن استطاع إليه سبيلاً', '[]', 1, 5, 0, 'SHARED', 'إسلاميات')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, surah_name, ayah_number, explanation) VALUES (8, NULL, 'استدل بآية قرآنية تذكر فرضية الصيام والحكمة منه (التقوى).', 'يَا أَيُّهَا الَّذِينَ آمَنُوا كُتِبَ عَلَيْكُمُ الصِّيَامُ كَمَا كُتِبَ عَلَى الَّذِينَ مِن قَبْلِكُمْ لَعَلَّكُمْ تَتَّقُونَ', '[]', 2, 4, 0, 'QURAN', 'قرآن كريم', 'البقرة', '183', 'تأسيس مشروعية الصيام في الإسلام')"
        )
        db.execSQL(
            "INSERT INTO questions (section_id, axis_id, text, answer, options, difficulty, points, is_used, question_type, category, explanation) VALUES (9, NULL, 'تحدث عن الدروس المستفادة من غزوة بدر الكبرى وأثرها في بناء المجتمع المسلم.', 'الشورى، التوكل مع الأخذ بالأسباب، الثبات، وحدة الصف، وحسن القيادة النبوية', '[]', 3, 10, 0, 'OPEN', 'السيرة النبوية', 'يُقيّم الفريق وفق شمول العناصر ودقة الاستدلال')"
        )
    }
}
