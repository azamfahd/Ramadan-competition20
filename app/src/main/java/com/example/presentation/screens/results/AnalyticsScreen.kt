package com.example.presentation.screens.results

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.domain.model.DayScorePoint
import com.example.domain.model.SectionBreakdown
import com.example.domain.model.TeamAnalytics
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.EmptyState
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.parseHexColor
import kotlin.math.max

@Composable
fun AnalyticsScreen(
    onBackClick: () -> Unit,
    onExportClick: () -> Unit,
    viewModel: AnalyticsViewModel = appViewModel {
        AnalyticsViewModel(it.repositories.analyticsRepository)
    }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val summary = state.summary

    Scaffold(
        topBar = {
            AppTopBar(
                title = "الإحصائيات والتحليلات",
                onBack = onBackClick,
                actions = {
                    IconButton(
                        onClick = onExportClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("analytics_export_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = "تصدير التقارير")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (state.isLoading) {
                LoadingIndicator()
            } else if (summary.teamAnalytics.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.BarChart,
                    title = "لا توجد بيانات كافية للتحليل",
                    subtitle = "ابدأ جولات المسابقة ليتم حساب المنحنيات والدقة تلقائياً"
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .testTag("analytics_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // KPI Summary Grid
                    item(key = "kpi_grid") {
                        val overallAccuracy = if (summary.totalAnswers > 0) {
                            (summary.correctAnswers * 100) / summary.totalAnswers
                        } else 0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            KpiCard("الأيام المنجزة", "${summary.completedDays}/30", Modifier.weight(1f))
                            KpiCard("الأسئلة المجابة", "${summary.totalAnswers}", Modifier.weight(1f))
                            KpiCard("نسبة الدقة", "$overallAccuracy%", Modifier.weight(1f))
                        }
                    }

                    // Team Comparison Analytics Cards
                    items(summary.teamAnalytics, key = { "team_${it.team.id}" }) { ta ->
                        TeamAnalyticsCard(ta = ta)
                    }

                    // Daily Cumulative Progression Line Chart
                    if (summary.dayProgression.isNotEmpty() && summary.teamAnalytics.size >= 2) {
                        item(key = "progression_chart") {
                            val teamA = summary.teamAnalytics[0]
                            val teamB = summary.teamAnalytics[1]
                            ProgressionChartCard(
                                points = summary.dayProgression,
                                teamAName = teamA.team.name,
                                teamBName = teamB.team.name,
                                colorA = parseHexColor(teamA.team.color, MaterialTheme.colorScheme.primary),
                                colorB = parseHexColor(teamB.team.color, MaterialTheme.colorScheme.secondary)
                            )
                        }
                    }

                    // 9-Section Breakdown Bar Chart
                    if (summary.teamAnalytics.size >= 2 && summary.sectionComparisons.isNotEmpty()) {
                        item(key = "section_bar_chart") {
                            val teamA = summary.teamAnalytics[0]
                            val teamB = summary.teamAnalytics[1]
                            SectionBarChartCard(
                                sections = summary.sectionComparisons,
                                teamAName = teamA.team.name,
                                teamBName = teamB.team.name,
                                colorA = parseHexColor(teamA.team.color, MaterialTheme.colorScheme.primary),
                                colorB = parseHexColor(teamB.team.color, MaterialTheme.colorScheme.secondary)
                            )
                        }
                    }

                    // Contestants Stats
                    if (summary.topContestants.isNotEmpty()) {
                        item(key = "contestants_header") {
                            Text(
                                text = "إحصائيات المتسابقين (الأعلى أداءً)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(summary.topContestants.take(15), key = { "contestant_${it.contestant.id}" }) { ca ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ca.contestant.displayNumber}. ${ca.contestant.name}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        val wrongCount = (ca.totalAnswers - ca.correctAnswers).coerceAtLeast(0)
                                        Text(
                                            text = "${ca.teamName} • صح ${ca.correctAnswers} / خطأ $wrongCount • دقة ${ca.accuracyPercent}%",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${ca.contestant.totalPoints} نقطة",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TeamAnalyticsCard(ta: TeamAnalytics) {
    val accent = parseHexColor(ta.team.color, MaterialTheme.colorScheme.primary)
    Card(
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ta.team.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${ta.team.totalPoints} نقطة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("فوز: ${ta.winsCount}", style = MaterialTheme.typography.bodySmall)
                Text("تعادل: ${ta.tiesCount}", style = MaterialTheme.typography.bodySmall)
                Text("صحيح: ${ta.correctAnswers}/${ta.totalAnswers}", style = MaterialTheme.typography.bodySmall)
                Text("متوسط/يوم: ${"%.1f".format(ta.averageDailyPoints)}", style = MaterialTheme.typography.bodySmall)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("دقة الإجابات: ${ta.accuracyPercent}%", style = MaterialTheme.typography.labelMedium)
                ta.bestDayId?.let { bestDay ->
                    Text("أفضل يوم: يوم $bestDay (${ta.bestDayPoints} ن)", style = MaterialTheme.typography.labelMedium)
                }
            }
            LinearProgressIndicator(
                progress = { (ta.accuracyPercent / 100f).coerceIn(0f, 1f) },
                color = accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun ProgressionChartCard(
    points: List<DayScorePoint>,
    teamAName: String,
    teamBName: String,
    colorA: Color,
    colorB: Color
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = remember(points) {
        max(
            1,
            points.maxOfOrNull { max(it.teamACumulative, it.teamBCumulative) } ?: 1
        ).toFloat()
    }
    Card(
        border = BorderStroke(1.dp, gridColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "منحنى التقدم التراكمي عبر الأيام",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LegendDot(teamAName, colorA)
                LegendDot(teamBName, colorB)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            ) {
                val pad = 16.dp.toPx()
                val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                val usableH = (size.height - pad * 2).coerceAtLeast(1f)

                // Grid lines
                for (step in 0..3) {
                    val y = pad + (usableH * step / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(pad, y),
                        end = Offset(size.width - pad, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                fun xFor(index: Int): Float =
                    if (points.size <= 1) pad + usableW / 2f else pad + usableW * index / (points.size - 1).toFloat()

                fun yFor(value: Int): Float {
                    val ratio = (value.coerceAtLeast(0) / maxVal).coerceIn(0f, 1f)
                    return pad + usableH * (1f - ratio)
                }

                val pathA = Path()
                val pathB = Path()
                points.forEachIndexed { idx, pt ->
                    val x = xFor(idx)
                    val yA = yFor(pt.teamACumulative)
                    val yB = yFor(pt.teamBCumulative)
                    if (idx == 0) {
                        pathA.moveTo(x, yA)
                        pathB.moveTo(x, yB)
                    } else {
                        pathA.lineTo(x, yA)
                        pathB.lineTo(x, yB)
                    }
                    drawCircle(color = colorA, radius = 4.dp.toPx(), center = Offset(x, yA))
                    drawCircle(color = colorB, radius = 4.dp.toPx(), center = Offset(x, yB))
                }
                drawPath(path = pathA, color = colorA, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                drawPath(path = pathB, color = colorB, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
private fun SectionBarChartCard(
    sections: List<SectionBreakdown>,
    teamAName: String,
    teamBName: String,
    colorA: Color,
    colorB: Color
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val ordered = remember(sections) { sections.sortedBy { it.sectionId } }
    val maxSecPts = remember(ordered) {
        max(
            1,
            ordered.maxOfOrNull { sec ->
                max(sec.teamATotal.coerceAtLeast(0), sec.teamBTotal.coerceAtLeast(0))
            } ?: 1
        ).toFloat()
    }
    Card(
        border = BorderStroke(1.dp, gridColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "توزيع النقاط حسب الفقرات (1–9)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LegendDot(teamAName, colorA)
                LegendDot(teamBName, colorB)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val groupW = size.width / ordered.size.coerceAtLeast(1)
                val barW = (groupW * 0.30f).coerceAtLeast(4.dp.toPx())
                val usableH = (size.height - 16.dp.toPx()).coerceAtLeast(1f)

                drawLine(
                    color = gridColor,
                    start = Offset(0f, usableH),
                    end = Offset(size.width, usableH),
                    strokeWidth = 1.dp.toPx()
                )

                ordered.forEachIndexed { idx, sec ->
                    val centerX = groupW * idx + groupW / 2f
                    val ptsA = sec.teamATotal.coerceAtLeast(0)
                    val ptsB = sec.teamBTotal.coerceAtLeast(0)
                    val hA = (ptsA / maxSecPts) * usableH
                    val hB = (ptsB / maxSecPts) * usableH

                    drawRect(
                        color = colorA,
                        topLeft = Offset(centerX - barW - 2.dp.toPx(), usableH - hA),
                        size = Size(barW, hA)
                    )
                    drawRect(
                        color = colorB,
                        topLeft = Offset(centerX + 2.dp.toPx(), usableH - hB),
                        size = Size(barW, hB)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                ordered.forEach { sec ->
                    Text("ف${sec.sectionId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
