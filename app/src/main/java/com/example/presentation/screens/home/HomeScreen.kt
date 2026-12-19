package com.example.presentation.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.di.appViewModel
import com.example.domain.model.AccessRole
import com.example.domain.model.Section
import com.example.domain.model.Team
import com.example.domain.model.UserAccessSession
import com.example.presentation.common.components.AppButton
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.theme.EmeraldDeep
import com.example.presentation.theme.GoldLuminous
import com.example.presentation.theme.StepBlue
import com.example.presentation.theme.StepGreenBright
import com.example.presentation.theme.StepPlum
import com.example.presentation.theme.SuccessGreen
import com.example.presentation.theme.WarningAmber

@Composable
fun HomeScreen(
    onOpenDrawer: () -> Unit = {},
    onTeams: () -> Unit,
    onQuestions: () -> Unit,
    onDays: () -> Unit,
    onLeaderboard: () -> Unit,
    onSettings: () -> Unit,
    onStartDay: (Int) -> Unit,
    onPlanner: () -> Unit = {},
    onAnalytics: () -> Unit = {},
    onAudienceDisplay: () -> Unit = {},
    onLanHub: () -> Unit = {},
    onTeamClient: () -> Unit = {},
    onOwnerAdmin: () -> Unit = {},
    onSectionConfig: () -> Unit = {},
    onCompetitionGuide: () -> Unit = {},
    onSignOut: () -> Unit = {},
    userAccess: UserAccessSession = UserAccessSession.previewManager(),
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = appViewModel {
        HomeViewModel(
            getTeams = it.useCases.getTeams,
            getContestants = it.useCases.getContestants,
            getQuestions = it.useCases.getQuestions,
            getDays = it.useCases.getDays,
            getSections = it.useCases.getSections,
            plannerRepository = it.repositories.plannerRepository,
            getSettings = it.useCases.getSettings
        )
    }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.isLoading) {
        LoadingIndicator(modifier = modifier.fillMaxSize())
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .displayCutoutPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Bar with Drawer Menu Button & App Title
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_drawer_menu_button")
                            ) {
                                Icon(Icons.Filled.Menu, contentDescription = "القائمة الجانبية")
                            }
                            Column {
                                Text(
                                    text = state.settings.competitionName.ifBlank { "المسابقة الرمضانية" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = state.settings.organizerName.ifBlank { "لوحة التحكم الرئيسية" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (userAccess.uid != "preview" && userAccess.role.canOperateOwnerConsole && userAccess.pendingRequestsCount > 0) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.clickable { onOwnerAdmin() }
                            ) {
                                Text(
                                    text = "طلبات (${userAccess.pendingRequestsCount})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (userAccess.uid != "preview") {
                item {
                    RoleSessionHeaderCard(
                        userAccess = userAccess,
                        onOwnerAdmin = onOwnerAdmin,
                        onSignOut = onSignOut
                    )
                }
            }

            if (userAccess.role.canOperateOwnerConsole) {
                item {
                    val pendingBadge = userAccess.pendingRequestsCount
                    val title = if (pendingBadge > 0) {
                        "لوحة المالك • $pendingBadge طلب بانتظار التفعيل"
                    } else {
                        "لوحة المالك — طلبات التفعيل والمشتركين"
                    }
                    val subtitle = if (pendingBadge > 0) {
                        "اضغط لمراجعة الطلبات الجديدة وتحديد الصلاحية والمدة والموافقة أو الرفض"
                    } else {
                        "إدارة طلبات التفعيل، الصلاحيات، تمديد الاشتراكات، والتحكم بالمستخدمين"
                    }
                    DashboardTile(
                        title = title,
                        subtitle = subtitle,
                        icon = Icons.Filled.AdminPanelSettings,
                        accent = if (pendingBadge > 0) MaterialTheme.colorScheme.secondary else GoldLuminous,
                        onClick = onOwnerAdmin,
                        testTag = "home_owner_admin_tile",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (userAccess.role.canManageCompetition) {
                item {
                    HeroBanner(
                        competitionName = state.settings.competitionName,
                        organizerName = state.settings.organizerName,
                        hijriYear = state.settings.hijriYear,
                        activeDayId = state.activeDayId,
                        completedDays = state.completedDaysCount,
                        onSettings = onSettings,
                        onStartDay = { onStartDay(state.activeDayId) }
                    )
                }

                item {
                    QuickStartStepsSection(
                        teamsCount = state.teams.size,
                        contestantCount = state.contestantCount,
                        questionCount = state.questionCount,
                        preparedDaysCount = state.preparedDaysCount,
                        activeDayId = state.activeDayId,
                        onAddTeams = onTeams,
                        onQuestionBank = onQuestions,
                        onDistributeQuestions = onPlanner,
                        onStartCompetition = { onStartDay(state.activeDayId) }
                    )
                }

                item {
                    LiveScoreboardCard(
                        teams = state.teams,
                        onViewLeaderboard = onLeaderboard
                    )
                }

                item {
                    QuickStatsRow(
                        contestantCount = state.contestantCount,
                        questionCount = state.questionCount,
                        completedDays = state.completedDaysCount,
                        sectionCount = state.sections.count { it.isEnabled }.takeIf { it > 0 } ?: state.sections.size
                    )
                }

                item {
                    ReadinessProgressCard(
                        preparedDaysCount = state.preparedDaysCount,
                        totalAssignedQuestions = state.totalAssignedQuestions,
                        onOpenPlanner = onPlanner
                    )
                }

                // Group 2: Administration & Schedule (متابعة أيام المسابقة)
                item {
                    Text(
                        text = "📅 متابعة أيام المسابقة",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }

                item {
                    DashboardTile(
                        title = "أيام رمضان (${state.completedDaysCount} / 30 يوماً)",
                        subtitle = "استعراض جميع الأيام، الجلسات المكتملة، والملخصات",
                        icon = Icons.Filled.CalendarMonth,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onDays,
                        testTag = "home_days_tile",
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Group 3: Results & Reports (النتائج والصدارة والتقارير)
                item {
                    Text(
                        text = "📊 النتائج والصدارة والتقارير",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardTile(
                            title = "لوحة الصدارة",
                            subtitle = "ترتيب الفرق والأفراد",
                            icon = Icons.Filled.EmojiEvents,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onLeaderboard,
                            testTag = "home_leaderboard_tile",
                            modifier = Modifier.weight(1f)
                        )
                        DashboardTile(
                            title = "الإحصائيات والتقارير",
                            subtitle = "الرسوم البيانية والتحليل",
                            icon = Icons.Filled.BarChart,
                            accent = MaterialTheme.colorScheme.tertiary,
                            onClick = onAnalytics,
                            testTag = "home_analytics_tile",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Group 4: Network & Displays (الشبكة والعرض الميداني)
                item {
                    Text(
                        text = "🌐 الشبكة والعرض الميداني",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DashboardTile(
                            title = "شاشة العرض الجماهيري",
                            subtitle = "عرض مباشر متزامن للجمهور والشاشات الخارجية",
                            icon = Icons.Filled.Cast,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onAudienceDisplay,
                            testTag = "home_audience_tile",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DashboardTile(
                                title = "البث المحلي والمباشر",
                                subtitle = "بث المشاهدين وأعضاء لجنة التحكيم",
                                icon = Icons.Filled.Wifi,
                                accent = MaterialTheme.colorScheme.primary,
                                onClick = onLanHub,
                                testTag = "home_lan_hub_tile",
                                modifier = Modifier.weight(1f)
                            )
                            DashboardTile(
                                title = "وضع رئيس الفريق",
                                subtitle = "حسابات رؤساء الفرق والجرس",
                                icon = Icons.Filled.Devices,
                                accent = MaterialTheme.colorScheme.tertiary,
                                onClick = onTeamClient,
                                testTag = "home_team_client_tile",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Group 5: Customization & System (التخصيص والنظام والدليل)
                item {
                    Text(
                        text = "🛠️ التخصيص والنظام والدليل",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardTile(
                            title = "تخصيص الفقرات",
                            subtitle = "الترتيب، فردي/جماعي، النقاط",
                            icon = Icons.Filled.Tune,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onSectionConfig,
                            testTag = "home_section_config_tile",
                            modifier = Modifier.weight(1f)
                        )
                        DashboardTile(
                            title = "دليل المسابقة",
                            subtitle = "شرح الفقرات والشروط",
                            icon = Icons.Filled.MenuBook,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onCompetitionGuide,
                            testTag = "home_guide_tile",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    val activeCount = state.sections.count { it.isEnabled }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الفقرات المعتمدة ($activeCount/${state.sections.size})",
                            style = MaterialTheme.typography.titleLarge
                        )
                        TextButton(
                            onClick = onSectionConfig,
                            modifier = Modifier.testTag("home_customize_sections_link")
                        ) {
                            Text("تخصيص الترتيب")
                        }
                    }
                }

                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.sections, key = { it.id }) { section ->
                            SectionPreviewChip(
                                section = section,
                                onClick = { onStartDay(state.activeDayId) }
                            )
                        }
                    }
                }

                item {
                    ArchitectureStatusCard()
                }
            } else {
                item {
                    ParticipantRoleDashboard(
                        userAccess = userAccess,
                        onAudienceDisplay = onAudienceDisplay,
                        onLeaderboard = onLeaderboard,
                        onCompetitionGuide = onCompetitionGuide,
                        onSettings = onSettings
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBanner(
    competitionName: String,
    organizerName: String,
    hijriYear: String,
    activeDayId: Int,
    completedDays: Int,
    onSettings: () -> Unit,
    onStartDay: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(242.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_ramadan_banner),
                contentDescription = "خلفية المسابقة الرمضانية",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                EmeraldDeep.copy(alpha = 0.55f),
                                EmeraldDeep.copy(alpha = 0.90f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = GoldLuminous.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "موسم $hijriYear • اليوم $activeDayId من 30",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldLuminous,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = competitionName.ifBlank { "المسابقة الرمضانية" },
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (organizerName.isNotBlank()) {
                            Text(
                                text = "إعداد: $organizerName • لعام $hijriYear",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldLuminous.copy(alpha = 0.92f)
                            )
                        }
                    }
                    IconButton(
                        onClick = onSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "الإعدادات",
                            tint = Color.White
                        )
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "التقدم العام في الشهر",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "$completedDays / 30",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldLuminous
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (completedDays / 30f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = GoldLuminous,
                        trackColor = Color.White.copy(alpha = 0.2f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    AppButton(
                        text = "إدارة جلسة اليوم $activeDayId",
                        icon = Icons.Filled.PlayArrow,
                        onClick = onStartDay,
                        testTag = "home_start_day_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveScoreboardCard(
    teams: List<Team>,
    onViewLeaderboard: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onViewLeaderboard)
            .testTag("home_scoreboard_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "النتيجة المباشرة للفرق",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "عرض الترتيب",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                teams.take(2).forEach { team ->
                    val color = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small,
                        color = color.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, color.copy(alpha = 0.28f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = team.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = color,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${team.totalPoints}",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "نقطة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStatsRow(
    contestantCount: Int,
    questionCount: Int,
    completedDays: Int,
    sectionCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatPill("المتسابقون", "$contestantCount", Modifier.weight(1f))
        StatPill("الأسئلة", "$questionCount", Modifier.weight(1f))
        StatPill("الفقرات", "$sectionCount", Modifier.weight(1f))
        StatPill("أيام منجزة", "$completedDays", Modifier.weight(1f))
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DashboardTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickStartStepsSection(
    teamsCount: Int,
    contestantCount: Int,
    questionCount: Int,
    preparedDaysCount: Int,
    activeDayId: Int,
    onAddTeams: () -> Unit,
    onQuestionBank: () -> Unit,
    onDistributeQuestions: () -> Unit,
    onStartCompetition: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "خطوات تجهيز وبدء المسابقة",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "اتبع الخطوات المرقّمة بالترتيب لتجهيز مسابقتك وتشغيلها بكل سهولة",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Steps 1 & 2 side by side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NumberedStepShortcutCard(
                stepNumber = 1,
                stepHint = "الخطوة الأولى",
                title = "إضافة الفرق",
                subtitle = "$teamsCount فرق • $contestantCount متسابق",
                icon = Icons.Filled.Groups,
                accent = StepBlue,
                isCompleted = teamsCount >= 2 && contestantCount > 0,
                onClick = onAddTeams,
                testTag = "home_teams_tile",
                modifier = Modifier.weight(1f)
            )
            NumberedStepShortcutCard(
                stepNumber = 2,
                stepHint = "الخطوة الثانية",
                title = "بنك الأسئلة",
                subtitle = "$questionCount سؤال جاهز",
                icon = Icons.Filled.Quiz,
                accent = WarningAmber,
                isCompleted = questionCount > 0,
                onClick = onQuestionBank,
                testTag = "home_questions_tile",
                modifier = Modifier.weight(1f)
            )
        }

        // Step 3 full width
        NumberedStepWideCard(
            stepNumber = 3,
            stepHint = "الخطوة الثالثة",
            title = "توزيع الأسئلة على الأيام",
            subtitle = "المخطط الشهري الذكي • $preparedDaysCount / 30 يوماً جاهزاً",
            icon = Icons.Filled.EventNote,
            accent = StepPlum,
            isCompleted = preparedDaysCount > 0,
            onClick = onDistributeQuestions,
            testTag = "home_planner_tile"
        )

        // Step 4 standout vibrant GREEN Start Competition CTA
        StartCompetitionStepCard(
            activeDayId = activeDayId,
            onClick = onStartCompetition,
            testTag = "home_step4_start_competition_button"
        )
    }
}

@Composable
private fun NumberedStepShortcutCard(
    stepNumber: Int,
    stepHint: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isCompleted: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.09f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Bold numbered circle badge
                Surface(
                    shape = CircleShape,
                    color = accent,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "$stepNumber",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "جاهز",
                        tint = SuccessGreen,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(20.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stepHint,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NumberedStepWideCard(
    stepNumber: Int,
    stepHint: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isCompleted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.09f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accent,
                shadowElevation = 2.dp,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$stepNumber",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stepHint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "موزّع",
                            tint = SuccessGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun StartCompetitionStepCard(
    activeDayId: Int,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.5.dp, GoldLuminous.copy(alpha = 0.55f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(SuccessGreen, StepGreenBright, EmeraldDeep)
                    )
                )
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "4",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = SuccessGreen
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "الخطوة الرابعة • انطلق الآن",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldLuminous
                    )
                    Text(
                        text = "بدء المسابقة",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "إدارة جلسة اليوم $activeDayId والبث المباشر للجمهور",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "بدء المسابقة",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionPreviewChip(section: Section, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("home_section_chip_${section.id}"),
        shape = MaterialTheme.shapes.medium,
        color = if (section.isEnabled) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            1.dp,
            if (section.isEnabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (section.isEnabled) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier.size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${section.sortOrder}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (section.isEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            Column {
                Text(
                    text = section.name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
                Text(
                    text = if (section.isEnabled) {
                        "${section.participationMode.labelAr} • +${section.correctPoints}"
                    } else {
                        "معطلة مؤقتاً"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReadinessProgressCard(
    preparedDaysCount: Int,
    totalAssignedQuestions: Int,
    onOpenPlanner: () -> Unit
) {
    val ratio = (preparedDaysCount / 30f).coerceIn(0f, 1f)
    val percent = ((preparedDaysCount * 100) / 30).coerceIn(0, 100)
    Card(
        onClick = onOpenPlanner,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_readiness_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "مؤشر جاهزية الشهر (30 يوماً)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$preparedDaysCount / 30 يوماً ($percent%)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(MaterialTheme.shapes.small)
            )
            Text(
                text = if (preparedDaysCount >= 30) {
                    "ممتاز! جميع أيام الشهر مغطاة بـ $totalAssignedQuestions سؤالاً."
                } else if (totalAssignedQuestions > 0) {
                    "$totalAssignedQuestions سؤال موزع حتى الآن • اضغط لإكمال تجهيز الأيام المتبقية."
                } else {
                    "لم يتم توزيع أسئلة على الأيام بعد • اضغط لفتح المخطط الشهري والتوزيع الذكي."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ArchitectureStatusCard() {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Layers,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "المنصة المتكاملة لإدارة المسابقات الرمضانية",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "9 فقرات كاملة • الفقرة القرآنية • الاستيراد الذكي • المخطط الشهري • الإحصائيات",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RoleSessionHeaderCard(
    userAccess: UserAccessSession,
    onOwnerAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val isLocalTrial = userAccess.uid == com.example.data.preferences.LocalTrialState.LOCAL_TRIAL_UID
    val remaining = userAccess.remainingDaysAt(System.currentTimeMillis())
    val validityText = when {
        userAccess.role == AccessRole.OWNER -> "حساب المالك الكامل"
        userAccess.isTrial && remaining != null -> "تجربة مجانية • متبقي $remaining يوم"
        userAccess.isLifetime -> "صلاحية مفتوحة"
        remaining != null -> "متبقي $remaining يوم"
        else -> "اشتراك مفعل"
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_account_header")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (userAccess.role.canOperateOwnerConsole) {
                    Icons.Filled.AdminPanelSettings
                } else {
                    Icons.Filled.VerifiedUser
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = userAccess.displayName.ifBlank { userAccess.email },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${userAccess.role.titleAr} • $validityText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (userAccess.role.canOperateOwnerConsole) {
                OutlinedButton(
                    onClick = onOwnerAdmin,
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("home_account_owner_button")
                ) {
                    Text("إدارة الطلبات")
                }
            }
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .height(40.dp)
                    .testTag("home_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isLocalTrial) "تفعيل / دخول" else "خروج")
            }
        }
    }
}

@Composable
private fun ParticipantRoleDashboard(
    userAccess: UserAccessSession,
    onAudienceDisplay: () -> Unit,
    onLeaderboard: () -> Unit,
    onCompetitionGuide: () -> Unit,
    onSettings: () -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "صلاحيتك: ${userAccess.role.titleAr}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        if (userAccess.role == AccessRole.TEAM_LEADER) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "للدخول إلى شاشة جرس السرعة وإجابات فريقك، اضغط (خروج) ثم اختر تبويبة (رئيس الفريق) وأدخل رمز البث المحلي (LB-...) مع الاسم وكلمة المرور.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        DashboardTile(
            title = "شاشة العرض الجماهيري",
            subtitle = "متابعة البث المباشر للأسئلة والنتائج على الشاشة",
            icon = Icons.Filled.Cast,
            accent = MaterialTheme.colorScheme.secondary,
            onClick = onAudienceDisplay,
            testTag = "role_audience_tile",
            modifier = Modifier.fillMaxWidth()
        )
        DashboardTile(
            title = "لوحة الصدارة والنتائج",
            subtitle = "استعراض ترتيب الفرق والمتسابقين",
            icon = Icons.Filled.EmojiEvents,
            accent = MaterialTheme.colorScheme.tertiary,
            onClick = onLeaderboard,
            testTag = "role_leaderboard_tile",
            modifier = Modifier.fillMaxWidth()
        )
        DashboardTile(
            title = "دليل المسابقة والشروط",
            subtitle = "شرح الفقرات ونظام احتساب النقاط",
            icon = Icons.Filled.MenuBook,
            accent = MaterialTheme.colorScheme.primary,
            onClick = onCompetitionGuide,
            testTag = "role_guide_tile",
            modifier = Modifier.fillMaxWidth()
        )
        DashboardTile(
            title = "الإعدادات وحساب جوجل",
            subtitle = "المتابعة الاختيارية عبر حساب جوجل والتحقق من قاعدة البيانات والتحديثات",
            icon = Icons.Filled.Settings,
            accent = MaterialTheme.colorScheme.secondary,
            onClick = onSettings,
            testTag = "role_settings_tile",
            modifier = Modifier.fillMaxWidth()
        )
    }
}
