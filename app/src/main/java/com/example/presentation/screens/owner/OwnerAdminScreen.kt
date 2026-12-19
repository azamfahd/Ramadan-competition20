package com.example.presentation.screens.owner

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.di.appViewModel
import com.example.domain.model.AccessRole
import com.example.domain.model.ActivationStatus
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UserActivation
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ConfirmDialog
import com.example.presentation.common.components.EmptyState
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.screens.auth.SubscriptionPlanDropdownButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerAdminScreen(
    ownerUid: String,
    onBackClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: OwnerAdminViewModel = appViewModel(key = "owner_admin_$ownerUid") { container ->
        OwnerAdminViewModel(
            activationRepository = container.activationRepository,
            competitionRoomRepository = container.competitionRoomRepository
        )
    }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val connectionReport by viewModel.connectionReport.collectAsStateWithLifecycle()
    val isCheckingConnection by viewModel.isCheckingConnection.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var approveTarget by remember { mutableStateOf<UserActivation?>(null) }
    var extendTarget by remember { mutableStateOf<UserActivation?>(null) }
    var rejectTarget by remember { mutableStateOf<UserActivation?>(null) }
    var suspendTarget by remember { mutableStateOf<UserActivation?>(null) }
    var roleEditTarget by remember { mutableStateOf<UserActivation?>(null) }
    var deleteTarget by remember { mutableStateOf<UserActivation?>(null) }
    var activeOwnerTab by remember { mutableStateOf(0) }
    val tabScope = androidx.compose.runtime.rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is OwnerAdminEvent.Info -> snackbarHostState.showSnackbar(event.message)
                is OwnerAdminEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            AppTopBar(
                title = stringResource(id = R.string.owner_dashboard_title),
                onBack = onBackClick,
                actions = {
                    IconButton(
                        onClick = viewModel::checkDatabaseConnection,
                        enabled = !isCheckingConnection,
                        modifier = Modifier.testTag("owner_check_db_button")
                    ) {
                        Icon(Icons.Filled.Storage, contentDescription = "فحص اتصال قاعدة البيانات")
                    }
                    IconButton(onClick = viewModel::retry) {
                        Icon(Icons.Filled.Refresh, contentDescription = "تحديث")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.isActionInProgress || isCheckingConnection) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            androidx.compose.material3.PrimaryTabRow(
                selectedTabIndex = activeOwnerTab,
                modifier = Modifier.fillMaxWidth()
            ) {
                androidx.compose.material3.Tab(
                    selected = activeOwnerTab == 0,
                    onClick = { activeOwnerTab = 0 },
                    text = { Text("الطلبات والمشتركون", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("owner_tab_activations")
                )
                androidx.compose.material3.Tab(
                    selected = activeOwnerTab == 1,
                    onClick = { activeOwnerTab = 1 },
                    text = { Text("مراقبة الغرف والبث", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("owner_tab_rooms")
                )
            }

            if (activeOwnerTab == 1) {
                OwnerRoomsMonitorSection(
                    onMessage = { msg ->
                        tabScope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
                return@Column
            }

            if (state.isLoading) {
                LoadingIndicator(modifier = Modifier.fillMaxSize())
                return@Column
            }

            val err = state.errorMessage
            if (err != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(onClick = viewModel::retry) {
                            Text("إعادة المحاولة")
                        }
                    }
                }
                return@Column
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OwnerSummaryStrip(
                        pendingCount = state.pendingCount,
                        activeCount = state.activeCount,
                        inactiveCount = state.inactiveCount,
                        totalCount = state.allItems.size
                    )
                }

                item {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        label = { Text("ابحث بالاسم أو البريد أو الجهة أو مفتاح الجهاز") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_search_input")
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OwnerFilter.entries) { filter ->
                            val count = when (filter) {
                                OwnerFilter.PENDING -> state.pendingCount
                                OwnerFilter.ACTIVE -> state.activeCount
                                OwnerFilter.INACTIVE -> state.inactiveCount
                                OwnerFilter.ALL -> state.allItems.size
                            }
                            FilterChip(
                                selected = state.filter == filter,
                                onClick = { viewModel.setFilter(filter) },
                                label = { Text("${filter.labelAr} ($count)") },
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("owner_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                if (state.filteredItems.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.VerifiedUser,
                            title = "لا توجد عناصر في هذا التبويب",
                            subtitle = "تظهر هنا طلبات التفعيل المرسلة من المستخدمين وحالات الاشتراكات."
                        )
                    }
                } else {
                    items(state.filteredItems, key = { it.userId }) { item ->
                        ActivationManagementCard(
                            item = item,
                            onApproveClick = { approveTarget = item },
                            onRejectClick = { rejectTarget = item },
                            onExtendClick = { extendTarget = item },
                            onEditRoleClick = { roleEditTarget = item },
                            onToggleDeviceBindClick = {
                                if (item.isDeviceBound) {
                                    viewModel.resetDeviceBinding(item)
                                } else {
                                    viewModel.bindToRequestDevice(item)
                                }
                            },
                            onSuspendClick = { suspendTarget = item },
                            onDeleteClick = { deleteTarget = item }
                        )
                    }
                }
            }
        }
    }

    approveTarget?.let { target ->
        ApproveActivationDialog(
            item = target,
            onDismiss = { approveTarget = null },
            onConfirm = { role, days, isLifetime, lockToDevice ->
                approveTarget = null
                viewModel.approveWithCustomDays(target, role, days, isLifetime, lockToDevice)
            }
        )
    }

    extendTarget?.let { target ->
        ExtendSubscriptionDialog(
            item = target,
            onDismiss = { extendTarget = null },
            onConfirm = { extraDays ->
                extendTarget = null
                viewModel.extendSubscription(target, extraDays)
            }
        )
    }

    roleEditTarget?.let { target ->
        ChangeRoleDialog(
            item = target,
            onDismiss = { roleEditTarget = null },
            onConfirm = { newRole ->
                roleEditTarget = null
                viewModel.updateRole(target, newRole)
            }
        )
    }

    rejectTarget?.let { target ->
        ReasonInputDialog(
            title = "رفض طلب ${target.displayName}",
            confirmLabel = "رفض الطلب",
            defaultReason = "البيانات غير مكتملة أو غير مصرح بالطلب",
            onDismiss = { rejectTarget = null },
            onConfirm = { reason ->
                rejectTarget = null
                viewModel.rejectRequest(target, reason)
            }
        )
    }

    suspendTarget?.let { target ->
        ReasonInputDialog(
            title = "إيقاف حساب ${target.displayName}",
            confirmLabel = "إيقاف الاشتراك",
            defaultReason = "تم إيقاف الاشتراك من قبل المالك",
            onDismiss = { suspendTarget = null },
            onConfirm = { reason ->
                suspendTarget = null
                viewModel.suspendUser(target, reason)
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "حذف سجل المستخدم",
            message = "هل تريد حذف سجل ${target.displayName} (${target.email}) نهائياً؟",
            confirmText = "حذف",
            isDestructive = true,
            onConfirm = {
                deleteTarget = null
                viewModel.deleteUserRecord(target)
            },
            onDismiss = { deleteTarget = null }
        )
    }

    connectionReport?.let { report ->
        AlertDialog(
            onDismissRequest = viewModel::dismissConnectionReport,
            title = {
                Text(
                    text = if (report.serverConnected) {
                        "الاتصال بقاعدة البيانات نشط"
                    } else {
                        "تعذر الاتصال بقاعدة البيانات"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("مشروع Firebase: ${report.projectId.ifBlank { "غير معروف" }}")
                    Text(
                        text = "معرف القاعدة: ${report.databaseId.ifBlank { "(default)" }}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Text("الحساب الحالي: ${report.signedInEmail.ifBlank { "غير مسجل" }}")
                    Text("توثيق البريد: ${if (report.emailVerified) "موثق" else "غير موثق"} • صلاحية المالك: ${if (report.isOwnerAccount) "نعم" else "لا"}")
                    if (report.serverConnected) {
                        Text(
                            text = "عدد طلبات التفعيل في الخادم الآن: ${report.recordsCount ?: 0}",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    } else if (!report.errorDetails.isNullOrBlank()) {
                        Text(
                            text = report.errorDetails,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = viewModel::dismissConnectionReport) {
                    Text("حسناً")
                }
            }
        )
    }
}

@Composable
private fun OwnerSummaryStrip(
    pendingCount: Int,
    activeCount: Int,
    inactiveCount: Int,
    totalCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SummaryStatBox("قيد الانتظار", "$pendingCount", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
        SummaryStatBox("مفعّلون", "$activeCount", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        SummaryStatBox("متوقف/منتهي", "$inactiveCount", MaterialTheme.colorScheme.error, Modifier.weight(1f))
        SummaryStatBox("الإجمالي", "$totalCount", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
    }
}

@Composable
private fun SummaryStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivationManagementCard(
    item: UserActivation,
    onApproveClick: () -> Unit,
    onRejectClick: () -> Unit,
    onExtendClick: () -> Unit,
    onEditRoleClick: () -> Unit,
    onToggleDeviceBindClick: () -> Unit,
    onSuspendClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val now = System.currentTimeMillis()
    val isExpired = item.isExpiredAt(now)
    val remainingDays = item.remainingDaysAt(now)
    val statusText = when {
        isExpired -> "منتهي الصلاحية"
        else -> item.status.titleAr
    }
    val statusColor = when {
        item.status == ActivationStatus.PENDING -> MaterialTheme.colorScheme.secondary
        item.isActiveAt(now) -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_user_card_${item.userId}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = item.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (item.organizationName.isNotBlank()) {
                Text(
                    text = "الجهة / المسابقة: ${item.organizationName}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (item.note.isNotBlank()) {
                Text(
                    text = "ملاحظة المستخدم: ${item.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Text(
                text = "الطلب: ${item.requestedRole.titleAr} • المدة المطلوبة: ${item.requestedPlan.titleAr}",
                style = MaterialTheme.typography.bodyMedium
            )

            if (item.status == ActivationStatus.APPROVED) {
                val expiryDesc = when {
                    item.isLifetimeApproval -> "مفتوح بدون انتهاء"
                    remainingDays != null && item.expiresAtMillis != null ->
                        "ينتهي في ${formatDate(item.expiresAtMillis)} (متبقي $remainingDays يوم)"
                    else -> "مدة التفعيل: ${item.approvedDays} يوم"
                }
                val prefix = if (item.isTrialSubscription) "تجربة مجانية • " else ""
                Text(
                    text = "${prefix}الصلاحية المعتمدة: ${item.approvedRole.titleAr} • $expiryDesc",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (item.deviceSignatureKey.isNotBlank() || item.boundDeviceKey.isNotBlank() || item.deviceModel.isNotBlank()) {
                val activeDeviceKey = item.boundDeviceKey.ifBlank { item.deviceSignatureKey }
                val lockLabel = when {
                    item.hasPendingDeviceChange -> "تغيير جهاز — مقيد بمفتاح آخر"
                    item.isDeviceBound -> "مقيد بمفتاح الجهاز"
                    else -> "غير مقيد بجهاز بعد"
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (item.isDeviceBound) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhonelinkLock,
                            contentDescription = null,
                            tint = if (item.isDeviceBound) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = buildString {
                                    append(lockLabel)
                                    if (item.deviceModel.isNotBlank()) append(" • ${item.deviceModel}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (activeDeviceKey.isNotBlank()) {
                                Text(
                                    text = activeDeviceKey,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (activeDeviceKey.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(activeDeviceKey))
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "نسخ مفتاح الجهاز",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (item.rejectionReason.isNotBlank()) {
                Text(
                    text = "السبب: ${item.rejectionReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onApproveClick,
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("owner_approve_${item.userId}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (item.isActiveAt(now)) "إعادة تفعيل / تغيير مدة" else "موافقة وتفعيل")
                }

                if (item.status == ActivationStatus.PENDING) {
                    OutlinedButton(
                        onClick = onRejectClick,
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("owner_reject_${item.userId}")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("رفض")
                    }
                }

                if (item.status == ActivationStatus.APPROVED) {
                    OutlinedButton(
                        onClick = onExtendClick,
                        modifier = Modifier.height(42.dp)
                    ) {
                        Icon(
                            Icons.Filled.AddCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تمديد المدة")
                    }

                    OutlinedButton(
                        onClick = onEditRoleClick,
                        modifier = Modifier.height(42.dp)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تغيير الصلاحية")
                    }

                    if (item.isDeviceBound || item.deviceSignatureKey.isNotBlank()) {
                        OutlinedButton(
                            onClick = onToggleDeviceBindClick,
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("owner_device_bind_${item.userId}")
                        ) {
                            Icon(
                                imageVector = if (item.isDeviceBound) Icons.Filled.LinkOff else Icons.Filled.PhonelinkLock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (item.isDeviceBound) "فك ربط الجهاز" else "ربط بهذا الجهاز")
                        }
                    }

                    OutlinedButton(
                        onClick = onSuspendClick,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إيقاف")
                    }
                }

                OutlinedButton(
                    onClick = onDeleteClick,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.height(42.dp)
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("حذف")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApproveActivationDialog(
    item: UserActivation,
    onDismiss: () -> Unit,
    onConfirm: (AccessRole, Int, Boolean, Boolean) -> Unit
) {
    var selectedRole by remember(item.userId) {
        mutableStateOf(
            if (item.requestedRole != AccessRole.NONE) item.requestedRole else AccessRole.MANAGER
        )
    }
    var selectedPlan by remember(item.userId) {
        mutableStateOf(
            if (item.requestedPlan.isTrial) SubscriptionPlan.ONE_MONTH else item.requestedPlan
        )
    }
    var customDaysText by remember(item.userId) {
        mutableStateOf("")
    }
    var lockToDevice by remember(item.userId) {
        mutableStateOf(true)
    }

    val parsedCustomDays = customDaysText.trim().toIntOrNull()?.takeIf { it in 1..36500 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تفعيل حساب ${item.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("اختر الصلاحية المعتمدة:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccessRole.assignableRoles.forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role.titleAr) }
                        )
                    }
                }

                Text("اختر مدة التفعيل:", style = MaterialTheme.typography.labelLarge)
                SubscriptionPlanDropdownButton(
                    selectedPlan = selectedPlan,
                    onPlanSelected = { plan ->
                        selectedPlan = plan
                        customDaysText = ""
                    },
                    customSelectionLabel = parsedCustomDays?.let { "مدة مخصصة ($it يوماً)" },
                    buttonTestTag = "owner_plan_dropdown_button",
                    itemTestTagPrefix = "owner_plan"
                )

                OutlinedTextField(
                    value = customDaysText,
                    onValueChange = { input ->
                        customDaysText = input.filter { it.isDigit() }.take(5)
                    },
                    label = { Text("أو أدخل مدة مخصصة بالأيام (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = lockToDevice,
                        onCheckedChange = { lockToDevice = it }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ربط الاشتراك بمفتاح توقيع الجهاز",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (item.deviceSignatureKey.isNotBlank()) {
                            Text(
                                text = item.deviceSignatureKey,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = parsedCustomDays ?: selectedPlan.days
                    val lifetime = parsedCustomDays == null && selectedPlan.isLifetimePlan
                    onConfirm(selectedRole, days, lifetime, lockToDevice)
                }
            ) {
                Text("اعتماد وتفعيل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtendSubscriptionDialog(
    item: UserActivation,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var selectedDays by remember(item.userId) { mutableStateOf(30) }
    var customDaysText by remember(item.userId) { mutableStateOf("") }
    val resolvedDays = customDaysText.trim().toIntOrNull()?.takeIf { it in 1..36500 } ?: selectedDays

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تمديد اشتراك ${item.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("أضف مدة إضافية على الاشتراك الحالي:", style = MaterialTheme.typography.bodyMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        30 to "+شهر (30 يوم)",
                        180 to "+6 أشهر (180 يوم)",
                        365 to "+سنة (365 يوم)"
                    ).forEach { (days, label) ->
                        FilterChip(
                            selected = customDaysText.isBlank() && selectedDays == days,
                            onClick = {
                                selectedDays = days
                                customDaysText = ""
                            },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = customDaysText,
                    onValueChange = { input ->
                        customDaysText = input.filter { it.isDigit() }.take(5)
                    },
                    label = { Text("أو عدد أيام مخصص") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(resolvedDays) }) {
                Text("تمديد (+$resolvedDays يوم)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChangeRoleDialog(
    item: UserActivation,
    onDismiss: () -> Unit,
    onConfirm: (AccessRole) -> Unit
) {
    var selectedRole by remember(item.userId) {
        mutableStateOf(
            if (item.approvedRole != AccessRole.NONE) item.approvedRole else AccessRole.CONTESTANT
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تغيير صلاحية ${item.displayName}") },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AccessRole.assignableRoles.forEach { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { selectedRole = role },
                        label = { Text(role.titleAr) }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedRole) }) {
                Text("حفظ الصلاحية")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun ReasonInputDialog(
    title: String,
    confirmLabel: String,
    defaultReason: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf(defaultReason) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it.take(300) },
                label = { Text("السبب (يظهر للمستخدم)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

private fun formatDate(millis: Long): String {
    val formatter = SimpleDateFormat("yyyy/MM/dd", Locale("ar"))
    return formatter.format(Date(millis))
}
