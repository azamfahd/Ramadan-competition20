package com.example.presentation.screens.days

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.domain.model.Day
import com.example.domain.model.DayStatus
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.theme.SuccessGreen
import com.example.presentation.theme.WarningAmber
import kotlinx.coroutines.launch

@Composable
fun DaysScreen(
    onBack: (() -> Unit)? = null,
    onDayClick: (Int, DayStatus) -> Unit,
    onPlannerClick: (() -> Unit)? = null,
    viewModel: DaysViewModel = appViewModel {
        DaysViewModel(
            getDays = it.useCases.getDays,
            getQuestions = it.useCases.getQuestions
        )
    }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            AppTopBar(
                title = "أيام المسابقة (30 يوماً)",
                onBack = onBack,
                actions = {
                    if (onPlannerClick != null) {
                        IconButton(
                            onClick = onPlannerClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("days_planner_button")
                        ) {
                            Icon(Icons.Filled.EventNote, contentDescription = "المخطط الشهري")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (state.isLoading) {
                LoadingIndicator()
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.days, key = { it.id }) { day ->
                        DayGridCard(
                            day = day,
                            onClick = {
                                if (day.status == DayStatus.PENDING && !state.hasQuestions) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("أضف أسئلة في بنك الأسئلة أولًا")
                                    }
                                } else {
                                    onDayClick(day.id, day.status)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayGridCard(day: Day, onClick: () -> Unit) {
    val (statusColor, icon, containerColor) = when (day.status) {
        DayStatus.COMPLETED -> Triple(
            SuccessGreen,
            Icons.Filled.CheckCircle,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        )
        DayStatus.IN_PROGRESS -> Triple(
            WarningAmber,
            Icons.Filled.PlayArrow,
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        )
        DayStatus.PENDING -> Triple(
            MaterialTheme.colorScheme.outline,
            null,
            MaterialTheme.colorScheme.surface
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("day_card_${day.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "اليوم",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${day.id}",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = statusColor.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = if (day.status == DayStatus.IN_PROGRESS) {
                            "${day.status.labelAr} (${day.currentSection}/9)"
                        } else {
                            day.status.labelAr
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (day.status == DayStatus.PENDING) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            statusColor
                        }
                    )
                }
            }
        }
    }
}
