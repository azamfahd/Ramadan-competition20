package com.example.presentation.screens.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.EmptyState
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.ScreenGuideCard
import com.example.presentation.common.components.ScreenHelpIconButton
import com.example.presentation.common.components.TeamCard

@Composable
fun TeamsScreen(
    onBack: () -> Unit,
    onTeamClick: (Int) -> Unit,
    onEditTeamClick: (Int) -> Unit,
    viewModel: TeamsViewModel = appViewModel {
        TeamsViewModel(
            getTeams = it.useCases.getTeams,
            getContestants = it.useCases.getContestants
        )
    }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            AppTopBar(
                title = "الفرق المتنافسة",
                onBack = onBack,
                actions = {
                    ScreenHelpIconButton(
                        title = "إدارة الفريقين المتنافسين",
                        description = "تقوم المسابقة الرمضانية على التنافس المباشر بين فريقين طوال 30 يوماً.",
                        bullets = listOf(
                            "سمّ الفريق الأول والفريق الثاني واختر لوناً مميزاً لكل فريق عبر أيقونة التعديل.",
                            "اضغط على بطاقة الفريق لإضافة 6 أو 7 متسابقين (12–14 إجمالاً) وتعيين رئيس الفريق.",
                            "تُحتسب نقاط كل فريق جماعياً وتُجمع مع نقاط متسابقيه الفردية."
                        ),
                        testTag = "teams_help_button"
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                state.isLoading -> LoadingIndicator()
                state.teams.isEmpty() -> EmptyState(
                    icon = Icons.Filled.Groups,
                    title = "لا توجد فرق مسجلة",
                    subtitle = "تعذر تحميل بيانات الفريقين"
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.teams, key = { it.id }) { team ->
                        TeamCard(
                            team = team,
                            contestantCount = state.contestantCounts[team.id] ?: 0,
                            onClick = { onTeamClick(team.id) },
                            onEditClick = { onEditTeamClick(team.id) }
                        )
                    }

                    item {
                        val totalContestants = state.contestantCounts.values.sum()
                        ScreenGuideCard(
                            title = "نظام الفرق حسب الخطة المعتمدة ($totalContestants متسابقاً مسجلاً)",
                            summary = "تتنافس المسابقة بين فريقين: 6 أو 7 متسابقين في كل فريق (12 إلى 14 فرداً إجمالاً) مع رئيس فريق لكل منهما.",
                            bullets = listOf(
                                "اضغط على بطاقة الفريق لعرض وإضافة متسابقيه وتعيين القائد.",
                                "اضغط على أيقونة التعديل لتسمية الفريق الأول والفريق الثاني واختيار اللون."
                            )
                        )
                    }
                }
            }
        }
    }
}
