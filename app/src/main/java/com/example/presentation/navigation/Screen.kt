package com.example.presentation.navigation

sealed class Screen(val route: String) {
    // شاشات عامة
    data object Splash : Screen("splash")
    data object Home : Screen("home")

    // إدارة الفرق والمتسابقين
    data object Teams : Screen("teams")
    data object AddEditTeam : Screen("team/edit/{teamId}") {
        fun create(teamId: Int): String = "team/edit/$teamId"
    }
    data object Contestants : Screen("contestants/{teamId}") {
        fun create(teamId: Int): String = "contestants/$teamId"
    }
    data object AddEditContestant : Screen("contestant/edit?teamId={teamId}&contestantId={contestantId}") {
        fun create(teamId: Int, contestantId: Int? = null): String =
            if (contestantId == null) "contestant/edit?teamId=$teamId&contestantId=-1"
            else "contestant/edit?teamId=$teamId&contestantId=$contestantId"
    }

    // بنك الأسئلة والمخطط الشهري
    data object Questions : Screen("questions")
    data object AddEditQuestion : Screen("question/edit?questionId={questionId}") {
        fun create(questionId: Int? = null): String =
            if (questionId == null) "question/edit?questionId=-1" else "question/edit?questionId=$questionId"
    }
    data object ImportQuestions : Screen("questions/import")
    data object Planner : Screen("planner?dayId={dayId}") {
        fun create(dayId: Int? = null): String =
            if (dayId == null) "planner?dayId=-1" else "planner?dayId=$dayId"
    }

    // الأيام والجلسة والعرض الجماهيري
    data object Days : Screen("days")
    data object Session : Screen("session/{dayId}") {
        fun create(dayId: Int) = "session/$dayId"
    }
    data object DaySummary : Screen("session/{dayId}/summary") {
        fun create(dayId: Int): String = "session/$dayId/summary"
    }
    data object AudienceDisplay : Screen("display/audience")
    data object LanHub : Screen("display/lan_hub")
    data object TeamClient : Screen("display/team_client")

    // النتائج والإحصائيات والتصدير
    data object Leaderboard : Screen("leaderboard")
    data object DailyResults : Screen("results/daily/{dayId}") {
        fun create(dayId: Int): String = "results/daily/$dayId"
    }
    data object Analytics : Screen("results/analytics")
    data object Export : Screen("results/export")

    // الإعدادات والنسخ الاحتياطي وسجل التدقيق والدليل
    data object Settings : Screen("settings")
    data object SectionConfig : Screen("settings/sections")
    data object CompetitionGuide : Screen("settings/guide")
    data object Backup : Screen("settings/backup")
    data object AuditLog : Screen("settings/audit")

    // لوحة تحكم المالك
    data object OwnerAdmin : Screen("owner/admin")
}
