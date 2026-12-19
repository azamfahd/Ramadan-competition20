package com.example.presentation.screens.display

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

private enum class LanHubTab {
    BROADCAST,
    COMMITTEE
}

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
    var activeTabName by rememberSaveable { mutableStateOf(LanHubTab.BROADCAST.name) }
    val activeTab = remember(activeTabName) {
        LanHubTab.entries.firstOrNull { it.name == activeTabName } ?: LanHubTab.BROADCAST
    }

    if (sessionManager == null) {
        Scaffold(
            topBar = { AppTopBar(title = "البث المحلي والمباشر", onBack = onBackClick) }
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

    fun shareViewerLinks() {
        val shareText = buildString {
            appendLine("روابط مشاهدة المسابقة (مباشر / شبكة محلية Wi-Fi):")
            status.localBroadcastCode?.let { appendLine("رمز البث المحلي للتطبيق: $it") }
            status.tvUrl?.let { appendLine("رابط شاشة التلفاز / العرض (TV): $it") }
            status.baseUrl?.let { appendLine("عنوان الخادم المحلي: $it") }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "مشاركة روابط البث للمشاهدين"))
        }.onFailure {
            copyAndNotify("روابط البث للمشاهدين", shareText)
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "البث المحلي والمباشر",
                onBack = onBackClick,
                actions = {
                    ScreenHelpIconButton(
                        title = "كيف يعمل البث للمشاهدين ولجنة التحكيم؟",
                        description = "تم تنظيم القسم في تبويبتين لسهولة الإدارة:",
                        bullets = listOf(
                            "1) البث المباشر للمشاهدين: لتوليد معرف قاعدة البيانات وتشغيل البث السحابي أو المحلي (Wi-Fi / TV) ومشاركة الروابط.",
                            "2) أعضاء لجنة التحكيم: لإضافة أعضاء اللجنة اختيارياً مع رمز PIN وتخصيص صلاحيات كل عضو.",
                            "ملاحظة: حسابات رؤساء الفرق وجرس السرعة نُقلت بالكامل إلى قسم (وضع رئيس الفريق) لترتيب أفضل."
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                // Sleek 2-tab pill bar pinned above content
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LanHubTabPill(
                            label = "البث للمشاهدين",
                            subtitle = if (status.isRunning) "محلي نشط" else "سحابي ومحلي",
                            icon = Icons.Filled.Tv,
                            selected = activeTab == LanHubTab.BROADCAST,
                            onClick = { activeTabName = LanHubTab.BROADCAST.name },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lan_tab_broadcast")
                        )
                        LanHubTabPill(
                            label = "لجنة التحكيم",
                            subtitle = "الأعضاء والصلاحيات",
                            icon = Icons.Filled.Gavel,
                            selected = activeTab == LanHubTab.COMMITTEE,
                            onClick = { activeTabName = LanHubTab.COMMITTEE.name },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lan_tab_committee")
                        )
                    }
                }

                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "lan_hub_tab_content",
                    modifier = Modifier.weight(1f)
                ) { currentTab ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (currentTab) {
                            LanHubTab.BROADCAST -> {
                                item {
                                    ScreenGuideCard(
                                        title = "البث المباشر للمشاهدين والتلفاز",
                                        summary = "يمكنك البث عبر الإنترنت لكل المشاهدين أو محلياً عبر شبكة Wi-Fi بدون إنترنت، مع عرض السؤال والعداد دون كشف الإجابة.",
                                        bullets = listOf(
                                            "1) ولّد معرف قاعدة البيانات ورابط البث السحابي ثم اضغط تشغيل البث المباشر.",
                                            "2) شغّل البث المحلي لعرض رابط التلفاز الذكي (TV) ورمز البث المحلي (LB-...)."
                                        )
                                    )
                                }

                                item {
                                    CloudRoomAndCommitteePanel(
                                        lanTvUrl = status.tvUrl,
                                        section = CloudPanelSection.BROADCAST_ONLY,
                                        onMessage = { msg ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(msg)
                                            }
                                        }
                                    )
                                }

                                // Local Wi-Fi Server Control Card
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
                                                            text = if (status.isRunning) "البث المحلي نشط الآن (Wi-Fi)" else "البث المحلي متوقف",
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
                                                    Text(if (status.isRunning) "إيقاف المحلي" else "تشغيل البث المحلي")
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

                                // Viewer Local Links & Code Card
                                item {
                                    Card(
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                text = "روابط ورمز المشاهدين على الشبكة المحلية",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )

                                            if (status.isRunning) {
                                                status.localBroadcastCode?.let { code ->
                                                    LocalUrlCopyRow(
                                                        icon = Icons.Filled.Wifi,
                                                        title = "رمز البث المحلي (للتطبيق: مشاهد أو لجنة التحكيم)",
                                                        url = code,
                                                        testTag = "lan_copy_local_code_button",
                                                        onCopy = { copyAndNotify("رمز البث المحلي", code) }
                                                    )
                                                }
                                                status.tvUrl?.let { url ->
                                                    LocalUrlCopyRow(
                                                        icon = Icons.Filled.Tv,
                                                        title = "رابط متصفح التلفاز الذكي والمشاهدين (TV)",
                                                        url = url,
                                                        testTag = "lan_copy_tv_url_button",
                                                        onCopy = { copyAndNotify("رابط التلفاز", url) }
                                                    )
                                                }
                                                status.baseUrl?.let { base ->
                                                    LocalUrlCopyRow(
                                                        icon = Icons.Filled.Wifi,
                                                        title = "عنوان الخادم المحلي المباشر",
                                                        url = base,
                                                        testTag = "lan_copy_base_url_button",
                                                        onCopy = { copyAndNotify("عنوان الخادم", base) }
                                                    )
                                                }

                                                OutlinedButton(
                                                    onClick = { shareViewerLinks() },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .testTag("lan_share_links_button")
                                                ) {
                                                    Icon(Icons.Filled.Share, contentDescription = null)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("مشاركة روابط البث للمشاهدين")
                                                }
                                            } else {
                                                Text(
                                                    text = "شغّل البث المحلي بالأعلى لعرض رمز البث المحلي ورابط شاشة التلفاز والمشاهدين.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                // Subtle pointer card to Team Leader Mode
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Groups,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "إدارة حسابات رؤساء الفرق والجرس",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "نُقلت إلى قسم (وضع رئيس الفريق) لترتيب أوضح.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = onOpenTeamClient,
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("lan_open_team_client_button")
                                            ) {
                                                Text("فتح القسم")
                                            }
                                        }
                                    }
                                }
                            }

                            LanHubTab.COMMITTEE -> {
                                item {
                                    ScreenGuideCard(
                                        title = "أعضاء لجنة التحكيم وصلاحياتهم (اختياري)",
                                        summary = "يمكنك إدارة المسابقة بمفردك أو إضافة أعضاء لجنة التحكيم برمز PIN وتحديد صلاحية كل عضو للتحكم في الجلسة أو الأسئلة أو النقاط.",
                                        bullets = listOf(
                                            "• يتصل العضو من زر (طلب التفعيل والإدارة ← لجنة التحكيم) في بوابة الدخول.",
                                            "• يدعم الاتصال السحابي أو المحلي بلصق رابط/رمز البث المحلي (LB-...)."
                                        )
                                    )
                                }

                                item {
                                    CloudRoomAndCommitteePanel(
                                        lanTvUrl = status.tvUrl,
                                        section = CloudPanelSection.COMMITTEE_ONLY,
                                        onOpenBroadcastTab = { activeTabName = LanHubTab.BROADCAST.name },
                                        onMessage = { msg ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(msg)
                                            }
                                        }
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
private fun LanHubTabPill(
    label: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(58.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        shadowElevation = if (selected) 3.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun LocalUrlCopyRow(
    icon: ImageVector,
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
