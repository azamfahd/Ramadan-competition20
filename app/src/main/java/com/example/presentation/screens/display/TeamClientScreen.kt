package com.example.presentation.screens.display

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.RamadanQuizApp
import com.example.data.network.LanSessionManager
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ScreenGuideCard
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.GoldBurnished
import com.example.presentation.theme.SuccessGreen
import kotlinx.coroutines.launch

@Composable
fun TeamClientScreen(
    onBackClick: () -> Unit,
    sessionManager: LanSessionManager? = (LocalContext.current.applicationContext as? RamadanQuizApp)?.container?.lanSessionManager
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun copyAndNotify(label: String, text: String) {
        clipboard.setText(AnnotatedString(text))
        scope.launch {
            snackbarHostState.showSnackbar("تم نسخ $label")
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "وضع رئيس الفريق",
                onBack = onBackClick,
                actions = {
                    if (sessionManager != null) {
                        IconButton(
                            onClick = { sessionManager.refreshLocalIp() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("team_mode_refresh_ip_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "تحديث عنوان الشبكة")
                        }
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
            if (sessionManager == null) {
                Text("تعذر تهيئة خدمة الشبكة المحلية لرؤساء الفرق")
                return@Box
            }

            val status by sessionManager.status.collectAsStateWithLifecycle()

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    ScreenGuideCard(
                        title = "إدارة رؤساء الفرق وجرس السرعة",
                        summary = "من هنا يشغّل المدير البث المحلي ويولّد رمز الدخول (LB-...) وينشئ اسم وكلمة مرور رئيس كل فريق، ويتابع جرس السرعة والأجهزة المتصلة.",
                        bullets = listOf(
                            "1) شغّل البث المحلي لتوليد الرمز (LB-...).",
                            "2) أنشئ بيانات رئيس الفريق الأول والثاني وشارك البطاقة معهما.",
                            "3) يدخل كل رئيس فريق من تبويبة (رئيس الفريق) في بوابة الدخول أو عبر رابط المتصفح."
                        )
                    )
                }

                // Quick Local Broadcast Toggle Card for Team Leaders
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (status.isRunning) {
                                SuccessGreen.copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (status.isRunning) SuccessGreen.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Wifi,
                                        contentDescription = null,
                                        tint = if (status.isRunning) SuccessGreen else MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = if (status.isRunning) "نقطة البث المحلي نشطة" else "نقطة البث المحلي متوقفة",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "تشغّل الاتصال المحلي للفرق وتولّد الرمز (LB-...) تلقائياً",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (status.isRunning) SuccessGreen else MaterialTheme.colorScheme.outlineVariant
                                ) {
                                    Text(
                                        text = if (status.isRunning) "متصل" else "متوقف",
                                        color = if (status.isRunning) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (!status.errorMessage.isNullOrBlank()) {
                                Surface(
                                    color = ErrorCrimson.copy(alpha = 0.12f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = status.errorMessage ?: "",
                                        color = ErrorCrimson,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            LanProtocolSelector(
                                useHttps = status.useHttps,
                                onSelectHttps = { enabled -> sessionManager.setProtocolHttps(enabled) }
                            )

                            Button(
                                onClick = {
                                    if (status.isRunning) {
                                        sessionManager.stopServer()
                                    } else {
                                        sessionManager.startServer()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (status.isRunning) ErrorCrimson else MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("team_mode_toggle_server_button")
                            ) {
                                Icon(
                                    imageVector = if (status.isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (status.isRunning) "إيقاف البث المحلي" else "تشغيل البث المحلي وتوليد الرمز")
                            }
                        }
                    }
                }

                // Team 1 & Team 2 Leader Accounts Card
                item {
                    val liveTeams = remember(context) {
                        (context.applicationContext as? RamadanQuizApp)?.container?.audienceDisplayHolder?.snapshot?.value?.teams.orEmpty()
                    }
                    TeamLeadersManagerCard(
                        localBroadcastCode = status.localBroadcastCode,
                        localBaseUrl = status.baseUrl,
                        isServerRunning = status.isRunning,
                        defaultTeam1Name = liveTeams.getOrNull(0)?.name.orEmpty().ifBlank { "الفريق الأول" },
                        defaultTeam2Name = liveTeams.getOrNull(1)?.name.orEmpty().ifBlank { "الفريق الثاني" },
                        onMessage = { msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    )
                }

                // Optional Browser PIN & Team URL Card (PIN stays hidden until joining is enabled)
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.dp,
                            if (status.allowTeamJoin) SuccessGreen.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = GoldBurnished.copy(alpha = 0.09f),
                                border = BorderStroke(1.dp, GoldBurnished.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Security,
                                        contentDescription = null,
                                        tint = GoldBurnished,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "شغّل المسابقة على شبكة Wi-Fi خاصة بالمكان أو نقطة اتصال موثوقة وتجنّب الشبكات العامة المفتوحة، ولا تُظهر رمز الجلسة (PIN) قبل تفعيل السماح بالانضمام.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "السماح بانضمام الفرق بالرمز الآن",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (status.allowTeamJoin) {
                                            "الانضمام مفتوح — أغلقه بعد دخول الفرق لإخفاء الرمز"
                                        } else {
                                            "الانضمام مغلق حالياً والرمز مخفي لحماية الجلسة"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = status.allowTeamJoin,
                                    onCheckedChange = { allowed ->
                                        sessionManager.setAllowTeamJoin(allowed)
                                    },
                                    modifier = Modifier.testTag("lan_allow_team_join_switch")
                                )
                            }

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "رمز الجلسة (6 أرقام غير مكررة)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (!status.allowTeamJoin || !status.isPinRevealed) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = if (status.allowTeamJoin && status.isPinRevealed) status.pinCode else "• • • • • •",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (status.allowTeamJoin && status.isPinRevealed) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (!status.allowTeamJoin) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("فعّل (السماح بانضمام الفرق) أولاً لإظهار رمز الجلسة.")
                                                }
                                            } else {
                                                sessionManager.setPinRevealed(!status.isPinRevealed)
                                            }
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("lan_toggle_pin_visibility_button")
                                    ) {
                                        Icon(
                                            imageVector = if (status.allowTeamJoin && status.isPinRevealed) {
                                                Icons.Filled.VisibilityOff
                                            } else {
                                                Icons.Filled.Visibility
                                            },
                                            contentDescription = if (status.isPinRevealed) "إخفاء الرمز" else "إظهار الرمز"
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { sessionManager.regeneratePin() },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("lan_regenerate_pin_button")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تجديد")
                                    }
                                }
                            }

                            if (status.isRunning) {
                                status.teamUrl?.let { url ->
                                    LocalUrlCopyRow(
                                        icon = Icons.Filled.Devices,
                                        title = "رابط متصفح هواتف رؤساء الفرق",
                                        url = url,
                                        testTag = "lan_copy_team_url_button",
                                        onCopy = { copyAndNotify("رابط رئيس الفريق", url) }
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (!status.allowTeamJoin) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("فعّل (السماح بانضمام الفرق) أولاً قبل مشاركة رمز الجلسة.")
                                            }
                                            return@OutlinedButton
                                        }
                                        val text = buildString {
                                            appendLine("🏆 دخول رؤساء الفرق — المسابقة الرمضانية")
                                            status.localBroadcastCode?.let { appendLine("رمز البث المحلي للتطبيق: $it") }
                                            status.teamUrl?.let { appendLine("رابط متصفح رؤساء الفرق: $it") }
                                            appendLine("رمز الجلسة (6 أرقام): ${status.pinCode}")
                                            appendLine("⚠️ تنبيه: هذا الرابط والرمز خاصان بالقاعة فقط — لا تشاركهما علناً.")
                                        }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, text)
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(intent, "مشاركة بيانات رؤساء الفرق"))
                                        }.onFailure {
                                            copyAndNotify("بيانات رؤساء الفرق", text)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("team_mode_share_links_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("مشاركة رابط ورمز الفرق")
                                }
                            } else {
                                Text(
                                    text = "شغّل البث المحلي بالأعلى لإظهار رابط متصفح هواتف رؤساء الفرق.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Live Buzzer Queue Card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    Text("جرس السرعة المباشر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { sessionManager.resetQuestionRound() },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("lan_reset_buzzer_button")
                                ) {
                                    Text("تصفير الجرس")
                                }
                            }

                            val winner = status.buzzerWinner
                            if (winner == null) {
                                Text(
                                    text = "الجرس جاهز — بانتظار ضغط أحد رؤساء الفرق.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Surface(
                                    color = SuccessGreen.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, SuccessGreen),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "الأسرع: ${winner.teamName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                                status.buzzerQueue.drop(1).forEachIndexed { idx, press ->
                                    Text(
                                        text = "${idx + 2}. ${press.teamName} (+${press.deltaMs} مللي ثانية)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (status.teamSubmissions.isNotEmpty()) {
                                Text(
                                    text = "الإجابات المستلمة من الفرق:",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                status.teamSubmissions.values.forEach { sub ->
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${sub.teamName}: ${sub.answerText}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Connected Team Leader Devices
                item {
                    Text(
                        text = "أجهزة رؤساء الفرق المتصلة (${status.connectedClients.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (status.connectedClients.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "لم ينضم أي رئيس فريق بعد. اطلب من رئيس كل فريق الدخول عبر تبويبة (رئيس الفريق) من بوابة الدخول أو عبر رابط المتصفح.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(
                        items = status.connectedClients,
                        key = { "${it.teamId}_${it.deviceName}_${it.joinedAtMs}" }
                    ) { client ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(client.teamName, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = client.deviceName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = SuccessGreen.copy(alpha = 0.14f),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "متصل",
                                        color = SuccessGreen,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
