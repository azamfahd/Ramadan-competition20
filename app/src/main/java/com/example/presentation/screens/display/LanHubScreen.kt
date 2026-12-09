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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.RamadanQuizApp
import com.example.data.network.LanSessionManager
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ScreenGuideCard
import com.example.presentation.common.components.ScreenHelpIconButton
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen
import kotlinx.coroutines.launch

@Composable
fun LanHubScreen(
    onBackClick: () -> Unit,
    onOpenTeamClient: () -> Unit,
    onOpenLocalAudienceDisplay: () -> Unit,
    sessionManager: LanSessionManager? = (LocalContext.current.applicationContext as? RamadanQuizApp)?.container?.lanSessionManager
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (sessionManager == null) {
        Scaffold(
            topBar = { AppTopBar(title = "البث المحلي (LAN)", onBack = onBackClick) }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("تعذر تهيئة خدمة الشبكة المحلية")
            }
        }
        return
    }

    val status by sessionManager.status.collectAsStateWithLifecycle()

    fun copyAndNotify(label: String, text: String) {
        clipboard.setText(AnnotatedString(text))
        scope.launch {
            snackbarHostState.showSnackbar("تم نسخ $label")
        }
    }

    fun shareLinks() {
        val shareText = buildString {
            appendLine("روابط المسابقة على الشبكة المحلية (Wi-Fi / نقطة اتصال):")
            status.tvUrl?.let { appendLine("شاشة التلفاز / العرض: $it") }
            status.teamUrl?.let { appendLine("شاشة رئيس الفريق: $it") }
            appendLine("رمز الدخول (PIN): ${status.pinCode}")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة روابط الشبكة المحلية"))
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "غرفة البث وفرق الشبكة (LAN)",
                onBack = onBackClick,
                actions = {
                    ScreenHelpIconButton(
                        title = "كيف يعمل البث للمتسابقين والمشاهدين؟",
                        description = "يعمل البث المحلي عبر شبكة Wi-Fi أو نقطة الاتصال الشخصية بدون الحاجة للإنترنت:",
                        bullets = listOf(
                            "1) مدير المسابقة: يشغّل الخادم المحلي هنا ثم يبدأ الجلسة لإظهار الأسئلة والتحكم بالوقت والنقاط.",
                            "2) المشاهدون والتلفاز (TV): يفتحون رابط التلفاز في متصفح الشاشة لعرض السؤال والعداد والنتائج دون كشف الإجابة.",
                            "3) المتسابقون ورؤساء الفرق: يفتحون رابط الفرق أو شاشة رئيس الفريق داخل التطبيق مع رمز PIN لإرسال الجرس والإجابة."
                        ),
                        testTag = "lan_help_button"
                    )
                    IconButton(
                        onClick = { sessionManager.refreshLocalIp() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("lan_refresh_ip_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "تحديث عنوان الشبكة")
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
                item {
                    ScreenGuideCard(
                        title = "الفرق بين مدير المسابقة وشاشة الجمهور والفرق",
                        summary = "جهاز المدير يبث السؤال والنتائج لحظياً عبر Wi-Fi؛ شاشة الجمهور تعرض السؤال دون الإجابة، وهواتف الفرق ترسل جرس السرعة والإجابات.",
                        bullets = listOf(
                            "شغّل البث المحلي أولاً، ثم شارك رابط التلفاز مع شاشة العرض ورابط الفرق + رمز PIN مع رؤساء الفريقين.",
                            "يمكن لمتابعي المسابقة عبر السحابة أيضاً متابعة شاشة العرض من أجهزتهم."
                        )
                    )
                }

                item {
                    Card(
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
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Wifi,
                                        contentDescription = null,
                                        tint = if (status.isRunning) SuccessGreen else MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = if (status.isRunning) "الخادم المحلي نشط الآن" else "الخادم المحلي متوقف",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "بدون إنترنت — عبر نفس شبكة Wi-Fi أو نقطة الاتصال",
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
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
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("lan_toggle_server_button")
                                ) {
                                    Icon(
                                        imageVector = if (status.isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (status.isRunning) "إيقاف البث" else "تشغيل البث المحلي")
                                }

                                OutlinedButton(
                                    onClick = onOpenLocalAudienceDisplay,
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("lan_open_hdmi_display_button")
                                ) {
                                    Icon(Icons.Filled.Cast, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("شاشة الجهاز")
                                }
                            }
                        }
                    }
                }

                // PIN & URLs Card
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "رمز الجلسة (PIN) لهواتف رؤساء الفرق",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = status.pinCode,
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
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
                                    Text("تجديد الرمز")
                                }
                            }

                            if (status.isRunning) {
                                status.tvUrl?.let { url ->
                                    UrlRowCard(
                                        icon = Icons.Filled.Tv,
                                        title = "رابط متصفح التلفاز الذكي (TV)",
                                        url = url,
                                        testTag = "lan_copy_tv_url_button",
                                        onCopy = { copyAndNotify("رابط التلفاز", url) }
                                    )
                                }
                                status.teamUrl?.let { url ->
                                    UrlRowCard(
                                        icon = Icons.Filled.Devices,
                                        title = "رابط متصفح هواتف رؤساء الفرق",
                                        url = url,
                                        testTag = "lan_copy_team_url_button",
                                        onCopy = { copyAndNotify("رابط رئيس الفريق", url) }
                                    )
                                }
                                status.baseUrl?.let { base ->
                                    UrlRowCard(
                                        icon = Icons.Filled.Wifi,
                                        title = "عنوان التطبيق (عند استخدام وضع الفريق داخل التطبيق)",
                                        url = base,
                                        testTag = "lan_copy_base_url_button",
                                        onCopy = { copyAndNotify("عنوان الخادم", base) }
                                    )
                                }

                                OutlinedButton(
                                    onClick = { shareLinks() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("lan_share_links_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("مشاركة الروابط والرمز")
                                }
                            } else {
                                Text(
                                    text = "شغّل البث المحلي لعرض روابط التلفاز وهوّاتف الفرق.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Live Buzzer Queue Card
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                    Text("تصفير الجرس والإجابات")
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
                                    text = "الإجابات المستلمة عبر الشبكة:",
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

                // Connected Clients Section
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "أجهزة رؤساء الفرق المتصلة (${status.connectedClients.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = onOpenTeamClient,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("lan_open_team_client_button")
                        ) {
                            Text("فتح وضع رئيس الفريق")
                        }
                    }
                }

                if (status.connectedClients.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "لم ينضم أي جهاز رئيس فريق بعد. اطلب من رئيس كل فريق فتح رابط المتصفح أعلاه أو استخدام \"وضع رئيس الفريق\" من نفس التطبيق.",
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
                        Card(modifier = Modifier.fillMaxWidth()) {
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

@Composable
private fun UrlRowCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    url: String,
    testTag: String,
    onCopy: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(url, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            IconButton(
                onClick = onCopy,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ $title")
            }
        }
    }
}
