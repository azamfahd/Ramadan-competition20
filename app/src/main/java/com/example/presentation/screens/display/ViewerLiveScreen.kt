package com.example.presentation.screens.display

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.RamadanQuizApp
import com.example.data.remote.ArabicErrorMapper
import com.example.domain.model.BroadcastLinkParser
import com.example.domain.model.CompetitionRoom
import com.example.domain.model.LiveBroadcastState
import com.example.domain.model.ParsedBroadcastLink
import com.example.domain.model.RoomStatus
import com.example.presentation.theme.EmeraldDeep
import com.example.presentation.theme.EmeraldPrimary
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.GoldLuminous
import com.example.presentation.theme.SuccessGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive

private sealed interface ViewerFeedState {
    data object Loading : ViewerFeedState
    data class WaitingOffline(
        val competitionName: String,
        val organizerName: String,
        val roomLabel: String,
        val isLan: Boolean
    ) : ViewerFeedState
    data class Live(
        val snapshot: LiveBroadcastState,
        val isLan: Boolean
    ) : ViewerFeedState
    data class Suspended(val reason: String) : ViewerFeedState
    data class Error(val message: String) : ViewerFeedState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerLiveScreen(
    broadcastUrl: String,
    onExitClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onExitClick() }
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as? RamadanQuizApp)?.container
    }
    var retryNonce by remember { mutableIntStateOf(0) }
    var feedState by remember { mutableStateOf<ViewerFeedState>(ViewerFeedState.Loading) }

    val parsed = remember(broadcastUrl) { BroadcastLinkParser.parse(broadcastUrl) }

    LaunchedEffect(parsed, retryNonce) {
        feedState = ViewerFeedState.Loading
        when (parsed) {
            ParsedBroadcastLink.Invalid -> {
                feedState = ViewerFeedState.Error("رابط البث المدخل غير صالح. تأكد من نسخ الرابط كاملاً من مدير المسابقة.")
            }

            is ParsedBroadcastLink.LocalLan -> {
                val lanClient = container?.lanCommitteeClient
                if (lanClient == null) {
                    feedState = ViewerFeedState.Error("تعذر تهيئة عميل الشبكة المحلية.")
                    return@LaunchedEffect
                }
                while (isActive) {
                    val result = lanClient.fetchLanLiveState(parsed.baseUrl, parsed.tlsFingerprint)
                    val succeeded = result.isSuccess
                    result.fold(
                        onSuccess = { live ->
                            feedState = if (!live.isLive) {
                                ViewerFeedState.WaitingOffline(
                                    competitionName = live.competitionName,
                                    organizerName = live.organizerName,
                                    roomLabel = parsed.baseUrl,
                                    isLan = true
                                )
                            } else {
                                ViewerFeedState.Live(live, isLan = true)
                            }
                        },
                        onFailure = {
                            feedState = ViewerFeedState.WaitingOffline(
                                competitionName = "البث المحلي (Wi-Fi)",
                                organizerName = "",
                                roomLabel = parsed.baseUrl,
                                isLan = true
                            )
                        }
                    )
                    delay(if (succeeded) 650L else 1800L)
                }
            }

            is ParsedBroadcastLink.CloudRoom -> {
                val repo = container?.competitionRoomRepository
                if (repo == null) {
                    feedState = ViewerFeedState.Error("تعذر الاتصال بقاعدة البيانات السحابية.")
                    return@LaunchedEffect
                }
                combine(
                    repo.observeRoom(parsed.roomId),
                    repo.observeLiveState(parsed.roomId)
                ) { room: CompetitionRoom?, live: LiveBroadcastState? ->
                    when {
                        room == null -> ViewerFeedState.Error("لم يتم العثور على غرفة بث بهذا المعرف (${parsed.roomId}).")
                        parsed.token.isNotBlank() && parsed.token != room.broadcastToken ->
                            ViewerFeedState.Error("رابط البث غير صالح أو تم تجديده من قِبل مدير المسابقة.")
                        room.status == RoomStatus.SUSPENDED ->
                            ViewerFeedState.Suspended(
                                room.suspensionReason.ifBlank { "تم إيقاف هذه الغرفة مؤقتاً من قِبل مالك البرنامج." }
                            )
                        room.status == RoomStatus.ENDED ->
                            ViewerFeedState.Error("انتهت هذه المسابقة ولم تعد متاحة للبث.")
                        !room.isLive || live == null || !live.isLive ->
                            ViewerFeedState.WaitingOffline(
                                competitionName = room.competitionName,
                                organizerName = room.organizerName.ifBlank { room.managerName },
                                roomLabel = room.roomId,
                                isLan = false
                            )
                        else -> ViewerFeedState.Live(live, isLan = false)
                    }
                }.catch { err ->
                    emit(ViewerFeedState.Error(ArabicErrorMapper.describe(err)))
                }.collect { next ->
                    feedState = next
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = EmeraldDeep.copy(alpha = 0.92f),
                    titleContentColor = GoldLuminous,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = GoldLuminous
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onExitClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("viewer_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "العودة لتغيير الرابط"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "البث المباشر للمشاهدين",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = GoldLuminous
                        )
                        val sub = when (val st = feedState) {
                            is ViewerFeedState.Live -> if (st.isLan) "متصل عبر Wi-Fi محلي" else "بث مباشر عبر الإنترنت"
                            is ViewerFeedState.WaitingOffline -> "بانتظار بدء البث من المدير"
                            is ViewerFeedState.Loading -> "جارٍ الاتصال…"
                            is ViewerFeedState.Suspended -> "البث متوقف مؤقتاً"
                            is ViewerFeedState.Error -> "تعذر الاتصال"
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { retryNonce++ },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("viewer_retry_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "إعادة الاتصال")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(EmeraldDeep, EmeraldPrimary, Color(0xFF042419))
                    )
                )
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                targetState = feedState,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
                label = "viewer_feed_transition"
            ) { state ->
                when (state) {
                    ViewerFeedState.Loading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = GoldLuminous)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "جارٍ التحقق من رابط البث والاتصال بالغرفة…",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    is ViewerFeedState.WaitingOffline -> {
                        ViewerWaitingCard(
                            competitionName = state.competitionName,
                            organizerName = state.organizerName,
                            roomLabel = state.roomLabel,
                            isLan = state.isLan,
                            onChangeLink = onExitClick
                        )
                    }

                    is ViewerFeedState.Suspended -> {
                        ViewerMessageCard(
                            icon = Icons.Filled.Block,
                            tint = ErrorCrimson,
                            title = "البث موقوف حالياً",
                            message = state.reason,
                            primaryLabel = "تغيير الرابط",
                            onPrimaryClick = onExitClick,
                            onSecondaryClick = { retryNonce++ }
                        )
                    }

                    is ViewerFeedState.Error -> {
                        ViewerMessageCard(
                            icon = Icons.Filled.ErrorOutline,
                            tint = GoldLuminous,
                            title = "تعذر فتح البث",
                            message = state.message,
                            primaryLabel = "إعادة المحاولة",
                            onPrimaryClick = { retryNonce++ },
                            onSecondaryClick = onExitClick,
                            secondaryLabel = "تغيير الرابط"
                        )
                    }

                    is ViewerFeedState.Live -> {
                        ViewerLiveContent(snapshot = state.snapshot)
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerWaitingCard(
    competitionName: String,
    organizerName: String,
    roomLabel: String,
    isLan: Boolean,
    onChangeLink: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "waiting_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("viewer_waiting_card"),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.1f)),
            border = BorderStroke(1.dp, GoldLuminous.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(GoldLuminous.copy(alpha = 0.18f))
                        .alpha(pulseAlpha),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLan) Icons.Filled.WifiOff else Icons.Filled.HourglassTop,
                        contentDescription = null,
                        tint = GoldLuminous,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Text(
                    text = competitionName.ifBlank { "المسابقة الرمضانية" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldLuminous,
                    textAlign = TextAlign.Center
                )
                if (organizerName.isNotBlank()) {
                    Text(
                        text = "إدارة: $organizerName",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (isLan) "شبكة محلية: $roomLabel" else "معرف الغرفة: $roomLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "البث لم يتم بعد",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "بانتظار تشغيل مدير المسابقة للبث المباشر. ستظهر الأسئلة والنتائج هنا تلقائياً فور بدء البث.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onChangeLink,
                    border = BorderStroke(1.dp, GoldLuminous.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldLuminous),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("viewer_waiting_change_link_button")
                ) {
                    Text("إدخال رابط بث آخر")
                }
            }
        }
    }
}

@Composable
private fun ViewerMessageCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    message: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit,
    secondaryLabel: String = "إعادة المحاولة"
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.1f)),
            border = BorderStroke(1.dp, tint.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(48.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onPrimaryClick,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldLuminous, contentColor = EmeraldDeep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(primaryLabel, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onSecondaryClick,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}

@Composable
private fun ViewerLiveContent(snapshot: LiveBroadcastState) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .testTag("viewer_live_content"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.1f)),
                border = BorderStroke(1.dp, GoldLuminous.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CastConnected,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = snapshot.competitionName,
                                style = MaterialTheme.typography.titleLarge,
                                color = GoldLuminous,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "اليوم ${snapshot.dayId} • الفقرة ${snapshot.sectionNumber}: ${snapshot.sectionName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }

                    val timerDanger = snapshot.timerSecondsLeft in 1..5
                    Surface(
                        color = if (timerDanger) ErrorCrimson else Color(0xFFB5850B),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${snapshot.timerSecondsLeft} ث",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (snapshot.teams.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    snapshot.teams.take(2).forEach { team ->
                        val isActiveTeam = snapshot.activeTeamName.isNotBlank() && snapshot.activeTeamName == team.name
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActiveTeam) GoldLuminous.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.09f)
                            ),
                            border = BorderStroke(
                                width = if (isActiveTeam) 2.dp else 1.dp,
                                color = if (isActiveTeam) GoldLuminous else Color.White.copy(alpha = 0.22f)
                            ),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = team.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = team.totalPoints.toString(),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = GoldLuminous,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        if (snapshot.buzzerWinnerName.isNotBlank()) {
            item {
                Surface(
                    color = GoldLuminous,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = EmeraldDeep)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "أسرع جرس: ${snapshot.buzzerWinnerName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldDeep
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (snapshot.requiredLetter.isNotBlank() || snapshot.surahHint.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (snapshot.requiredLetter.isNotBlank()) {
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50)) {
                                    Text(
                                        text = "الحرف: ${snapshot.requiredLetter}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            if (snapshot.surahHint.isNotBlank()) {
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(50)) {
                                    Text(
                                        text = "سورة: ${snapshot.surahHint}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = snapshot.questionText.ifBlank { "بانتظار طرح السؤال التالي…" },
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    if (snapshot.options.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            snapshot.options.forEachIndexed { idx, option ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${idx + 1}) $option",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (snapshot.showAnswer && snapshot.revealedAnswer.isNotBlank()) {
                        Surface(
                            color = SuccessGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.5.dp, SuccessGreen),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "الإجابة الصحيحة: ${snapshot.revealedAnswer}",
                                style = MaterialTheme.typography.titleLarge,
                                color = SuccessGreen,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (snapshot.organizerName.isNotBlank()) {
            item {
                Text(
                    text = "إدارة وتنظيم: ${snapshot.organizerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
