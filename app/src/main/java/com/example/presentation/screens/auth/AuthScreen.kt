package com.example.presentation.screens.auth

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.DiscoveredLanRoom
import com.example.data.preferences.LocalActivationRequestState
import com.example.data.preferences.LocalTrialState
import com.example.domain.model.AccessRole
import com.example.domain.model.ActivationStatus
import com.example.domain.model.PendingActivationDraft
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UserActivation
import com.example.presentation.theme.EmeraldDeep
import com.example.presentation.theme.GoldLuminous
import com.example.presentation.theme.SuccessGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AuthScreen(
    isLoading: Boolean,
    isCheckingStatus: Boolean = false,
    errorMessage: String?,
    statusInfoMessage: String? = null,
    trialState: LocalTrialState,
    deviceSignatureKey: String = "",
    localRequestState: LocalActivationRequestState = LocalActivationRequestState(),
    serverActivation: UserActivation? = null,
    submittedTransitionNonce: Int = 0,
    onStartDirectTrial: (AccessRole) -> Unit,
    onResumeDirectTrial: () -> Unit,
    onSubmitDirectRequest: (PendingActivationDraft) -> Unit,
    onCheckDatabaseStatus: () -> Unit = {},
    onClearLocalRequest: () -> Unit = {},
    initialViewerUrl: String = "",
    initialTeamLeaderHost: String = "",
    discoveredLanRooms: List<DiscoveredLanRoom> = emptyList(),
    isDiscoveringLan: Boolean = false,
    onRefreshLanDiscovery: () -> Unit = {},
    isJoiningCommittee: Boolean = false,
    committeeError: String? = null,
    isJoiningTeamLeader: Boolean = false,
    teamLeaderError: String? = null,
    onOpenViewerBroadcast: (String) -> Unit = {},
    onJoinCommittee: (roomId: String, broadcastUrl: String, memberName: String, pin: String) -> Unit = { _, _, _, _ -> },
    onJoinTeamLeader: (hostOrCode: String, leaderName: String, password: String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var isEditingRequest by rememberSaveable { mutableStateOf(false) }
    var isAdminPanelOpen by rememberSaveable { mutableStateOf(false) }
    var adminTabName by rememberSaveable { mutableStateOf(AdminPanelTab.ACTIVATION.name) }
    val adminTab = remember(adminTabName) {
        AdminPanelTab.entries.firstOrNull { it.name == adminTabName } ?: AdminPanelTab.ACTIVATION
    }
    var entryModeName by rememberSaveable { mutableStateOf(EntryPortalMode.VIEWER.name) }
    val entryMode = remember(entryModeName) {
        EntryPortalMode.entries.firstOrNull { it.name == entryModeName } ?: EntryPortalMode.VIEWER
    }

    LaunchedEffect(submittedTransitionNonce) {
        if (submittedTransitionNonce > 0) {
            isEditingRequest = false
            isAdminPanelOpen = true
            adminTabName = AdminPanelTab.ACTIVATION.name
        }
    }

    val seedDisplayName = serverActivation?.displayName?.takeIf { it.isNotBlank() }
        ?: localRequestState.displayName
    val seedOrgName = serverActivation?.organizationName?.takeIf { it.isNotBlank() }
        ?: localRequestState.organizationName
    val seedNote = serverActivation?.note?.takeIf { it.isNotBlank() }
        ?: localRequestState.note
    val seedEmail = serverActivation?.email?.takeIf {
        it.isNotBlank() && !it.endsWith("@ramadanquiz.local", ignoreCase = true)
    } ?: localRequestState.email
    val seedRole = serverActivation?.requestedRole?.takeIf { it in AccessRole.requestableRoles }
        ?: localRequestState.requestedRole.takeIf { it in AccessRole.requestableRoles }
        ?: AccessRole.MANAGER
    val seedPlan = serverActivation?.requestedPlan?.takeIf { !it.isTrial }
        ?: localRequestState.requestedPlan.takeIf { !it.isTrial }
        ?: SubscriptionPlan.ONE_MONTH

    var selectedRoleName by rememberSaveable(seedRole.name) {
        mutableStateOf(seedRole.name)
    }
    var selectedPlanName by rememberSaveable(seedPlan.name) {
        mutableStateOf(seedPlan.name)
    }
    var displayName by rememberSaveable(seedDisplayName) {
        mutableStateOf(seedDisplayName)
    }
    var organizationName by rememberSaveable(seedOrgName) {
        mutableStateOf(seedOrgName)
    }
    var emailInput by rememberSaveable(seedEmail) {
        mutableStateOf(seedEmail)
    }
    var note by rememberSaveable(seedNote) {
        mutableStateOf(seedNote)
    }

    var showNameValidationError by remember { mutableStateOf(false) }

    val selectedRole = AccessRole.fromCode(selectedRoleName)
        .takeIf { it in AccessRole.requestableRoles } ?: AccessRole.MANAGER
    val selectedPlan = SubscriptionPlan.fromCode(selectedPlanName)
        .takeIf { !it.isTrial } ?: SubscriptionPlan.ONE_MONTH

    val nowMillis = System.currentTimeMillis()
    val isTrialActive = trialState.isActiveNow(nowMillis)
    val isTrialExpired = trialState.isExpiredNow(nowMillis)

    val buildDraft: () -> PendingActivationDraft = {
        PendingActivationDraft(
            displayName = displayName.trim(),
            organizationName = organizationName.trim(),
            note = note.trim(),
            requestedRole = selectedRole,
            requestedPlan = selectedPlan,
            email = emailInput.trim()
        )
    }

    // Enter dedicated Waiting Screen ONLY when a real record is confirmed on Firestore server
    val showWaitingScreen = serverActivation != null && !isEditingRequest

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        EmeraldDeep,
                        EmeraldDeep.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedContent(
            targetState = isAdminPanelOpen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "auth_portal_vs_admin_panel",
            modifier = Modifier.fillMaxSize()
        ) { panelOpen ->
            if (!panelOpen) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 600.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AuthTopAdminBar(
                            hasStatusBadge = serverActivation != null || isTrialActive,
                            onOpenAdminPanel = {
                                adminTabName = AdminPanelTab.ACTIVATION.name
                                isAdminPanelOpen = true
                            }
                        )

                        if (serverActivation != null) {
                            CompactActivationStatusPill(
                                activation = serverActivation,
                                deviceSignatureKey = deviceSignatureKey,
                                nowMillis = nowMillis,
                                onClick = {
                                    adminTabName = AdminPanelTab.ACTIVATION.name
                                    isAdminPanelOpen = true
                                }
                            )
                        } else if (isTrialActive) {
                            val remaining = trialState.remainingDaysAt(nowMillis)
                            CompactTrialActivePill(
                                remainingDays = remaining,
                                onClick = {
                                    adminTabName = AdminPanelTab.ACTIVATION.name
                                    isAdminPanelOpen = true
                                }
                            )
                        }

                        AuthHeroHeader(isWaitingScreen = false)

                        RoleEntryModeSelector(
                            selectedMode = entryMode,
                            onModeSelected = { entryModeName = it.name }
                        )

                        AnimatedContent(
                            targetState = entryMode,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "auth_entry_mode_switch"
                        ) { currentMode ->
                            when (currentMode) {
                                EntryPortalMode.VIEWER -> {
                                    ViewerEntryCard(
                                        initialUrl = initialViewerUrl,
                                        discoveredRooms = discoveredLanRooms,
                                        isDiscoveringRooms = isDiscoveringLan,
                                        onRefreshDiscovery = onRefreshLanDiscovery,
                                        onOpenBroadcast = onOpenViewerBroadcast
                                    )
                                }

                                EntryPortalMode.TEAM_LEADER -> {
                                    TeamLeaderEntryCard(
                                        initialHostOrCode = initialTeamLeaderHost,
                                        discoveredRooms = discoveredLanRooms,
                                        isDiscoveringRooms = isDiscoveringLan,
                                        onRefreshDiscovery = onRefreshLanDiscovery,
                                        isLoading = isJoiningTeamLeader,
                                        errorMessage = teamLeaderError,
                                        onJoinTeamLeader = onJoinTeamLeader
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            } else {
                BackHandler {
                    isAdminPanelOpen = false
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 600.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AdminActivationTopHeader(
                            onBack = { isAdminPanelOpen = false }
                        )

                        AdminPanelModeSelector(
                            selectedTab = adminTab,
                            onTabSelected = { adminTabName = it.name }
                        )

                        AnimatedContent(
                            targetState = adminTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "admin_panel_tab_switch"
                        ) { currentTab ->
                            when (currentTab) {
                                AdminPanelTab.COMMITTEE -> {
                                    CommitteeEntryCard(
                                        discoveredRooms = discoveredLanRooms,
                                        isDiscoveringRooms = isDiscoveringLan,
                                        onRefreshDiscovery = onRefreshLanDiscovery,
                                        isLoading = isJoiningCommittee,
                                        errorMessage = committeeError,
                                        onJoinCommittee = onJoinCommittee
                                    )
                                }

                                AdminPanelTab.ACTIVATION -> {
                                    AnimatedContent(
                                        targetState = showWaitingScreen,
                                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                                        label = "auth_request_or_waiting"
                                    ) { waitingMode ->
                                        if (waitingMode && serverActivation != null) {
                                            DedicatedWaitingApprovalView(
                                                activation = serverActivation,
                                                deviceSignatureKey = deviceSignatureKey,
                                                isTrialActive = isTrialActive,
                                                isTrialExpired = isTrialExpired,
                                                trialRemainingDays = trialState.remainingDaysAt(nowMillis),
                                                isLoading = isLoading,
                                                isCheckingStatus = isCheckingStatus,
                                                errorMessage = errorMessage,
                                                statusInfoMessage = statusInfoMessage,
                                                nowMillis = nowMillis,
                                                onCheckDatabaseStatus = onCheckDatabaseStatus,
                                                onShareRequest = {
                                                    val reqDeviceKey = serverActivation.deviceSignatureKey.ifBlank { deviceSignatureKey }
                                                    val shareText = formatRequestShareMessage(
                                                        name = serverActivation.displayName,
                                                        org = serverActivation.organizationName,
                                                        role = serverActivation.requestedRole.titleAr,
                                                        plan = "${serverActivation.requestedPlan.titleAr} (${serverActivation.requestedPlan.subtitleAr})",
                                                        deviceKey = reqDeviceKey,
                                                        note = serverActivation.note
                                                    )
                                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    try {
                                                        context.startActivity(Intent.createChooser(sendIntent, "إرسال طلب التفعيل عبر"))
                                                    } catch (_: Exception) {
                                                        clipboardManager.setText(AnnotatedString(shareText))
                                                        Toast.makeText(context, "تم نسخ تفاصيل الطلب إلى الحافظة", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                onCopyDeviceKey = {
                                                    val key = serverActivation.deviceSignatureKey.ifBlank { deviceSignatureKey }
                                                    if (key.isNotBlank()) {
                                                        clipboardManager.setText(AnnotatedString(key))
                                                        Toast.makeText(context, "تم نسخ مفتاح توقيع الجهاز", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                onResumeTrial = onResumeDirectTrial,
                                                onStartTrial = {
                                                    val role = serverActivation.requestedRole
                                                        .takeIf { it in AccessRole.requestableRoles }
                                                        ?: AccessRole.MANAGER
                                                    onStartDirectTrial(role)
                                                },
                                                onEditRequest = {
                                                    isEditingRequest = true
                                                    onClearLocalRequest()
                                                }
                                            )
                                        } else {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                DirectTrialBannerCard(
                                                    trialState = trialState,
                                                    isTrialActive = isTrialActive,
                                                    isTrialExpired = isTrialExpired,
                                                    selectedRole = selectedRole,
                                                    isLoading = isLoading,
                                                    nowMillis = nowMillis,
                                                    onStartDirectTrial = { onStartDirectTrial(selectedRole) },
                                                    onResumeDirectTrial = onResumeDirectTrial
                                                )

                                                ActivationRequestFormCard(
                                                    isUpdate = serverActivation != null,
                                                    selectedRole = selectedRole,
                                                    onRoleSelected = { selectedRoleName = it.name },
                                                    selectedPlan = selectedPlan,
                                                    onPlanSelected = { selectedPlanName = it.name },
                                                    displayName = displayName,
                                                    onDisplayNameChange = {
                                                        displayName = it.take(80)
                                                        if (showNameValidationError && it.trim().length >= 2) {
                                                            showNameValidationError = false
                                                        }
                                                    },
                                                    showNameValidationError = showNameValidationError,
                                                    organizationName = organizationName,
                                                    onOrganizationNameChange = { organizationName = it.take(100) },
                                                    emailInput = emailInput,
                                                    onEmailChange = { emailInput = it.take(150) },
                                                    note = note,
                                                    onNoteChange = { note = it.take(300) },
                                                    deviceSignatureKey = deviceSignatureKey,
                                                    isLoading = isLoading,
                                                    isCheckingStatus = isCheckingStatus,
                                                    errorMessage = errorMessage,
                                                    statusInfoMessage = statusInfoMessage,
                                                    onCopyDeviceKey = {
                                                        if (deviceSignatureKey.isNotBlank()) {
                                                            clipboardManager.setText(AnnotatedString(deviceSignatureKey))
                                                            Toast.makeText(context, "تم نسخ مفتاح الجهاز", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    onSubmit = {
                                                        if (displayName.trim().length < 2) {
                                                            showNameValidationError = true
                                                        } else {
                                                            showNameValidationError = false
                                                            onSubmitDirectRequest(buildDraft())
                                                        }
                                                    },
                                                    onBackToWaiting = if (serverActivation != null) {
                                                        { isEditingRequest = false }
                                                    } else null,
                                                    onCheckDatabaseStatus = onCheckDatabaseStatus
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthTopAdminBar(
    hasStatusBadge: Boolean,
    onOpenAdminPanel: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onOpenAdminPanel,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.14f),
            border = BorderStroke(1.2.dp, GoldLuminous.copy(alpha = 0.72f)),
            modifier = Modifier
                .height(48.dp)
                .testTag("auth_admin_activation_settings_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "طلب التفعيل والإدارة",
                    tint = GoldLuminous,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "طلب التفعيل والإدارة",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (hasStatusBadge) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(GoldLuminous)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminActivationTopHeader(onBack: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, GoldLuminous.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("admin_panel_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "العودة لبوابة الدخول",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "طلب التفعيل والإدارة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "التجربة المجانية • تفعيل المدير • لجنة التحكيم",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldLuminous
                )
            }
            Surface(
                shape = CircleShape,
                color = GoldLuminous.copy(alpha = 0.2f),
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = GoldLuminous,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactActivationStatusPill(
    activation: UserActivation,
    deviceSignatureKey: String,
    nowMillis: Long,
    onClick: () -> Unit
) {
    val isMismatch = activation.status == ActivationStatus.APPROVED && !activation.isAllowedOnDevice(deviceSignatureKey)
    val isExpired = activation.isExpiredAt(nowMillis)
    val statusLabel = when {
        isMismatch -> "الاشتراك مرتبط بجهاز آخر • عرض التفاصيل"
        activation.status == ActivationStatus.REJECTED -> "تم رفض طلب التفعيل • اضغط للمراجعة"
        activation.status == ActivationStatus.SUSPENDED -> "الاشتراك موقوف مؤقتاً • عرض التفاصيل"
        isExpired -> "انتهت مدة الاشتراك • اضغط للتجديد"
        else -> "لديك طلب تفعيل قيد المراجعة • متابعة الحالة"
    }
    val tint = if (isMismatch || isExpired || activation.status == ActivationStatus.REJECTED || activation.status == ActivationStatus.SUSPENDED) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        GoldLuminous.copy(alpha = 0.2f)
    }
    val contentTint = if (isMismatch || isExpired || activation.status == ActivationStatus.REJECTED || activation.status == ActivationStatus.SUSPENDED) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        GoldLuminous
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = tint,
        border = BorderStroke(1.dp, contentTint.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_compact_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.HourglassTop,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = contentTint,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CompactTrialActivePill(
    remainingDays: Int?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = SuccessGreen.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_compact_trial_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = GoldLuminous,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "التجربة المجانية نشطة (متبقي ${remainingDays ?: 0} يوم) • اضغط للاستكمال",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AuthHeroHeader(isWaitingScreen: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                GoldLuminous.copy(alpha = 0.35f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Surface(
                shape = CircleShape,
                color = GoldLuminous.copy(alpha = 0.16f),
                border = BorderStroke(2.dp, GoldLuminous.copy(alpha = 0.82f)),
                modifier = Modifier.size(78.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_ramadan_banner),
                    contentDescription = stringResource(id = R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }

        Text(
            text = stringResource(id = R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )

        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, GoldLuminous.copy(alpha = 0.42f))
        ) {
            Text(
                text = if (isWaitingScreen) {
                    "متابعة حالة طلب التفعيل من قاعدة البيانات"
                } else {
                    "بوابة المشاهدة والفرق • اتصال مباشر وسريع"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = GoldLuminous,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun DirectTrialBannerCard(
    trialState: LocalTrialState,
    isTrialActive: Boolean,
    isTrialExpired: Boolean,
    selectedRole: AccessRole,
    isLoading: Boolean,
    nowMillis: Long,
    onStartDirectTrial: () -> Unit,
    onResumeDirectTrial: () -> Unit
) {
    val containerColor = if (isTrialExpired) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    }
    val borderColor = if (isTrialExpired) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
    } else {
        GoldLuminous.copy(alpha = 0.85f)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.2.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when {
                isTrialExpired -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TimerOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "انتهت مدة التجربة المجانية (3 أيام)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "أرسل طلب التفعيل إلى قاعدة البيانات أدناه للاستمرار في استخدام البرنامج.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                isTrialActive -> {
                    val remaining = trialState.remainingDaysAt(nowMillis)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "التجربة المجانية نشطة (متبقي $remaining يوم)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "صلاحية ${trialState.role.titleAr} — يمكنك الدخول فوراً أو إرسال طلب دائم بالأسفل.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onResumeDirectTrial,
                        enabled = !isLoading,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("auth_resume_trial_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استكمال الدخول المباشر للتجربة", fontWeight = FontWeight.Bold)
                    }
                }

                else -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = GoldLuminous.copy(alpha = 0.22f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = EmeraldDeep,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تجربة مجانية فورية لمدة 3 أيام",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "دخول مباشر بصلاحية (${selectedRole.titleAr}) بدون انتظار موافقة (مرة واحدة لكل جهاز).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onStartDirectTrial,
                        enabled = !isLoading,
                        shape = CircleShape,
                        border = BorderStroke(1.2.dp, EmeraldDeep),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("auth_direct_trial_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("دخول مباشر — تجربة 3 أيام", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivationRequestFormCard(
    isUpdate: Boolean,
    selectedRole: AccessRole,
    onRoleSelected: (AccessRole) -> Unit,
    selectedPlan: SubscriptionPlan,
    onPlanSelected: (SubscriptionPlan) -> Unit,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    showNameValidationError: Boolean,
    organizationName: String,
    onOrganizationNameChange: (String) -> Unit,
    emailInput: String,
    onEmailChange: (String) -> Unit,
    note: String,
    onNoteChange: (String) -> Unit,
    deviceSignatureKey: String,
    isLoading: Boolean,
    isCheckingStatus: Boolean,
    errorMessage: String?,
    statusInfoMessage: String?,
    onCopyDeviceKey: () -> Unit,
    onSubmit: () -> Unit,
    onBackToWaiting: (() -> Unit)?,
    onCheckDatabaseStatus: () -> Unit
) {
    val fieldShape = RoundedCornerShape(14.dp)

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = EmeraldDeep.copy(alpha = 0.12f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = EmeraldDeep,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isUpdate) "تحديث طلب التفعيل" else "طلب تفعيل البرنامج",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "يُحفظ الطلب مباشرة في قاعدة البيانات السحابية وينقلك فوراً لشاشة المتابعة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // 1. Role Dropdown (Compact & Modern)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "1. نوع الطلب (الصلاحية المطلوبة)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                AccessRoleDropdownButton(
                    selectedRole = selectedRole,
                    onRoleSelected = onRoleSelected,
                    enabled = !isLoading,
                    buttonTestTag = "auth_role_dropdown_button",
                    itemTestTagPrefix = "auth_role"
                )
            }

            // 2. Plan Dropdown
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "2. مدة الاشتراك المطلوبة",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                SubscriptionPlanDropdownButton(
                    selectedPlan = selectedPlan,
                    onPlanSelected = onPlanSelected,
                    enabled = !isLoading,
                    buttonTestTag = "auth_plan_dropdown_button",
                    itemTestTagPrefix = "auth_plan"
                )
            }

            // 3. Applicant Data
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "3. بيانات مقدم الطلب",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = displayName,
                    onValueChange = onDisplayNameChange,
                    enabled = !isLoading,
                    isError = showNameValidationError,
                    shape = fieldShape,
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    label = { Text("الاسم الكامل *") },
                    supportingText = if (showNameValidationError) {
                        { Text("يرجى إدخال اسم مقدم الطلب (حرفين على الأقل)") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_name_input")
                )

                OutlinedTextField(
                    value = organizationName,
                    onValueChange = onOrganizationNameChange,
                    enabled = !isLoading,
                    shape = fieldShape,
                    leadingIcon = { Icon(Icons.Filled.EmojiEvents, contentDescription = null) },
                    label = { Text("اسم المسابقة أو الجهة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_org_input")
                )

                OutlinedTextField(
                    value = emailInput,
                    onValueChange = onEmailChange,
                    enabled = !isLoading,
                    shape = fieldShape,
                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                    label = { Text("البريد الإلكتروني (اختياري لربطه بحساب جوجل لاحقاً)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_email_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = onNoteChange,
                    enabled = !isLoading,
                    shape = fieldShape,
                    leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                    label = { Text("رقم الهاتف أو ملاحظات للمالك (مهم للتواصل)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_note_input")
                )
            }

            if (deviceSignatureKey.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhonelinkLock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "توقيع الجهاز: $deviceSignatureKey",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onCopyDeviceKey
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

            if (!errorMessage.isNullOrBlank()) {
                AuthErrorBanner(errorMessage = errorMessage)
            }
            if (!statusInfoMessage.isNullOrBlank()) {
                AuthInfoBanner(message = statusInfoMessage)
            }

            Button(
                onClick = onSubmit,
                enabled = !isLoading,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldDeep,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("auth_submit_direct_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("جارٍ الإرسال والتحقق من الحفظ…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("إرسال طلب التفعيل إلى قاعدة البيانات", fontWeight = FontWeight.Bold)
                }
            }

            if (onBackToWaiting != null) {
                OutlinedButton(
                    onClick = onBackToWaiting,
                    enabled = !isLoading,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("العودة إلى واجهة انتظار الموافقة")
                }
            } else {
                OutlinedButton(
                    onClick = onCheckDatabaseStatus,
                    enabled = !isLoading && !isCheckingStatus,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("auth_check_existing_activation_button")
                ) {
                    if (isCheckingStatus) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جارٍ فحص قاعدة البيانات…")
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("لدي طلب سابق / التحقق من قاعدة البيانات")
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "المتابعة عبر حساب جوجل متاحة اختيارياً من قسم الإعدادات بعد التفعيل",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun DedicatedWaitingApprovalView(
    activation: UserActivation,
    deviceSignatureKey: String,
    isTrialActive: Boolean,
    isTrialExpired: Boolean,
    trialRemainingDays: Int?,
    isLoading: Boolean,
    isCheckingStatus: Boolean,
    errorMessage: String?,
    statusInfoMessage: String?,
    nowMillis: Long,
    onCheckDatabaseStatus: () -> Unit,
    onShareRequest: () -> Unit,
    onCopyDeviceKey: () -> Unit,
    onResumeTrial: () -> Unit,
    onStartTrial: () -> Unit,
    onEditRequest: () -> Unit
) {
    val isDeviceMismatch = activation.status == ActivationStatus.APPROVED &&
        !activation.isAllowedOnDevice(deviceSignatureKey)
    val isExpired = activation.isExpiredAt(nowMillis)
    val isRejected = activation.status == ActivationStatus.REJECTED
    val isSuspended = activation.status == ActivationStatus.SUSPENDED
    val isPending = !isDeviceMismatch && !isExpired && !isRejected && !isSuspended

    val accentColor = when {
        isRejected || isSuspended || isExpired || isDeviceMismatch -> MaterialTheme.colorScheme.error
        else -> GoldLuminous
    }

    val headerIcon = when {
        isDeviceMismatch -> Icons.Filled.PhonelinkLock
        isRejected || isSuspended -> Icons.Filled.Block
        isExpired -> Icons.Filled.TimerOff
        else -> Icons.Filled.HourglassTop
    }

    val headerTitle = when {
        isDeviceMismatch -> "هذا الاشتراك مقيد بجهاز آخر"
        isRejected -> "تم رفض طلب التفعيل السابق"
        isSuspended -> "تم إيقاف هذا الاشتراك مؤقتاً"
        isExpired -> "انتهت مدة اشتراكك"
        else -> "طلبك مسجّل وبانتظار موافقة المالك"
    }

    val headerSubtitle = when {
        isDeviceMismatch -> "مفتاح توقيع جهازك الحالي يختلف عن الجهاز المرتبط بهذا الاشتراك."
        isRejected -> activation.rejectionReason.ifBlank {
            "يمكنك تعديل بيانات الطلب وإعادة إرساله إلى قاعدة البيانات للمراجعة."
        }
        isSuspended -> activation.rejectionReason.ifBlank {
            "يرجى التواصل مع مالك البرنامج لإعادة تفعيل اشتراكك."
        }
        isExpired -> "انتهت صلاحية التفعيل السابقة (${activation.approvedRole.titleAr}). يمكنك إرسال طلب تجديد."
        else -> "تم تأكيد حفظ طلبك في قاعدة البيانات السحابية بنجاح. سيُفتح البرنامج تلقائياً فور موافقة المالك."
    }

    val effectiveDevKey = activation.deviceSignatureKey.ifBlank { deviceSignatureKey }
    val submittedDateText = remember(activation.updatedAtMillis, activation.createdAtMillis) {
        val millis = activation.updatedAtMillis ?: activation.createdAtMillis
        if (millis != null) {
            SimpleDateFormat("yyyy/MM/dd - hh:mm a", Locale.forLanguageTag("ar")).format(Date(millis))
        } else {
            "الآن (تم الحفظ بالسحابة)"
        }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.9f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_device_status_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Cloud Sync Badge
            Surface(
                shape = CircleShape,
                color = if (isPending) {
                    SuccessGreen.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = if (isPending) SuccessGreen else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPending) {
                            "متصل بقاعدة البيانات • يتم التحقق تلقائياً من الموافقة"
                        } else {
                            "الحالة مسحوبة مباشرة من قاعدة البيانات السحابية"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isPending) SuccessGreen else MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            if (isPending) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = EmeraldDeep,
                    trackColor = EmeraldDeep.copy(alpha = 0.14f)
                )
            }

            // Hero Status Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.65f)),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = headerIcon,
                            contentDescription = null,
                            tint = if (isPending) EmeraldDeep else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isPending) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = headerSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                AuthErrorBanner(errorMessage = errorMessage)
            }
            if (!statusInfoMessage.isNullOrBlank()) {
                AuthInfoBanner(message = statusInfoMessage)
            }

            // Stored Cloud Record Summary Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "بيانات الطلب المسجّل في قاعدة البيانات",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    DetailRow(
                        label = "حالة قاعدة البيانات",
                        value = when {
                            isDeviceMismatch -> "مرتبط بجهاز آخر"
                            isRejected -> "مرفوض"
                            isSuspended -> "موقوف"
                            isExpired -> "منتهي"
                            else -> "محفوظ بالسحابة (قيد المراجعة)"
                        }
                    )
                    if (activation.displayName.isNotBlank()) {
                        DetailRow(label = "مقدم الطلب", value = activation.displayName)
                    }
                    DetailRow(label = "نوع الطلب (الصلاحية)", value = activation.requestedRole.titleAr)
                    DetailRow(
                        label = "الباقة المطلوبة",
                        value = "${activation.requestedPlan.titleAr} (${activation.requestedPlan.subtitleAr})"
                    )
                    if (activation.organizationName.isNotBlank()) {
                        DetailRow(label = "الجهة / المسابقة", value = activation.organizationName)
                    }
                    if (activation.email.isNotBlank() &&
                        !activation.email.endsWith("@ramadanquiz.local", ignoreCase = true)
                    ) {
                        DetailRow(label = "البريد الإلكتروني", value = activation.email)
                    }
                    if (activation.note.isNotBlank()) {
                        DetailRow(label = "التواصل / الملاحظات", value = activation.note)
                    }
                    DetailRow(label = "تاريخ التسجيل", value = submittedDateText)
                    if (effectiveDevKey.isNotBlank()) {
                        DetailRow(label = "توقيع الجهاز", value = effectiveDevKey, isMonospace = true)
                    }
                }
            }

            // Primary Action: Instant DB Approval Check
            Button(
                onClick = onCheckDatabaseStatus,
                enabled = !isCheckingStatus && !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldDeep,
                    contentColor = Color.White
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("auth_check_db_status_button")
            ) {
                if (isCheckingStatus) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("جارٍ الفحص من قاعدة البيانات…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("التحقق من الموافقة من قاعدة البيانات الآن", fontWeight = FontWeight.Bold)
                }
            }

            if (isDeviceMismatch && effectiveDevKey.isNotBlank()) {
                OutlinedButton(
                    onClick = onCopyDeviceKey,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("نسخ مفتاح توقيع هذا الجهاز للمالك")
                }
            } else {
                OutlinedButton(
                    onClick = onShareRequest,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("إرسال تفاصيل الطلب للمالك عبر واتساب / مشاركة")
                }
            }

            if (isTrialActive) {
                OutlinedButton(
                    onClick = onResumeTrial,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("استكمال الدخول المباشر للتجربة (متبقي $trialRemainingDays يوم)")
                }
            } else if (!isTrialExpired && !isDeviceMismatch && !isSuspended) {
                OutlinedButton(
                    onClick = onStartTrial,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("الدخول بالتجربة المجانية (3 أيام) أثناء الانتظار")
                }
            }

            if (!isSuspended && !isDeviceMismatch) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = onEditRequest) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isRejected || isExpired) {
                                "تعديل البيانات وإعادة إرسال الطلب"
                            } else {
                                "تعديل بيانات الطلب أو إرسال طلب محدث"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    isMonospace: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = if (isMonospace) FontFamily.Monospace else FontFamily.Default,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

fun formatRequestShareMessage(
    name: String,
    org: String,
    role: String,
    plan: String,
    deviceKey: String,
    note: String
): String = buildString {
    appendLine("طلب تفعيل برنامج المسابقة الرمضانية 🌙")
    appendLine("• مقدم الطلب: $name")
    if (org.isNotBlank()) appendLine("• الجهة / المسابقة: $org")
    appendLine("• نوع الطلب (الصلاحية): $role")
    appendLine("• مدة الاشتراك: $plan")
    if (deviceKey.isNotBlank()) appendLine("• مفتاح توقيع الجهاز: $deviceKey")
    if (note.isNotBlank()) appendLine("• ملاحظات / رقم التواصل: $note")
    appendLine("تم إرسال الطلب إلى قاعدة البيانات، يرجى المراجعة والموافقة من لوحة المالك.")
}

@Composable
private fun AuthErrorBanner(errorMessage: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun AuthInfoBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
