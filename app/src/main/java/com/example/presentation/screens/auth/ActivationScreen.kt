package com.example.presentation.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AccessRole
import com.example.domain.model.ActivationStatus
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UserActivation
import com.example.presentation.theme.GoldLuminous
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActivationScreen(
    state: AccessGateUiState,
    userEmail: String,
    deviceSignatureKey: String = "",
    isSubmitting: Boolean,
    events: Flow<ActivationFormEvent>,
    onSubmitRequest: (
        displayName: String,
        organizationName: String,
        note: String,
        role: AccessRole,
        plan: SubscriptionPlan
    ) -> Unit,
    onActivateTrial: (
        displayName: String,
        organizationName: String,
        note: String,
        role: AccessRole
    ) -> Unit,
    activeLocalTrialDays: Int? = null,
    onResumeLocalTrial: () -> Unit = {},
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is ActivationFormEvent.Info -> snackbarHostState.showSnackbar(event.message)
                is ActivationFormEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val existingActivation: UserActivation? = when (state) {
        is AccessGateUiState.WaitingApproval -> state.activation
        is AccessGateUiState.Rejected -> state.activation
        is AccessGateUiState.SuspendedOrExpired -> state.activation
        else -> null
    }
    val initialName = when (state) {
        is AccessGateUiState.NeedsRequest -> state.defaultName
        else -> existingActivation?.displayName.orEmpty()
    }

    var displayName by rememberSaveable(initialName) { mutableStateOf(initialName) }
    var organizationName by rememberSaveable(existingActivation?.organizationName) {
        mutableStateOf(existingActivation?.organizationName.orEmpty())
    }
    var note by rememberSaveable(existingActivation?.note) {
        mutableStateOf(existingActivation?.note.orEmpty())
    }
    var selectedRole by rememberSaveable(existingActivation?.requestedRole) {
        mutableStateOf(
            existingActivation?.requestedRole
                ?.takeIf { it in AccessRole.requestableRoles }
                ?: AccessRole.MANAGER
        )
    }
    val initialPaidPlan = existingActivation?.requestedPlan
        ?.takeIf { !it.isTrial }
        ?: SubscriptionPlan.ONE_MONTH
    var selectedPlan by rememberSaveable(initialPaidPlan) {
        mutableStateOf(initialPaidPlan)
    }

    val isSuspendedOnly = state is AccessGateUiState.SuspendedOrExpired && !state.isExpired
    val showForm = state is AccessGateUiState.NeedsRequest ||
        state is AccessGateUiState.WaitingApproval ||
        state is AccessGateUiState.Rejected ||
        (state is AccessGateUiState.SuspendedOrExpired && state.isExpired)
    val canClaimTrial = !isSuspendedOnly && (
        existingActivation == null || (
            !existingActivation.usedTrial &&
                existingActivation.status in listOf(ActivationStatus.PENDING, ActivationStatus.REJECTED)
            )
        )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(id = R.string.activation_title),
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("activation_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = stringResource(id = R.string.auth_sign_out)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SignedInAccountCard(
                        email = userEmail,
                        deviceSignatureKey = deviceSignatureKey,
                        onCopyDeviceKey = {
                            if (deviceSignatureKey.isNotBlank()) {
                                clipboardManager.setText(AnnotatedString(deviceSignatureKey))
                            }
                        },
                        onSignOut = onSignOut
                    )
                }

                if (activeLocalTrialDays != null && activeLocalTrialDays > 0) {
                    item {
                        OutlinedButton(
                            onClick = onResumeLocalTrial,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("activation_resume_local_trial_button")
                        ) {
                            Text("العودة إلى التجربة المجانية المباشرة (متبقي $activeLocalTrialDays يوم)")
                        }
                    }
                }

                when (state) {
                    is AccessGateUiState.Error -> {
                        item {
                            StatusBannerCard(
                                icon = Icons.Filled.Block,
                                title = "تعذر الاتصال بقاعدة التفعيل",
                                subtitle = state.message,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                actionLabel = "إعادة المحاولة",
                                onAction = onRetry
                            )
                        }
                    }

                    is AccessGateUiState.WaitingApproval -> {
                        item {
                            StatusBannerCard(
                                icon = Icons.Filled.HourglassTop,
                                title = "طلبك قيد المراجعة لدى مالك البرنامج",
                                subtitle = "نوع الطلب: ${state.activation.requestedRole.titleAr} • المدة المطلوبة: ${state.activation.requestedPlan.titleAr}. سيفتح البرنامج تلقائياً فور موافقة المالك.",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    is AccessGateUiState.Rejected -> {
                        item {
                            StatusBannerCard(
                                icon = Icons.Filled.Block,
                                title = "تم رفض طلب التفعيل السابق",
                                subtitle = state.activation.rejectionReason.ifBlank {
                                    "يمكنك تعديل بيانات الطلب وإعادة إرساله للمراجعة."
                                },
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    is AccessGateUiState.SuspendedOrExpired -> {
                        item {
                            if (state.isExpired) {
                                val expiredTitle = if (state.activation.isTrialSubscription) {
                                    "انتهت مدة التجربة المجانية (3 أيام)"
                                } else {
                                    "انتهت مدة اشتراكك"
                                }
                                StatusBannerCard(
                                    icon = Icons.Filled.TimerOff,
                                    title = expiredTitle,
                                    subtitle = "انتهت صلاحية التفعيل الممنوحة (${state.activation.approvedRole.titleAr}). يمكنك اختيار باقة وإرسال طلب تجديد للمالك بالأسفل.",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            } else {
                                StatusBannerCard(
                                    icon = Icons.Filled.Block,
                                    title = "تم إيقاف هذا الاشتراك مؤقتاً",
                                    subtitle = state.activation.rejectionReason.ifBlank {
                                        "يرجى التواصل مع مالك البرنامج لإعادة تفعيل حسابك."
                                    },
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    is AccessGateUiState.DeviceMismatch -> {
                        item {
                            StatusBannerCard(
                                icon = Icons.Filled.PhonelinkLock,
                                title = "هذا الاشتراك مقيد بجهاز آخر",
                                subtitle = "لحماية الحساب ومنع التلاعب، هذا التفعيل مرتبط بمفتاح توقيع جهاز مختلف عن هذا الجهاز.\nمفتاح توقيع جهازك الحالي: ${state.currentDeviceKey}\nيرجى التواصل مع مالك البرنامج لفك ربط الجهاز السابق.",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                actionLabel = "نسخ مفتاح هذا الجهاز",
                                onAction = {
                                    clipboardManager.setText(AnnotatedString(state.currentDeviceKey))
                                }
                            )
                        }
                    }

                    else -> Unit
                }

                if (showForm && !isSuspendedOnly) {
                    if (canClaimTrial) {
                        item {
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = GoldLuminous.copy(alpha = 0.16f)
                                ),
                                border = BorderStroke(1.5.dp, GoldLuminous),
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
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "تجربة مجانية فورية لمدة 3 أيام",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "يمكنك فتح التطبيق الآن بصلاحية (${selectedRole.titleAr}) لمدة 3 أيام مجاناً دون انتظار موافقة المالك (تُستخدم مرة واحدة لكل حساب).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = {
                                            onActivateTrial(
                                                displayName,
                                                organizationName,
                                                note,
                                                selectedRole
                                            )
                                        },
                                        enabled = !isSubmitting,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("activation_trial_button")
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("تفعيل التجربة المجانية 3 أيام الآن")
                                    }
                                }
                            }
                        }
                    } else if (existingActivation?.usedTrial == true) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "تم استهلاك التجربة المجانية (3 أيام) لهذا الحساب مسبقاً. يمكنك إرسال طلب تفعيل أو تجديد للمالك باختيار الباقة المناسبة أدناه.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "1. اختر الصلاحية المطلوبة",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                AccessRole.requestableRoles.forEach { role ->
                                    val isSelected = selectedRole == role
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedRole = role }
                                            .testTag("activation_role_${role.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            RadioButton(
                                                selected = isSelected,
                                                onClick = { selectedRole = role }
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = role.titleAr,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = role.descriptionAr,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = "2. اختر مدة الاشتراك المطلوبة",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SubscriptionPlan.paidPlans.forEach { plan ->
                                        FilterChip(
                                            selected = selectedPlan == plan,
                                            onClick = { selectedPlan = plan },
                                            leadingIcon = if (selectedPlan == plan) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            } else null,
                                            label = { Text("${plan.titleAr} (${plan.subtitleAr})") },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("activation_plan_${plan.name.lowercase()}")
                                        )
                                    }
                                }

                                Text(
                                    text = "3. بيانات مقدم الطلب",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )

                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = { displayName = it.take(80) },
                                    label = { Text("الاسم الكامل") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("activation_name_input")
                                )

                                OutlinedTextField(
                                    value = organizationName,
                                    onValueChange = { organizationName = it.take(100) },
                                    label = { Text("اسم المسابقة أو الجهة (اختياري)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("activation_org_input")
                                )

                                OutlinedTextField(
                                    value = note,
                                    onValueChange = { note = it.take(300) },
                                    label = { Text("ملاحظات للمالك (اختياري)") },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("activation_note_input")
                                )

                                Button(
                                    onClick = {
                                        onSubmitRequest(
                                            displayName,
                                            organizationName,
                                            note,
                                            selectedRole,
                                            selectedPlan
                                        )
                                    },
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("activation_submit_button")
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("جارٍ الإرسال…")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Send,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (existingActivation == null) {
                                                stringResource(id = R.string.activation_submit)
                                            } else {
                                                stringResource(id = R.string.activation_resubmit)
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
}

@Composable
private fun SignedInAccountCard(
    email: String,
    deviceSignatureKey: String,
    onCopyDeviceKey: () -> Unit,
    onSignOut: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الحساب المسجل عبر جوجل",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = email.ifBlank { "حساب جوجل" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(stringResource(id = R.string.auth_sign_out))
                }
            }
            if (deviceSignatureKey.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhonelinkLock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "مفتاح توقيع الجهاز: $deviceSignatureKey",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onCopyDeviceKey,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "نسخ مفتاح الجهاز",
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBannerCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor
            )
            if (actionLabel != null && onAction != null) {
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}
