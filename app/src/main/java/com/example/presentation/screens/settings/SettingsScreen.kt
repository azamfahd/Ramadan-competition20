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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.domain.model.ThemeMode
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ConfirmDialog

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onBackupClick: () -> Unit = {},
    onExportClick: () -> Unit = {},
    onAuditLogClick: () -> Unit = {},
    onAnalyticsClick: () -> Unit = {},
    viewModel: SettingsViewModel = appViewModel {
        SettingsViewModel(
            getSettings = it.useCases.getSettings,
            updateSettings = it.useCases.updateSettings,
            resetData = it.useCases.resetSessionData
        )
    }
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showResetDialog by remember { mutableStateOf(false) }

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
                                        "الحد التنظيمي لإجمالي المتسابقين (2 – 30)",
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

                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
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
                                headlineContent = { Text("النسخ الاحتياطي والاستعادة") },
                                supportingContent = { Text("حفظ نسخة كاملة من قاعدة البيانات أو استعادتها") },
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
}
