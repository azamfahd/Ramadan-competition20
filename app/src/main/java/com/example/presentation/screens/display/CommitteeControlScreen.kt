package com.example.presentation.screens.display

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import com.example.data.remote.ArabicErrorMapper
import com.example.domain.model.CommitteeActionType
import com.example.domain.model.CommitteeSessionInfo
import com.example.domain.model.LiveBroadcastState
import com.example.domain.model.RoomStatus
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CommitteeControlScreen(
    session: CommitteeSessionInfo,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onSignOut() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val container = remember(context) {
        (context.applicationContext as? RamadanQuizApp)?.container
    }

    var liveState by remember { mutableStateOf<LiveBroadcastState?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var connectionLost by remember { mutableStateOf(false) }
    var roomBlockedReason by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(session) {
        if (session.isLanMode) {
            val lanClient = container?.lanCommitteeClient ?: return@LaunchedEffect
            while (isActive) {
                val res = lanClient.fetchLanLiveState(session.lanBaseUrl, session.tlsFingerprint)
                val ok = res.isSuccess
                res.onSuccess {
                    liveState = it
                    connectionLost = false
                }.onFailure {
                    connectionLost = true
                }
                delay(if (ok) 650L else 1800L)
            }
        } else {
            val repo = container?.competitionRoomRepository ?: return@LaunchedEffect
            launch {
                repo.observeLiveState(session.roomId)
                    .catch {
                        connectionLost = true
                        emit(null)
                    }
                    .collect {
                        connectionLost = false
                        liveState = it
                    }
            }
            launch {
                repo.observeRoom(session.roomId)
                    .catch { emit(null) }
                    .collect { room ->
                        roomBlockedReason = when {
                            room == null -> null
                            room.status == RoomStatus.SUSPENDED ->
                                room.suspensionReason.ifBlank {
                                    "تم إيقاف هذه المسابقة أو صلاحية المدير من قِبل مالك البرنامج."
                                }
                            !room.allowCommitteeJoin ->
                                "تم تعطيل صلاحيات لجنة التحكيم مؤقتاً من قِبل مدير المسابقة أو مالك البرنامج."
                            else -> null
                        }
                    }
            }
        }
    }

    val isRoomBlocked = !roomBlockedReason.isNullOrBlank()
    val actionsEnabled = !isSending && !isRoomBlocked

    fun sendAction(
        type: CommitteeActionType,
        targetTeamName: String = "",
        pointsDelta: Int = 0,
        note: String = ""
    ) {
        if (isSending || isRoomBlocked) return
        val appCont = container ?: return
        scope.launch {
            isSending = true
            val result = if (session.isLanMode) {
                appCont.lanCommitteeClient.sendLanCommitteeAction(
                    session = session,
                    type = type,
                    targetTeamName = targetTeamName,
                    pointsDelta = pointsDelta,
                    note = note
                )
            } else {
                appCont.competitionRoomRepository.submitCommitteeAction(
                    session = session,
                    type = type,
                    targetTeamName = targetTeamName,
                    pointsDelta = pointsDelta,
                    note = note
                )
            }
            result.fold(
                onSuccess = {
                    val label = if (targetTeamName.isNotBlank() && pointsDelta != 0) {
                        "${type.titleAr} ($targetTeamName: ${if (pointsDelta > 0) "+$pointsDelta" else "$pointsDelta"})"
                    } else {
                        type.titleAr
                    }
                    snackbarHostState.showSnackbar("تم إرسال الأمر للمدير: $label")
                },
                onFailure = { err ->
                    val message = if (session.isLanMode) {
                        ArabicErrorMapper.describeLanError(err)
                    } else {
                        ArabicErrorMapper.describe(err)
                    }
                    snackbarHostState.showSnackbar(message)
                }
            )
            isSending = false
        }
    }

    val perms = session.permissions
    val snap = liveState

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "لجنة التحكيم — ${session.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${session.roomId} • ${if (session.isLanMode) "شبكة Wi-Fi محلية" else "متصل سحابياً"}",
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
                            .testTag("committee_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "تسجيل الخروج من اللجنة")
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val blockedMsg = roomBlockedReason
                if (!blockedMsg.isNullOrBlank()) {
                    item {
                        Surface(
                            color = ErrorCrimson.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("committee_room_suspended_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = ErrorCrimson
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "تم إيقاف المسابقة مؤقتاً",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ErrorCrimson,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = blockedMsg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ErrorCrimson
                                    )
                                }
                            }
                        }
                    }
                }

                if (connectionLost && blockedMsg.isNullOrBlank()) {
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
                                Icon(
                                    imageVector = Icons.Filled.WifiOff,
                                    contentDescription = null,
                                    tint = ErrorCrimson
                                )
                                Text(
                                    text = if (session.isLanMode) {
                                        "انقطع الاتصال بجهاز المدير مؤقتاً — جارٍ إعادة المحاولة تلقائياً..."
                                    } else {
                                        "تعذر الاتصال بالخادم مؤقتاً — تحقق من الإنترنت وسيتم التحديث تلقائياً."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorCrimson,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = "صلاحياتك الممنوحة من المدير",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = perms.summaryArabic(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = snap?.competitionName ?: session.competitionName.ifBlank { "المسابقة الرمضانية" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = if (snap?.isLive == true) SuccessGreen else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (snap?.isLive == true) "البث مباشر" else "البث لم يبدأ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (snap?.isLive == true) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (snap != null && snap.questionText.isNotBlank()) snap.questionText
                                else "بانتظار عرض السؤال من مدير المسابقة…",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "اليوم ${snap?.dayId ?: 1} • الفقرة ${snap?.sectionNumber ?: 1}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "المؤقت: ${snap?.timerSecondsLeft ?: 0} ث",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (perms.canSwitchQuestions) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("التحكم بالأسئلة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { sendAction(CommitteeActionType.PREV_QUESTION) },
                                        enabled = actionsEnabled,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("committee_prev_q_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("السؤال السابق")
                                    }
                                    Button(
                                        onClick = { sendAction(CommitteeActionType.NEXT_QUESTION) },
                                        enabled = actionsEnabled,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("committee_next_q_button")
                                    ) {
                                        Text("السؤال التالي")
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                                    }
                                }
                            }
                        }
                    }
                }

                if (perms.canControlTimer) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("التحكم بالمؤقت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { sendAction(CommitteeActionType.TIMER_START) },
                                        enabled = actionsEnabled,
                                        modifier = Modifier.height(48.dp).testTag("committee_timer_start")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("تشغيل")
                                    }
                                    OutlinedButton(
                                        onClick = { sendAction(CommitteeActionType.TIMER_PAUSE) },
                                        enabled = actionsEnabled,
                                        modifier = Modifier.height(48.dp).testTag("committee_timer_pause")
                                    ) {
                                        Icon(Icons.Filled.Pause, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("إيقاف مؤقت")
                                    }
                                    OutlinedButton(
                                        onClick = { sendAction(CommitteeActionType.TIMER_RESET) },
                                        enabled = actionsEnabled,
                                        modifier = Modifier.height(48.dp).testTag("committee_timer_reset")
                                    ) {
                                        Icon(Icons.Filled.Replay, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("إعادة ضبط")
                                    }
                                }
                            }
                        }
                    }
                }

                if (perms.canRevealAnswer) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("عرض الإجابة للجمهور", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { sendAction(CommitteeActionType.REVEAL_ANSWER) },
                                        enabled = actionsEnabled,
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("committee_reveal_answer")
                                    ) {
                                        Icon(Icons.Filled.Visibility, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("كشف الإجابة")
                                    }
                                    OutlinedButton(
                                        onClick = { sendAction(CommitteeActionType.HIDE_ANSWER) },
                                        enabled = actionsEnabled,
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("committee_hide_answer")
                                    ) {
                                        Icon(Icons.Filled.VisibilityOff, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("إخفاء")
                                    }
                                }
                            }
                        }
                    }
                }

                if (perms.canRecordScores) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("رصد وتعديل النقاط", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                val teams = snap?.teams.orEmpty()
                                if (teams.isEmpty()) {
                                    Text(
                                        text = "ستظهر الفرق هنا بمجرد تشغيل الجلسة من قِبل مدير المسابقة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    teams.forEach { team ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(team.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                    Text(
                                                        text = "${team.totalPoints} نقطة",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    listOf(1, 2, 5, 10).forEach { pts ->
                                                        Button(
                                                            onClick = { sendAction(CommitteeActionType.SCORE_ADJUST, team.name, pts) },
                                                            enabled = actionsEnabled,
                                                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                                            modifier = Modifier.height(48.dp)
                                                        ) {
                                                            Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("+$pts")
                                                        }
                                                    }
                                                    listOf(-1, -2).forEach { pts ->
                                                        OutlinedButton(
                                                            onClick = { sendAction(CommitteeActionType.SCORE_ADJUST, team.name, pts) },
                                                            enabled = actionsEnabled,
                                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCrimson),
                                                            modifier = Modifier.height(48.dp)
                                                        ) {
                                                            Icon(Icons.Filled.RemoveCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("$pts")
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
                }

                val switchTeams = snap?.teams?.take(2).orEmpty()
                if (perms.canManageSession && switchTeams.isNotEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("تبديل الفريق النشط", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    switchTeams.forEach { team ->
                                        OutlinedButton(
                                            onClick = { sendAction(CommitteeActionType.SWITCH_TEAM, targetTeamName = team.name) },
                                            enabled = actionsEnabled,
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Text(team.name)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!perms.canManageSession && !perms.canSwitchQuestions && !perms.canControlTimer && !perms.canRecordScores && !perms.canRevealAnswer) {
                    item {
                        Text(
                            text = "حسابك حالياً بوضع المشاهدة فقط دون صلاحيات تحكم. راجع مدير المسابقة لتحديث صلاحياتك.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}
