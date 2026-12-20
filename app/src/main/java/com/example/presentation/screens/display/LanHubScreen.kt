package com.example.presentation.screens.display

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.RamadanQuizApp
import com.example.data.network.LanSessionManager
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ScreenGuideCard
import com.example.presentation.common.components.ScreenHelpIconButton
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.GoldBurnished
import com.example.presentation.theme.SuccessGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LanHubTab {
    LOCAL,
    EXTERNAL,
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
    var activeTabName by rememberSaveable { mutableStateOf(LanHubTab.LOCAL.name) }
    val activeTab = remember(activeTabName) {
        LanHubTab.entries.firstOrNull { it.name == activeTabName } ?: LanHubTab.LOCAL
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
            if (status.useHttps) {
                status.certUrl?.let { appendLine("شهادة الأمان للمتصفح: $it") }
            }
            appendLine("⚠️ تنبيه: هذه الروابط خاصة بنطاق القاعة والحضور فقط — يُرجى عدم مشاركتها علناً.")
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

    fun shareCertificateFile() {
        scope.launch {
            val file = withContext(Dispatchers.IO) { sessionManager.exportCertificateFile() }
            if (file == null) {
                snackbarHostState.showSnackbar("تعذر تصدير ملف الشهادة المحلية")
                return@launch
            }
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/x-x509-ca-cert"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "شهادة الأمان المحلية - المسابقة الرمضانية")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "تثبيت أو مشاركة شهادة HTTPS المحلية"))
            }.onFailure {
                status.certUrl?.let { copyAndNotify("رابط تنزيل الشهادة", it) }
            }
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
                // Sleek 3-tab pill bar separating Local Wi-Fi, External Cloud, and Committee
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
                            label = "محلي Wi-Fi",
                            subtitle = if (status.isRunning) "نشط الآن" else "بدون إنترنت",
                            icon = Icons.Filled.Wifi,
                            selected = activeTab == LanHubTab.LOCAL,
                            onClick = { activeTabName = LanHubTab.LOCAL.name },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lan_tab_broadcast")
                        )
                        LanHubTabPill(
                            label = "بث خارجي",
                            subtitle = "عبر الإنترنت",
                            icon = Icons.Filled.Tv,
                            selected = activeTab == LanHubTab.EXTERNAL,
                            onClick = { activeTabName = LanHubTab.EXTERNAL.name },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lan_tab_external")
                        )
                        LanHubTabPill(
                            label = "التحكيم",
                            subtitle = "الأعضاء",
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
                            LanHubTab.LOCAL -> {
                                item {
                                    ScreenGuideCard(
                                        title = "البث المحلي داخل القاعة (بدون إنترنت)",
                                        summary = "يبث الأسئلة والمؤقت والنقاط عبر Wi-Fi أو التلفاز الذكي وشاشة الجهاز بدون إنترنت، ويعرض نفس الشاشة المتزامنة مع البث الخارجي لحظياً.",
                                        bullets = listOf(
                                            "1) شغّل البث المحلي لعرض رمز الدخول السريع (LB-...) ورابط التلفاز (TV).",
                                            "2) أي مشاهد أو عضو لجنة يدخل بالرمز (LB-...) يرى نفس العرض ولا يحتاج لإدخال معرف قاعدة البيانات."
                                        )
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

                                            val onTrustedLocalWifi = remember(context, status.hostIp) {
                                                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                                                val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                                                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                                                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true ||
                                                    (!status.hostIp.isNullOrBlank() && status.hostIp != "127.0.0.1")
                                            }

                                            LanProtocolSelector(
                                                useHttps = status.useHttps,
                                                onSelectHttps = { enabled -> sessionManager.setProtocolHttps(enabled) }
                                            )

                                            if (status.isRunning) {
                                                Surface(
                                                    color = SuccessGreen.copy(alpha = 0.1f),
                                                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.4f)),
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(10.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.CheckCircle,
                                                            contentDescription = null,
                                                            tint = SuccessGreen,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Text(
                                                            text = if (status.nsdRegistered && !status.nsdServiceName.isNullOrBlank()) {
                                                                "الاكتشاف التلقائي نشط (mDNS): يظهر «${status.nsdServiceName}» تلقائياً في أجهزة اللجنة والفرق والمشاهدين على نفس شبكة Wi-Fi."
                                                            } else {
                                                                "الاكتشاف التلقائي على Wi-Fi (mDNS) مفعّل — ستظهر المسابقة في أجهزة الحضور على نفس الشبكة دون الحاجة للكتابة."
                                                            },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }

                                            Surface(
                                                color = if (onTrustedLocalWifi) GoldBurnished.copy(alpha = 0.09f)
                                                else ErrorCrimson.copy(alpha = 0.09f),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (onTrustedLocalWifi) GoldBurnished.copy(alpha = 0.4f)
                                                    else ErrorCrimson.copy(alpha = 0.4f)
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Icon(
                                                        imageVector = if (status.useHttps) Icons.Filled.Lock else Icons.Filled.Security,
                                                        contentDescription = null,
                                                        tint = if (onTrustedLocalWifi) GoldBurnished else ErrorCrimson,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = if (status.useHttps) {
                                                            "الوضع المشفر (HTTPS + WSS): يُشفّر الاتصال محلياً بشهادة ذاتية التوقيع دون إنترنت. يتحقق التطبيق من بصمة الشهادة تلقائياً، وللمتصفحات الحديثة يمكنك مشاركة ملف الشهادة (.crt) أدناه."
                                                        } else {
                                                            "أمان الشبكة المحلية: وضع HTTP السريع بدون شهادات هو الأنسب للقاعات المغلقة والتلفاز الذكي؛ استخدم شبكة Wi-Fi خاصة وتجنّب الشبكات العامة المفتوحة، أو فعّل HTTPS+WSS أعلاه عند الحاجة."
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurface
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
                                                        icon = if (status.useHttps) Icons.Filled.Lock else Icons.Filled.Wifi,
                                                        title = if (status.useHttps) "عنوان الخادم المحلي المشفر (HTTPS)" else "عنوان الخادم المحلي المباشر",
                                                        url = base,
                                                        testTag = "lan_copy_base_url_button",
                                                        onCopy = { copyAndNotify("عنوان الخادم", base) }
                                                    )
                                                }
                                                status.wsUrl?.let { ws ->
                                                    LocalUrlCopyRow(
                                                        icon = Icons.Filled.Wifi,
                                                        title = if (status.useHttps) "قناة التحديث الفوري (WSS الآمنة)" else "قناة التحديث الفوري (WebSocket)",
                                                        url = ws,
                                                        testTag = "lan_copy_ws_url_button",
                                                        onCopy = { copyAndNotify("رابط WebSocket", ws) }
                                                    )
                                                }
                                                if (status.useHttps && !status.shortTlsFingerprint.isNullOrBlank()) {
                                                    Surface(
                                                        shape = MaterialTheme.shapes.medium,
                                                        color = SuccessGreen.copy(alpha = 0.08f),
                                                        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f)),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(12.dp),
                                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Text(
                                                                text = "بصمة شهادة الجلسة (SHA-256): ${status.shortTlsFingerprint}",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontFamily = FontFamily.Monospace,
                                                                fontWeight = FontWeight.Bold,
                                                                color = SuccessGreen
                                                            )
                                                            OutlinedButton(
                                                                onClick = { shareCertificateFile() },
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .height(48.dp)
                                                                    .testTag("lan_share_cert_button")
                                                            ) {
                                                                Icon(Icons.Filled.Security, contentDescription = null)
                                                                Spacer(Modifier.width(8.dp))
                                                                Text("مشاركة / تثبيت شهادة الأمان للمتصفحات (.crt)")
                                                            }
                                                        }
                                                    }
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

                            LanHubTab.EXTERNAL -> {
                                item {
                                    ScreenGuideCard(
                                        title = "البث الخارجي عبر الإنترنت",
                                        summary = "يتيح للمشاهدين وأعضاء اللجنة خارج القاعة المتابعة عبر الإنترنت بنفس العرض المتزامن تماماً مع البث المحلي (Wi-Fi) ونفس جرس السرعة والنقاط.",
                                        bullets = listOf(
                                            "1) ولّد معرف الغرفة ورابط البث الخارجي ثم اضغط تشغيل البث المباشر.",
                                            "2) يرى المشاهد عبر الإنترنت والمشاهد عبر الشبكة المحلية نفس السؤال والمؤقت في نفس اللحظة."
                                        )
                                    )
                                }

                                item {
                                    CloudRoomAndCommitteePanel(
                                        lanTvUrl = null,
                                        section = CloudPanelSection.BROADCAST_ONLY,
                                        onMessage = { msg ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(msg)
                                            }
                                        }
                                    )
                                }
                            }

                            LanHubTab.COMMITTEE -> {
                                item {
                                    ScreenGuideCard(
                                        title = "أعضاء لجنة التحكيم وصلاحياتهم (اختياري)",
                                        summary = "يمكنك إدارة المسابقة بمفردك أو إضافة أعضاء لجنة التحكيم برمز PIN وتحديد صلاحية كل عضو للتحكم في الجلسة أو الأسئلة أو النقاط.",
                                        bullets = listOf(
                                            "• يتصل العضو من زر (طلب التفعيل والإدارة ← لجنة التحكيم) في بوابة الدخول.",
                                            "• إذا أدخل العضو الرمز المحلي (LB-...) فلن يحتاج لإدخال معرف قاعدة البيانات؛ والعمل متزامن في كلتا الحالتين."
                                        )
                                    )
                                }

                                item {
                                    CloudRoomAndCommitteePanel(
                                        lanTvUrl = status.tvUrl,
                                        section = CloudPanelSection.COMMITTEE_ONLY,
                                        onOpenBroadcastTab = { activeTabName = LanHubTab.EXTERNAL.name },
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

@Composable
internal fun LanProtocolSelector(
    useHttps: Boolean,
    onSelectHttps: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "بروتوكول البث المحلي (HTTP سريع / HTTPS+WSS اختياري)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { onSelectHttps(false) },
                shape = RoundedCornerShape(12.dp),
                color = if (!useHttps) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (!useHttps) 1.5.dp else 1.dp,
                    color = if (!useHttps) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("lan_protocol_http_button")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "HTTP سريع",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (!useHttps) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "بدون شهادات (افتراضي)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!useHttps) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                onClick = { onSelectHttps(true) },
                shape = RoundedCornerShape(12.dp),
                color = if (useHttps) SuccessGreen else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (useHttps) 1.5.dp else 1.dp,
                    color = if (useHttps) SuccessGreen else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("lan_protocol_https_button")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "HTTPS + WSS",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (useHttps) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "تشفير محلي اختياري",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (useHttps) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
