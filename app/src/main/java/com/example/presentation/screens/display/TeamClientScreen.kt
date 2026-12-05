package com.example.presentation.screens.display

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@Composable
fun TeamClientScreen(
    onBackClick: () -> Unit,
    viewModel: TeamClientViewModel = appViewModel {
        TeamClientViewModel(repository = it.lanClientRepository)
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (state.isJoined) {
                    state.joinedTeamName ?: "وحدة رئيس الفريق"
                } else {
                    "الانضمام كرئيس فريق (LAN)"
                },
                onBack = onBackClick,
                actions = {
                    if (state.isJoined) {
                        TextButton(
                            onClick = viewModel::disconnect,
                            modifier = Modifier.testTag("team_client_disconnect_button")
                        ) {
                            Text("خروج")
                        }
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!state.errorMessage.isNullOrBlank()) {
                    item {
                        Surface(
                            color = ErrorCrimson.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ErrorCrimson),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.errorMessage ?: "",
                                color = ErrorCrimson,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (!state.statusMessage.isNullOrBlank()) {
                    item {
                        Surface(
                            color = SuccessGreen.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f)),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.statusMessage ?: "",
                                color = SuccessGreen,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (!state.isJoined) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "الاتصال بجهاز إدارة المسابقة",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                OutlinedTextField(
                                    value = state.hostAddress,
                                    onValueChange = viewModel::setHostAddress,
                                    label = { Text("عنوان الخادم (مثال: 192.168.43.1:8080)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("team_client_host_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = state.pinCode,
                                        onValueChange = viewModel::setPinCode,
                                        label = { Text("رمز الجلسة (PIN)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("team_client_pin_input")
                                    )
                                    OutlinedButton(
                                        onClick = viewModel::discoverHostAndTeams,
                                        enabled = !state.isBusy,
                                        modifier = Modifier
                                            .height(56.dp)
                                            .testTag("team_client_fetch_teams_button")
                                    ) {
                                        Icon(Icons.Filled.Search, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("جلب الفرق")
                                    }
                                }

                                OutlinedTextField(
                                    value = state.deviceName,
                                    onValueChange = viewModel::setDeviceName,
                                    label = { Text("اسم الجهاز") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (state.availableTeams.isNotEmpty()) {
                                    Text(
                                        text = "اختر فريقك:",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        state.availableTeams.forEach { team ->
                                            val selected = state.selectedTeamId == team.id
                                            Surface(
                                                shape = MaterialTheme.shapes.medium,
                                                border = BorderStroke(
                                                    if (selected) 2.dp else 1.dp,
                                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .selectable(
                                                        selected = selected,
                                                        onClick = { viewModel.selectTeam(team.id) },
                                                        role = Role.RadioButton
                                                    )
                                                    .testTag("team_client_pick_team_${team.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    RadioButton(selected = selected, onClick = null)
                                                    Text(team.name, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = viewModel::joinSession,
                                    enabled = !state.isBusy && state.availableTeams.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("team_client_join_button")
                                ) {
                                    Text("دخول رئيس الفريق")
                                }
                            }
                        }
                    }
                } else {
                    val snap = state.snapshot
                    val myTeamId = state.selectedTeamId
                    val hasPressed = myTeamId != null && snap?.pressedTeamIds?.contains(myTeamId) == true
                    val isWinner = myTeamId != null && snap?.buzzerWinnerTeamId == myTeamId

                    if (snap != null) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                snap.teams.take(2).forEach { team ->
                                    val accent = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
                                    Card(
                                        modifier = Modifier.weight(1f),
                                        border = BorderStroke(1.5.dp, accent)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(team.name, color = accent, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "${team.totalPoints}",
                                                style = MaterialTheme.typography.headlineMedium,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "اليوم ${snap.dayId} • ${snap.sectionName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = if (snap.timerSecondsLeft in 1..5) ErrorCrimson else MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Text("${snap.timerSecondsLeft} ث", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    if (!snap.surahHint.isNullOrBlank()) {
                                        Text(
                                            text = snap.surahHint,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    if (!snap.requiredLetter.isNullOrBlank()) {
                                        Text(
                                            text = "الحرف المطلوب: ${snap.requiredLetter}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }

                                    Text(
                                        text = snap.questionText ?: "بانتظار عرض السؤال من المنظم...",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )

                                    if (snap.showAnswer && !snap.revealedAnswer.isNullOrBlank()) {
                                        Surface(
                                            color = SuccessGreen.copy(alpha = 0.14f),
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "الإجابة الصحيحة: ${snap.revealedAnswer}",
                                                color = SuccessGreen,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Speed Buzzer Button
                        item {
                            val buzzerColor = when {
                                isWinner -> SuccessGreen
                                hasPressed -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Button(
                                onClick = viewModel::pressBuzzer,
                                enabled = !hasPressed,
                                colors = ButtonDefaults.buttonColors(containerColor = buzzerColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(82.dp)
                                    .testTag("team_client_buzzer_button")
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = when {
                                        isWinner -> "فريقك الأسرع!"
                                        hasPressed -> "تم تسجيل ضغط فريقك"
                                        !snap.buzzerWinnerName.isNullOrBlank() -> "ضغط الجرس (الأسبق: ${snap.buzzerWinnerName})"
                                        else -> "اضغط جرس السرعة الآن!"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // MCQ Quick Answer Buttons OR Text Answer Input
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "إرسال إجابة الفريق",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (snap.options.isNotEmpty()) {
                                        snap.options.forEachIndexed { idx, opt ->
                                            OutlinedButton(
                                                onClick = { viewModel.submitAnswer(opt, idx) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(50.dp)
                                                    .testTag("team_client_option_$idx")
                                            ) {
                                                Text("${idx + 1}. $opt", fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = state.answerDraft,
                                        onValueChange = viewModel::setAnswerDraft,
                                        label = { Text("اكتب إجابة الفريق") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("team_client_answer_input")
                                    )
                                    Button(
                                        onClick = { viewModel.submitAnswer(state.answerDraft) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("team_client_submit_answer_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("إرسال الإجابة")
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
