package com.example.presentation.screens.session

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.di.appViewModel
import com.example.domain.model.Day
import com.example.domain.model.DayStatus
import com.example.domain.model.Team
import com.example.domain.usecase.session.FinishDayUseCase
import com.example.domain.usecase.session.GetAnswersForDayUseCase
import com.example.domain.usecase.session.GetDayUseCase
import com.example.domain.usecase.team.GetTeamsUseCase
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ScoreBadge
import com.example.presentation.common.components.parseHexColor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DaySummaryUiState(
    val dayId: Int,
    val day: Day? = null,
    val teams: List<Team> = emptyList(),
    val answerCount: Int = 0,
    val correctCount: Int = 0
)

class DaySummaryViewModel(
    val dayId: Int,
    getDay: GetDayUseCase,
    getTeams: GetTeamsUseCase,
    getAnswersForDay: GetAnswersForDayUseCase,
    private val finishDay: FinishDayUseCase
) : ViewModel() {

    val uiState: StateFlow<DaySummaryUiState> = combine(
        getDay(dayId),
        getTeams(),
        getAnswersForDay(dayId)
    ) { day, teams, answers ->
        DaySummaryUiState(
            dayId = dayId,
            day = day,
            teams = teams.sortedByDescending { it.totalPoints },
            answerCount = answers.size,
            correctCount = answers.count { it.isCorrect }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DaySummaryUiState(dayId = dayId)
    )

    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            finishDay(dayId).onSuccess { onDone() }
        }
    }
}

@Composable
fun DaySummaryScreen(
    dayId: Int,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onViewDetails: (Int) -> Unit = {},
    viewModel: DaySummaryViewModel = appViewModel {
        DaySummaryViewModel(
            dayId = dayId,
            getDay = it.useCases.getDay,
            getTeams = it.useCases.getTeams,
            getAnswersForDay = it.useCases.getAnswersForDay,
            finishDay = it.useCases.finishDay
        )
    }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val alreadyCompleted = state.day?.status == DayStatus.COMPLETED

    Scaffold(
        topBar = {
            AppTopBar(
                title = "ملخص اليوم ${state.dayId}",
                onBack = onBack
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .padding(16.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("إجابات اليوم", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${state.answerCount}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("الإجابات الصحيحة", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${state.correctCount}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Text("النتيجة الإجمالية للفرق", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.teams, key = { it.id }) { team ->
                        val accent = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = team.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                ScoreBadge(points = team.totalPoints, accentColor = accent)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                androidx.compose.material3.OutlinedButton(
                    onClick = { onViewDetails(state.dayId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("day_summary_details_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("تفصيل نتائج الفقرات", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (alreadyCompleted) onFinish() else viewModel.finish(onFinish)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("day_summary_finish_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Filled.DoneAll, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(
                        text = if (alreadyCompleted) "العودة إلى الأيام" else "إنهاء اليوم وحفظ الحالة",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
