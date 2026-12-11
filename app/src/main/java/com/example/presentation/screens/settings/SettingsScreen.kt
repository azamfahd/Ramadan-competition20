package com.example.presentation.screens.settings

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.RamadanQuizApp
import com.example.data.preferences.CloudBackupPrefsState
import com.example.data.preferences.LocalTrialState
import com.example.data.repository.AccountVerificationResult
import com.example.di.appViewModel
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserAccessSession
import com.example.presentation.auth.GoogleAuthHelper
import com.example.presentation.auth.GoogleAuthHelper.authStateFlow
import com.example.presentation.auth.GoogleContinueButton
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ConfirmDialog
import com.example.presentation.common.components.ScreenGuideCard
import com.example.presentation.theme.GoldLuminous
import com.example.updates.InAppUpdateDialog
import com.example.updates.InAppUpdateDownloader
import com.example.updates.ReleaseUpdateMonitor
import com.example.updates.UpdateCheckResult
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSectionConfigClick: () -> Unit = {},
    onGuideClick: () -> Unit = {},
    onBackupClick: () -> Unit = {},
    onExportClick: () -> Unit = {},
    onAuditLogClick: () -> Unit = {},
    onAnalyticsClick: () -> Unit = {},
    onOwnerAdminClick: () -> Unit = {},
    onBeforeGoogleSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
    userAccess: UserAccessSession = UserAccessSession.previewManager(),
    viewModel: SettingsViewModel = appViewModel {
        SettingsViewModel(
            getSettings = it.useCases.getSettings,
            updateSettings = it.useCases.updateSettings,
            resetData = it.useCases.resetSessionData
        )
    }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val availableUpdate by ReleaseUpdateMonitor.availableUpdateFlow.collectAsStateWithLifecycle()
    val isCheckingUpdates by ReleaseUpdateMonitor.isCheckingFlow.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showResetDialog by remember { mutableStateOf(false) }
    var showManualUpdateDialog by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var isVerifyingDb by remember { mutableStateOf(false) }
    var googleError by remember { mutableStateOf<String?>(null) }
    var dbVerificationMessage by remember { mutableStateOf<String?>(null) }
    var dbVerificationVerified by remember { mutableStateOf<Boolean?>(null) }

    val appContainer = remember(context) {
        (context.applicationContext as? RamadanQuizApp)?.container
    }
    val firebaseUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = runCatching { Firebase.auth.currentUser }.getOrNull())
    val cloudBackupPrefs by remember(appContainer) {
        appContainer?.localCloudBackupPrefs?.prefsFlow ?: kotlinx.coroutines.flow.flowOf(CloudBackupPrefsState())
    }.collectAsStateWithLifecycle(initialValue = CloudBackupPrefsState())

    val verifyAccountInDatabase: (FirebaseUser) -> Unit = { user ->
        val container = appContainer
        if (container != null && !isVerifyingDb) {
            scope.launch {
                isVerifyingDb = true
                googleError = null
                when (
                    val res = container.activationRepository.verifyGoogleAccountWithDatabase(
                        user = user,
                        deviceSignatureKey = container.deviceSignatureInfo.deviceSignatureKey
                    )
                ) {
                    is AccountVerificationResult.OwnerVerified -> {
                        dbVerificationVerified = true
                        dbVerificationMessage =
                            "تم التحقق من قاعدة البيانات: حساب المالك موثّق (${res.email}). يمكنك الآن فتح لوحة المالك."
                    }
                    is AccountVerificationResult.ActivationVerified -> {
                        dbVerificationVerified = true
                        dbVerificationMessage =
                            "تم التحقق من قاعدة البيانات: الاشتراك مفعّل (${res.activation.approvedRole.titleAr}) ومرتبط بالبريد (${res.activation.email})."
                    }
                    is AccountVerificationResult.PendingReview -> {
                        dbVerificationVerified = false
                        dbVerificationMessage =
                            "نتيجة الفحص من قاعدة البيانات: طلب التفعيل لهذا الحساب ما زال قيد المراجعة."
                    }
                    is AccountVerificationResult.RejectedOrSuspended -> {
                        dbVerificationVerified = false
                        dbVerificationMessage = if (res.isExpired) {
                            "نتيجة الفحص من قاعدة البيانات: انتهت مدة اشتراك هذا الحساب."
                        } else {
                            "نتيجة الفحص من قاعدة البيانات: حالة الحساب (${res.activation.status.titleAr})."
                        }
                    }
                    is AccountVerificationResult.DeviceMismatch -> {
                        dbVerificationVerified = false
                        dbVerificationMessage =
                            "نتيجة الفحص من قاعدة البيانات: هذا الحساب مقيد بجهاز آخر (${res.activation.boundDeviceKey})."
                    }
                    AccountVerificationResult.NotActivated -> {
                        dbVerificationVerified = false
                        dbVerificationMessage =
                            "نتيجة الفحص من قاعدة البيانات: لا يوجد اشتراك مرتبط بالبريد (${user.email.orEmpty()}) حتى الآن."
                    }
                    is AccountVerificationResult.Error -> {
                        dbVerificationVerified = false
                        googleError = res.message
                    }
                }
                isVerifyingDb = false
            }
        }
    }

    LaunchedEffect(firebaseUser?.uid) {
        val current = firebaseUser
        if (current != null) {
            verifyAccountInDatabase(current)
        } else {
            dbVerificationMessage = null
            dbVerificationVerified = null
        }
    }

    var compName by remember(settings.competitionName) { mutableStateOf(settings.competitionName) }
    var organizerName by remember(settings.organizerName) { mutableStateOf(settings.organizerName) }
    var hijriYear by remember(settings.hijriYear) { mutableStateOf(settings.hijriYear) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.Info -> snackbar.showSnackbar(event.text)
                is SettingsEvent.Error -> snackbar.showSnackbar(event.text)
            }
        }
    }

    Scaffold(
        topBar = { AppTopBar(title = "الإعدادات", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (userAccess.uid != "preview") {
                    item {
                        SettingsAccountAccessCard(
                            userAccess = userAccess,
                            firebaseUser = firebaseUser,
                            isGoogleLoading = isGoogleLoading,
                            isVerifyingDb = isVerifyingDb,
                            googleError = googleError,
                            dbVerificationMessage = dbVerificationMessage,
                            dbVerificationVerified = dbVerificationVerified,
                            cloudBackupPrefs = cloudBackupPrefs,
                            onGoogleSignInClick = {
                                googleError = null
                                onBeforeGoogleSignIn()
                                scope.launch {
                                    GoogleAuthHelper.onGoogleSignInClicked(
                                        context = context,
                                        onLoading = { isGoogleLoading = it },
                                        onError = { googleError = it }
                                    )
                                }
                            },
                            onVerifyWithDatabaseClick = {
                                firebaseUser?.let { verifyAccountInDatabase(it) }
                            },
                            onCloudBackupClick = onBackupClick,
                            onGoogleSignOutClick = {
                                scope.launch {
                                    GoogleAuthHelper.signOut(context)
                                    dbVerificationMessage = null
                                    dbVerificationVerified = null
                                    googleError = null
                                }
                            },
                            onOwnerAdminClick = onOwnerAdminClick,
                            onRequestActivationClick = onSignOut
                        )
                    }
                }

                if (userAccess.role.canManageCompetition) {
                    item {
                        ScreenGuideCard(
                            title = "إعدادات وهوية المسابقة",
                            summary = "عدّل اسم المسابقة واسم المنظّم والسنة الهجرية، أو نظّم ترتيب الفقرات ونمط مشاركتها (جماعية/فردية).",
                            bullets = listOf(
                                "تظهر بيانات المسابقة فوراً في الشاشة الرئيسية وشاشة العرض الجماهيري والتقارير.",
                                "استخدم «إدارة وترتيب الفقرات» لتغيير ترتيب الفقرات أو تعطيل أي فقرة أو تعديل نقاطها."
                            )
                        )
                    }

                    // Competition Metadata Card
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("بيانات المسابقة والتنظيم", style = MaterialTheme.typography.titleMedium)
                                OutlinedTextField(
                                    value = compName,
                                    onValueChange = { compName = it },
                                    label = { Text("اسم المسابقة") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = organizerName,
                                        onValueChange = { organizerName = it },
                                        label = { Text("اسم المنظم / المقدم") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.6f)
                                    )
                                    OutlinedTextField(
                                        value = hijriYear,
                                        onValueChange = { hijriYear = it },
                                        label = { Text("السنة الهجرية") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Button(
                                    onClick = { viewModel.setCompetitionMetadata(compName, organizerName, hijriYear) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_save_metadata_button")
                                ) {
                                    Text("حفظ بيانات المسابقة")
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text("المظهر والتنبيهات", style = MaterialTheme.typography.titleMedium)

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("وضع العرض", style = MaterialTheme.typography.bodyLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ThemeMode.entries.forEach { mode ->
                                        val label = when (mode) {
                                            ThemeMode.SYSTEM -> "تلقائي"
                                            ThemeMode.LIGHT -> "فاتح"
                                            ThemeMode.DARK -> "داكن"
                                        }
                                        FilterChip(
                                            selected = settings.themeMode == mode,
                                            onClick = { viewModel.setThemeMode(mode) },
                                            label = { Text(label) },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("settings_theme_${mode.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("المؤثرات الصوتية", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "تشغيل أصوات الإجابة الصحيحة وانتهاء المؤقت",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = settings.soundEnabled,
                                    onCheckedChange = viewModel::setSoundEnabled,
                                    modifier = Modifier.testTag("settings_sound_switch")
                                )
                            }
                        }
                    }
                }

                if (userAccess.role.canManageCompetition) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("إعدادات المسابقة", style = MaterialTheme.typography.titleMedium)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("عدد المتسابقين المستهدف", style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            "خطة المسابقة المعتمدة: 12 إلى 14 متسابقاً (6–7 في كل فريق)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { viewModel.setContestantCount(settings.contestantCount - 1) },
                                            enabled = settings.contestantCount > 2,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("settings_contestants_dec")
                                        ) {
                                            Icon(Icons.Filled.Remove, contentDescription = "إنقاص")
                                        }
                                        Text(
                                            text = "${settings.contestantCount}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                        IconButton(
                                            onClick = { viewModel.setContestantCount(settings.contestantCount + 1) },
                                            enabled = settings.contestantCount < 30,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("settings_contestants_inc")
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = "زيادة")
                                        }
                                    }
                                }

                                HorizontalDivider()

                                Text("المدة الافتراضية للسؤال (بالثواني)", style = MaterialTheme.typography.bodyLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(15, 30, 45, 60).forEach { seconds ->
                                        FilterChip(
                                            selected = settings.defaultTimerSeconds == seconds,
                                            onClick = { viewModel.setDefaultTimerSeconds(seconds) },
                                            label = { Text("$seconds ث") },
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            if (userAccess.role.canManageCompetition) {
                                ListItem(
                                    leadingContent = {
                                        Icon(
                                            Icons.Filled.Tune,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("إدارة وترتيب الفقرات (جماعية / فردية / النقاط)") },
                                    supportingContent = { Text("تعديل ترتيب الفقرات، التفعيل والتعطيل، أو استعادة خطة حمزة الفهيدي") },
                                    modifier = Modifier
                                        .clickable(onClick = onSectionConfigClick)
                                        .testTag("settings_sections_config_item")
                                )
                                HorizontalDivider()
                            }
                            ListItem(
                                leadingContent = {
                                    Icon(
                                        Icons.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                },
                                headlineContent = { Text("دليل المسابقة الكامل والشروط") },
                                supportingContent = { Text("شرح مفصل للفقرات ومتطلباتها وطريقة احتساب النقاط") },
                                modifier = Modifier
                                    .clickable(onClick = onGuideClick)
                                    .testTag("settings_guide_item")
                            )
                            if (userAccess.role.canManageCompetition) {
                                HorizontalDivider()
                                ListItem(
                                    leadingContent = {
                                        Icon(
                                            Icons.Filled.BarChart,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("الإحصائيات والتحليلات") },
                                    supportingContent = { Text("رسوم بيانية لتقدم الفرق والفقرات ودقة المتسابقين") },
                                    modifier = Modifier
                                        .clickable(onClick = onAnalyticsClick)
                                        .testTag("settings_analytics_item")
                                )
                                HorizontalDivider()
                                ListItem(
                                    leadingContent = {
                                        Icon(
                                            Icons.Filled.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("سجل التدقيق والعمليات") },
                                    supportingContent = { Text("متابعة جميع عمليات الاستيراد والتعديلات والتقييم") },
                                    modifier = Modifier
                                        .clickable(onClick = onAuditLogClick)
                                        .testTag("settings_audit_item")
                                )
                                HorizontalDivider()
                                ListItem(
                                    leadingContent = {
                                        Icon(
                                            Icons.Filled.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("تصدير التقارير") },
                                    supportingContent = { Text("إنشاء ومشاركة تقارير PDF أو Excel أو CSV أو JSON") },
                                    modifier = Modifier
                                        .clickable(onClick = onExportClick)
                                        .testTag("settings_export_item")
                                )
                                HorizontalDivider()
                                ListItem(
                                    leadingContent = {
                                        Icon(
                                            Icons.Filled.Backup,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("النسخ الاحتياطي والاستعادة (السحابة / ملف)") },
                                    supportingContent = { Text("حفظ أو استعادة قاعدة البيانات في حساب جوجل السحابي أو كملف محلي") },
                                    modifier = Modifier
                                        .clickable(onClick = onBackupClick)
                                        .testTag("settings_backup_item")
                                )
                                HorizontalDivider()
                                ListItem(
                                    leadingContent = {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    headlineContent = {
                                        Text(
                                            "إعادة تعيين بيانات الجلسات",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    supportingContent = {
                                        Text("حذف الإجابات والنقاط والتحويلات مع إبقاء الفرق وبنك الأسئلة")
                                    },
                                    modifier = Modifier
                                        .clickable { showResetDialog = true }
                                        .testTag("settings_reset_item")
                                )
                            }
                            if (userAccess.role.canOperateOwnerConsole) {
                                HorizontalDivider()
                                ListItem(
                                    leadingContent = {
                                        Icon(
                                            Icons.Filled.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    headlineContent = { Text("لوحة تحكم المالك") },
                                    supportingContent = { Text("إدارة طلبات التفعيل وصلاحيات المشتركين") },
                                    modifier = Modifier
                                        .clickable(onClick = onOwnerAdminClick)
                                        .testTag("settings_owner_admin_item")
                                )
                            }
                            if (userAccess.uid != "preview") {
                                HorizontalDivider()
                                ListItem(
                                    leadingContent = {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    headlineContent = {
                                        Text(
                                            "تسجيل الخروج / حالة التفعيل",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    supportingContent = {
                                        val suffix = userAccess.email.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                                        Text("الصلاحية الحالية: ${userAccess.role.titleAr}$suffix")
                                    },
                                    modifier = Modifier
                                        .clickable(onClick = onSignOut)
                                        .testTag("settings_sign_out_item")
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (availableUpdate != null) 1.5.dp else 1.dp,
                            color = if (availableUpdate != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = context.getString(R.string.settings_updates_title),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "الإصدار المثبّت حالياً: v${BuildConfig.VERSION_NAME}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            val pendingUpdate = availableUpdate
                            if (pendingUpdate != null) {
                                val sizeNote = pendingUpdate.formattedSizeArabic()?.let { " ($it)" }.orEmpty()
                                Text(
                                    text = "يتوفر تحديث جديد الآن (v${pendingUpdate.version}$sizeNote) من إصدارات GitHub الرسمية.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showManualUpdateDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_open_update_button")
                                    ) {
                                        Text("عرض التغييرات والتحديث")
                                    }
                                    OutlinedButton(
                                        enabled = !isCheckingUpdates,
                                        onClick = {
                                            scope.launch {
                                                when (
                                                    val res = ReleaseUpdateMonitor.checkForUpdateNow(
                                                        context = context,
                                                        userInitiated = true
                                                    )
                                                ) {
                                                    is UpdateCheckResult.UpdateAvailable -> showManualUpdateDialog = true
                                                    UpdateCheckResult.UpToDate -> snackbar.showSnackbar(
                                                        context.getString(
                                                            R.string.settings_updates_up_to_date,
                                                            BuildConfig.VERSION_NAME
                                                        )
                                                    )
                                                    is UpdateCheckResult.Failed -> snackbar.showSnackbar(res.message)
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("settings_recheck_update_button")
                                    ) {
                                        Text("فحص")
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    enabled = !isCheckingUpdates,
                                    onClick = {
                                        scope.launch {
                                            when (
                                                val res = ReleaseUpdateMonitor.checkForUpdateNow(
                                                    context = context,
                                                    userInitiated = true
                                                )
                                            ) {
                                                is UpdateCheckResult.UpdateAvailable -> showManualUpdateDialog = true
                                                UpdateCheckResult.UpToDate -> snackbar.showSnackbar(
                                                    context.getString(
                                                        R.string.settings_updates_up_to_date,
                                                        BuildConfig.VERSION_NAME
                                                    )
                                                )
                                                is UpdateCheckResult.Failed -> snackbar.showSnackbar(res.message)
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_check_updates_button")
                                ) {
                                    if (isCheckingUpdates) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.height(18.dp).widthIn(min = 18.dp)
                                        )
                                        Spacer(modifier = Modifier.widthIn(min = 8.dp))
                                        Text(context.getString(R.string.settings_updates_checking))
                                    } else {
                                        Icon(Icons.Filled.SystemUpdate, contentDescription = null)
                                        Spacer(modifier = Modifier.widthIn(min = 8.dp))
                                        Text(context.getString(R.string.settings_updates_check))
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${settings.competitionName} (${settings.hijriYear}) • إعداد: ${settings.organizerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showResetDialog) {
        ConfirmDialog(
            title = "إعادة تعيين بيانات الجلسات",
            message = "سيتم حذف جميع الإجابات والنقاط والتحويلات وإعادة الأيام إلى حالة الانتظار. لا يمكن التراجع.",
            confirmText = "حذف وإعادة تعيين",
            isDestructive = true,
            onConfirm = {
                viewModel.resetSessionData()
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false }
        )
    }

    val dialogRelease = availableUpdate
    if (showManualUpdateDialog && dialogRelease != null) {
        InAppUpdateDialog(
            release = dialogRelease,
            onUpdateNow = {
                InAppUpdateDownloader.startDownload(context, dialogRelease)
            },
            onLater = {
                showManualUpdateDialog = false
                ReleaseUpdateMonitor.dismissInAppPrompt(context, dialogRelease.fingerprint)
            }
        )
    }
}

@Composable
private fun SettingsAccountAccessCard(
    userAccess: UserAccessSession,
    firebaseUser: FirebaseUser?,
    isGoogleLoading: Boolean,
    isVerifyingDb: Boolean,
    googleError: String?,
    dbVerificationMessage: String?,
    dbVerificationVerified: Boolean?,
    cloudBackupPrefs: CloudBackupPrefsState,
    onGoogleSignInClick: () -> Unit,
    onVerifyWithDatabaseClick: () -> Unit,
    onCloudBackupClick: () -> Unit,
    onGoogleSignOutClick: () -> Unit,
    onOwnerAdminClick: () -> Unit,
    onRequestActivationClick: () -> Unit
) {
    val isSignedIntoGoogle = firebaseUser != null
    val googleEmail = firebaseUser?.email.orEmpty().ifBlank { userAccess.email }
    val remaining = userAccess.remainingDaysAt(System.currentTimeMillis())

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (userAccess.role.canOperateOwnerConsole) {
                GoldLuminous.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (userAccess.role.canOperateOwnerConsole) 1.5.dp else 1.dp,
            color = if (userAccess.role.canOperateOwnerConsole) {
                GoldLuminous
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_account_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (userAccess.role.canOperateOwnerConsole) {
                        Icons.Filled.AdminPanelSettings
                    } else {
                        Icons.Filled.VerifiedUser
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSignedIntoGoogle) {
                            firebaseUser?.displayName?.takeIf { it.isNotBlank() }
                                ?: userAccess.displayName.ifBlank { googleEmail }
                        } else {
                            "ربط الحساب عبر جوجل (اختياري)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val validity = when {
                        userAccess.role.canOperateOwnerConsole -> "حساب المالك • صلاحية كاملة"
                        userAccess.isTrial && remaining != null -> "تجربة مجانية (متبقي $remaining يوم)"
                        userAccess.isLifetime -> "اشتراك مفتوح"
                        remaining != null -> "متبقي $remaining يوم"
                        else -> "تفعيل معتمد"
                    }
                    Text(
                        text = if (isSignedIntoGoogle) {
                            "$googleEmail • ${userAccess.role.titleAr} ($validity)"
                        } else {
                            "${userAccess.role.titleAr} • $validity"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (userAccess.role.canOperateOwnerConsole) {
                    Button(
                        onClick = onOwnerAdminClick,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("settings_account_owner_admin_button")
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                        Spacer(modifier = Modifier.widthIn(min = 6.dp))
                        Text("إدارة القاعدة")
                    }
                }
            }

            if (userAccess.role.canOperateOwnerConsole) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val pendingText = if (userAccess.pendingRequestsCount > 0) {
                            "يوجد ${userAccess.pendingRequestsCount} طلب بانتظار المراجعة"
                        } else {
                            "تم التحقق من حساب مالك البرنامج بنجاح من قاعدة البيانات"
                        }
                        Text(
                            text = pendingText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "من هنا يمكنك إدارة قاعدة بيانات المشتركين، مراجعة طلبات التفعيل، الموافقة، الرفض، الإيقاف، وتعديل الصلاحيات والمدد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOwnerAdminClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_owner_database_manage_button")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                            Spacer(modifier = Modifier.widthIn(min = 8.dp))
                            Text("إدارة قاعدة البيانات وطلبات التفعيل والمستخدمين")
                        }
                    }
                }
            }

            if (!googleError.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = googleError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (!dbVerificationMessage.isNullOrBlank()) {
                val containerColor = when (dbVerificationVerified) {
                    true -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    false -> MaterialTheme.colorScheme.secondaryContainer
                    null -> MaterialTheme.colorScheme.surfaceVariant
                }
                val contentColor = when (dbVerificationVerified) {
                    true -> MaterialTheme.colorScheme.onPrimaryContainer
                    false -> MaterialTheme.colorScheme.onSecondaryContainer
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = containerColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_db_verification_banner")
                ) {
                    Text(
                        text = dbVerificationMessage,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = contentColor,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (isSignedIntoGoogle) {
                if (userAccess.role.canManageCompetition) {
                    val syncStatusText = if (cloudBackupPrefs.lastSyncedUid == firebaseUser?.uid &&
                        cloudBackupPrefs.lastSyncedSummaryLabel.isNotBlank()
                    ) {
                        "آخر حفظ سحابي: ${cloudBackupPrefs.lastSyncedSummaryLabel}"
                    } else {
                        "احفظ بيانات المسابقة في حسابك أو استعدها بعد حذف التطبيق أو من جهاز آخر"
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = syncStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Button(
                                onClick = onCloudBackupClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_account_cloud_backup_button")
                            ) {
                                Icon(Icons.Filled.CloudDone, contentDescription = null)
                                Spacer(modifier = Modifier.widthIn(min = 8.dp))
                                Text("النسخ الاحتياطي والاستعادة عبر حساب جوجل")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = !isVerifyingDb,
                        onClick = onVerifyWithDatabaseClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_verify_google_db_button")
                    ) {
                        if (isVerifyingDb) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.height(18.dp).widthIn(min = 18.dp)
                            )
                            Spacer(modifier = Modifier.widthIn(min = 6.dp))
                            Text("جارٍ الفحص…")
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.widthIn(min = 6.dp))
                            Text("فحص الحساب من القاعدة")
                        }
                    }

                    OutlinedButton(
                        onClick = onGoogleSignOutClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_unlink_google_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.widthIn(min = 6.dp))
                        Text("فصل جوجل")
                    }
                }
            } else {
                Text(
                    text = "المتابعة والربط بحساب جوجل ميزة اختيارية بعد إرسال طلب التفعيل والموافقة عليه؛ عند الضغط يتم فحص الحساب والمصادقة مباشرة من قاعدة البيانات السحابية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                GoogleContinueButton(
                    isLoading = isGoogleLoading || isVerifyingDb,
                    onClick = onGoogleSignInClick,
                    text = "المتابعة عبر حساب جوجل (اختياري)",
                    testTag = "settings_google_sign_in_button"
                )

                if (userAccess.isTrial) {
                    OutlinedButton(
                        onClick = onRequestActivationClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_request_activation_button")
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = null)
                        Spacer(modifier = Modifier.widthIn(min = 8.dp))
                        Text("تقديم طلب تفعيل رسمي للمالك")
                    }
                }
            }
        }
    }
}
