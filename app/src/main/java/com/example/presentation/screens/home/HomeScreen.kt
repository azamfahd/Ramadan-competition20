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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.domain.model.Section
import com.example.domain.model.Team
import com.example.presentation.common.components.AppButton
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.theme.EmeraldDeep
import com.example.presentation.theme.GoldLuminous

@Composable
fun HomeScreen(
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
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = appViewModel {
        HomeViewModel(
            getTeams = it.useCases.getTeams,
            getContestants = it.useCases.getContestants,
            getQuestions = it.useCases.getQuestions,
            getDays = it.useCases.getDays,
            getSections = it.useCases.getSections,
            plannerRepository = it.repositories.plannerRepository
        )
    }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.isLoading) {
        LoadingIndicator(modifier = modifier.fillMaxSize())
        return
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                HeroBanner(
                    activeDayId = state.activeDayId,
                    completedDays = state.completedDaysCount,
                    onSettings = onSettings,
                    onStartDay = { onStartDay(state.activeDayId) }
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
                    sectionCount = state.sections.size
                )
            }

            item {
                ReadinessProgressCard(
                    preparedDaysCount = state.preparedDaysCount,
                    totalAssignedQuestions = state.totalAssignedQuestions,
                    onOpenPlanner = onPlanner
                )
            }

            item {
                Text(
                    text = "إدارة المسابقة",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardTile(
                            title = "الفرق والمتسابقون",
                            subtitle = "${state.teams.size} فرق • ${state.contestantCount} متسابق",
                            icon = Icons.Filled.Groups,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onTeams,
                            testTag = "home_teams_tile",
                            modifier = Modifier.weight(1f)
                        )
                        DashboardTile(
                            title = "أيام رمضان",
                            subtitle = "${state.completedDaysCount} / 30 يوماً",
                            icon = Icons.Filled.CalendarMonth,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onDays,
                            testTag = "home_days_tile",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardTile(
                            title = "بنك الأسئلة",
                            subtitle = "${state.questionCount} سؤال جاهز",
                            icon = Icons.Filled.Quiz,
                            accent = MaterialTheme.colorScheme.tertiary,
                            onClick = onQuestions,
                            testTag = "home_questions_tile",
                            modifier = Modifier.weight(1f)
                        )
                        DashboardTile(
                            title = "لوحة الصدارة",
                            subtitle = "ترتيب الفرق والأفراد",
                            icon = Icons.Filled.EmojiEvents,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onLeaderboard,
                            testTag = "home_leaderboard_tile",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardTile(
                            title = "المخطط الشهري",
                            subtitle = "توزيع أسئلة 30 يوماً",
                            icon = Icons.Filled.EventNote,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onPlanner,
                            testTag = "home_planner_tile",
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
                            title = "البث المحلي (TV وفرق)",
                            subtitle = "ربط التلفاز وهواتف الفرق بالـ Wi-Fi",
                            icon = Icons.Filled.Wifi,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onLanHub,
                            testTag = "home_lan_hub_tile",
                            modifier = Modifier.weight(1f)
                        )
                        DashboardTile(
                            title = "وضع رئيس الفريق",
                            subtitle = "الانضمام بجرس السرعة والإجابات",
                            icon = Icons.Filled.Devices,
                            accent = MaterialTheme.colorScheme.tertiary,
                            onClick = onTeamClient,
                            testTag = "home_team_client_tile",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الفقرات التسع المعتمدة",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "معمارية Clean + Room",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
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
        }
    }
}

@Composable
private fun HeroBanner(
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
                .height(228.dp)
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
                                text = "موسم رمضان • اليوم $activeDayId",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldLuminous,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "المسابقة الرمضانية",
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White
                        )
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
private fun SectionPreviewChip(section: Section, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("home_section_chip_${section.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${section.id}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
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
                    text = section.description,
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
