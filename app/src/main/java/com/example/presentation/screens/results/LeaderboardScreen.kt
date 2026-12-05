package com.example.presentation.screens.results

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.domain.model.LeaderboardEntry
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.EmptyState
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.ScoreBadge
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.theme.GoldBurnished

@Composable
fun LeaderboardScreen(
    onBack: (() -> Unit)? = null,
    onExportClick: () -> Unit = {},
    onAnalyticsClick: (() -> Unit)? = null,
    viewModel: LeaderboardViewModel = appViewModel {
        LeaderboardViewModel(it.useCases.getLeaderboard)
    }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "لوحة الصدارة",
                onBack = onBack,
                actions = {
                    if (onAnalyticsClick != null) {
                        IconButton(
                            onClick = onAnalyticsClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("leaderboard_analytics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BarChart,
                                contentDescription = "الإحصائيات والتحليلات"
                            )
                        }
                    }
                    IconButton(
                        onClick = onExportClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("leaderboard_export_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "تصدير التقرير"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                modifier = Modifier.widthIn(max = 720.dp)
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("ترتيب الفرق") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("ترتيب المتسابقين") }
                )
            }

            val entries = if (selectedTab == 0) state.teamEntries else state.contestantEntries

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                when {
                    state.isLoading -> LoadingIndicator()
                    entries.isEmpty() -> EmptyState(
                        icon = Icons.Filled.EmojiEvents,
                        title = "لا توجد نتائج بعد",
                        subtitle = "ابدأ جولات المسابقة ليظهر الترتيب التفاعلي هنا"
                    )
                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(entries, key = { "${selectedTab}_${it.id}" }) { entry ->
                            LeaderboardRowCard(entry = entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRowCard(entry: LeaderboardEntry) {
    val rankColor = when (entry.rank) {
        1 -> GoldBurnished
        2 -> Color(0xFF78909C)
        3 -> Color(0xFFA16207)
        else -> MaterialTheme.colorScheme.primary
    }
    val accent = parseHexColor(entry.colorHex, rankColor)

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (entry.rank == 1) 1.5.dp else 1.dp,
            color = if (entry.rank == 1) GoldBurnished else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = rankColor.copy(alpha = 0.16f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#${entry.rank}",
                            style = MaterialTheme.typography.labelLarge,
                            color = rankColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Column {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (!entry.teamName.isNullOrBlank()) {
                        Text(
                            text = entry.teamName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            ScoreBadge(points = entry.totalPoints, accentColor = accent)
        }
    }
}
