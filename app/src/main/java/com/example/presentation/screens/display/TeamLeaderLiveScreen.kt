package com.example.presentation.screens.display

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.RamadanQuizApp
import com.example.data.network.LanRemoteSnapshot
import com.example.data.remote.ArabicErrorMapper
import com.example.domain.model.TeamLeaderSessionInfo
import com.example.presentation.common.components.parseHexColor
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamLeaderLiveScreen(
    session: TeamLeaderSessionInfo,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onSignOut() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val clientRepo = remember(context) {
        (context.applicationContext as? RamadanQuizApp)?.container?.lanClientRepository
    }

    var snapshot by remember { mutableStateOf<LanRemoteSnapshot?>(null) }
    var answerDraft by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var connectionLost by remember { mutableStateOf(false) }

    LaunchedEffect(session.baseUrl, session.tlsFingerprint) {
        val repo = clientRepo ?: return@LaunchedEffect
        while (isActive) {
            val res = repo.fetchState(session.baseUrl, session.tlsFingerprint)
            val ok = res.isSuccess
            res.onSuccess {
                snapshot = it
                connectionLost = false
            }.onFailure {
                connectionLost = true
            }
            delay(if (ok) 650L else 1800L)
        }
    }

    fun sendBuzz() {
        val repo = clientRepo ?: return
        if (isSending) return
        scope.launch {
            isSending = true
            repo.buzz(
                baseUrl = session.baseUrl,
                pin = session.hostPin,
                teamId = session.teamId,
                leaderAuthProof = session.authProof,
                tlsFingerprint = session.tlsFingerprint
            ).onSuccess { (isFirst, rank) ->
                snackbarHostState.showSnackbar(
                    if (isFirst) "فريقك الأسرع! تم تسجيل الجرس" else "تم تسجيل الضغط في المركز #$rank"
                )
                repo.fetchState(session.baseUrl, session.tlsFingerprint).onSuccess { snapshot = it }
            }.onFailure { err ->
                snackbarHostState.showSnackbar(ArabicErrorMapper.describeLanError(err))
            }
            isSending = false
        }
    }

    fun sendAnswer(text: String, optionIndex: Int? = null) {
        val repo = clientRepo ?: return
        val clean = text.trim()
        if (clean.isBlank() || isSending) return
        scope.launch {
            isSending = true
            repo.submitAnswer(
                baseUrl = session.baseUrl,
                pin = session.hostPin,
                teamId = session.teamId,
                answerText = clean,
                optionIndex = optionIndex,
                leaderAuthProof = session.authProof,
                tlsFingerprint = session.tlsFingerprint
            ).onSuccess {
                answerDraft = ""
                snackbarHostState.showSnackbar("تم إرسال الإجابة للمدير: $clean")
                repo.fetchState(session.baseUrl, session.tlsFingerprint).onSuccess { snapshot = it }
            }.onFailure { err ->
                snackbarHostState.showSnackbar(ArabicErrorMapper.describeLanError(err))
            }
            isSending = false
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "${session.teamName} — ${session.leaderName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (session.localCode.isNotBlank()) "بث محلي • ${session.localCode}" else "بث محلي عبر Wi-Fi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("team_leader_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "تسجيل الخروج")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            val snap = snapshot
            val hasPressed = snap?.pressedTeamIds?.contains(session.teamId) == true
            val isWinner = snap?.buzzerWinnerTeamId == session.teamId

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (connectionLost) {
                    item {
                        Surface(
                            color = ErrorCrimson.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.WifiOff, contentDescription = null, tint = ErrorCrimson)
                                Text(
                                    text = "انقطع الاتصال بجهاز المدير مؤقتاً — جارٍ إعادة المحاولة تلقائياً…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorCrimson,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                if (snap != null && snap.teams.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            snap.teams.take(2).forEach { team ->
                                val isMine = team.id == session.teamId
                                val accent = parseHexColor(team.color, MaterialTheme.colorScheme.primary)
                                Card(
                                    modifier = Modifier.weight(1f),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isMine) accent.copy(alpha = 0.12f)
                                        else MaterialTheme.colorScheme.surface
                                    ),
                                    border = BorderStroke(if (isMine) 2.dp else 1.dp, accent)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = if (isMine) "${team.name} (فريقك)" else team.name,
                                            color = accent,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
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
                                    text = if (snap != null) "اليوم ${snap.dayId} • ${snap.sectionName}" else session.competitionName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if ((snap?.timerSecondsLeft ?: 0) in 1..5) ErrorCrimson
                                    else MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("${snap?.timerSecondsLeft ?: 0} ث", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (!snap?.surahHint.isNullOrBlank()) {
                                Text(
                                    text = snap.surahHint.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (!snap?.requiredLetter.isNullOrBlank()) {
                                Text(
                                    text = "الحرف المطلوب: ${snap.requiredLetter}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }

                            Text(
                                text = snap?.questionText?.takeIf { it.isNotBlank() }
                                    ?: "متصل بنجاح! بانتظار عرض السؤال من مدير المسابقة…",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            if (snap?.showAnswer == true && !snap.revealedAnswer.isNullOrBlank()) {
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

                // Speed Buzzer
                item {
                    val buzzerColor = when {
                        isWinner -> SuccessGreen
                        hasPressed -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Button(
                        onClick = { sendBuzz() },
                        enabled = !hasPressed && !isSending,
                        colors = ButtonDefaults.buttonColors(containerColor = buzzerColor),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp)
                            .testTag("team_leader_buzzer_button")
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = when {
                                isWinner -> "فريقك الأسرع!"
                                hasPressed -> "تم تسجيل ضغط فريقك"
                                !snap?.buzzerWinnerName.isNullOrBlank() -> "ضغط الجرس (الأسبق: ${snap.buzzerWinnerName})"
                                else -> "اضغط جرس السرعة الآن!"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Answer submission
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
                            val options = snap?.options.orEmpty()
                            if (options.isNotEmpty()) {
                                options.forEachIndexed { idx, opt ->
                                    OutlinedButton(
                                        onClick = { sendAnswer(opt, idx) },
                                        enabled = !isSending,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("team_leader_option_$idx")
                                    ) {
                                        Text("${idx + 1}. $opt", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = answerDraft,
                                onValueChange = { answerDraft = it },
                                label = { Text("اكتب إجابة الفريق") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("team_leader_answer_input")
                            )
                            Button(
                                onClick = { sendAnswer(answerDraft) },
                                enabled = !isSending && answerDraft.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("team_leader_submit_answer_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("إرسال الإجابة", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
