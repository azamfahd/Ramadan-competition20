package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.preferences.LocalActivationRequestState
import com.example.data.preferences.LocalTrialState
import com.example.data.repository.DeviceActivationObservation
import com.example.data.repository.SubmitActivationOutcome
import com.example.di.appViewModel
import com.example.domain.model.AccessRole
import com.example.domain.model.ActivationStatus
import com.example.domain.model.AppSettings
import com.example.domain.model.PendingActivationDraft
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserAccessSession
import com.example.domain.model.UserActivation
import com.example.presentation.auth.GoogleAuthHelper
import com.example.presentation.auth.GoogleAuthHelper.authStateFlow
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.navigation.RamadanQuizNavGraph
import com.example.presentation.screens.auth.AccessGateUiState
import com.example.presentation.screens.auth.AccessGateViewModel
import com.example.presentation.screens.auth.ActivationScreen
import com.example.presentation.screens.auth.AuthScreen
import com.example.presentation.screens.display.ExternalAudiencePresentation
import com.example.presentation.theme.RamadanQuizTheme
import com.example.updates.InAppUpdateHost
import com.example.updates.ReleaseUpdateMonitor
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) ReleaseUpdateMonitor.enqueueImmediateCheck(this)
        }

    private var externalPresentation: ExternalAudiencePresentation? = null
    private var displayManager: DisplayManager? = null
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = updateExternalPresentation()
        override fun onDisplayRemoved(displayId: Int) = updateExternalPresentation()
        override fun onDisplayChanged(displayId: Int) = updateExternalPresentation()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch(Dispatchers.IO) {
            ReleaseUpdateMonitor.schedule(this@MainActivity)
        }
        requestNotificationPermissionIfNeeded()
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager

        val container = (application as RamadanQuizApp).container
        val settingsRepo = container.repositories.settingsRepository
        val audienceHolder = container.audienceDisplayHolder

        setContent {
            val settings by settingsRepo.observeSettings()
                .collectAsStateWithLifecycle(initialValue = AppSettings())

            LaunchedEffect(settings.competitionName, settings.organizerName) {
                audienceHolder.update { prev ->
                    prev.copy(
                        competitionName = settings.competitionName,
                        organizerName = settings.organizerName
                    )
                }
            }

            val darkTheme = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RamadanQuizTheme(darkTheme = darkTheme) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        InAppUpdateHost {
                            AuthAndActivationGate()
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        displayManager?.registerDisplayListener(displayListener, null)
        updateExternalPresentation()
    }

    override fun onStop() {
        super.onStop()
        displayManager?.unregisterDisplayListener(displayListener)
        runCatching { externalPresentation?.dismiss() }
        externalPresentation = null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            (application as? RamadanQuizApp)?.container?.releaseActiveResources()
        }
    }

    private fun updateExternalPresentation() {
        val dm = displayManager ?: return
        val presentationDisplays = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        val secondaryDisplay = presentationDisplays.firstOrNull()
        if (secondaryDisplay == null) {
            runCatching { externalPresentation?.dismiss() }
            externalPresentation = null
            return
        }
        if (externalPresentation?.display?.displayId == secondaryDisplay.displayId) return
        runCatching { externalPresentation?.dismiss() }
        val holder = (application as RamadanQuizApp).container.audienceDisplayHolder
        externalPresentation = runCatching {
            ExternalAudiencePresentation(this, secondaryDisplay, holder).also { it.show() }
        }.getOrNull()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            lifecycleScope.launch(Dispatchers.IO) {
                ReleaseUpdateMonitor.enqueueImmediateCheck(this@MainActivity)
            }
            return
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            lifecycleScope.launch(Dispatchers.IO) {
                ReleaseUpdateMonitor.enqueueImmediateCheck(this@MainActivity)
            }
            return
        }

        val preferences = getSharedPreferences("update_notifications", MODE_PRIVATE)
        if (!preferences.getBoolean("permission_requested", false)) {
            preferences.edit().putBoolean("permission_requested", true).apply()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun AuthAndActivationGate() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appContainer = remember(context) {
        (context.applicationContext as RamadanQuizApp).container
    }
    val localTrialManager = appContainer.localTrialManager
    val localActivationManager = appContainer.localActivationManager
    val activationRepository = appContainer.activationRepository
    val deviceSignatureKey = appContainer.deviceSignatureInfo.deviceSignatureKey

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    val trialStateOrNull by localTrialManager.trialStateFlow
        .collectAsStateWithLifecycle(initialValue = null)
    val localRequestState by localActivationManager.requestStateFlow
        .collectAsStateWithLifecycle(initialValue = LocalActivationRequestState())
    var deviceSyncRetryNonce by remember { mutableStateOf(0) }
    val deviceObservation by remember(deviceSignatureKey, deviceSyncRetryNonce) {
        activationRepository.observeDeviceActivationState(deviceSignatureKey)
    }.collectAsStateWithLifecycle(initialValue = DeviceActivationObservation.Loading)

    var lastManualSyncMillis by remember { mutableStateOf(0L) }
    var manualServerActivation by remember { mutableStateOf<UserActivation?>(null) }

    var isSubmittingRequest by remember { mutableStateOf(false) }
    var isCheckingStatus by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var statusInfoMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(deviceObservation) {
        when (val obs = deviceObservation) {
            is DeviceActivationObservation.Synced -> {
                if (obs.timestampMillis >= lastManualSyncMillis) {
                    manualServerActivation = obs.activation
                    if (obs.activation == null && localRequestState.hasPendingRequest) {
                        localActivationManager.clearRequest()
                    }
                }
            }
            is DeviceActivationObservation.SyncError -> {
                if (obs.isFatalConfigOrPermissionError && authError.isNullOrBlank()) {
                    authError = obs.message
                }
            }
            DeviceActivationObservation.Loading -> Unit
        }
    }

    val effectiveDeviceActivation = manualServerActivation
    val isSyncingDeviceStatus = deviceObservation is DeviceActivationObservation.Loading
    var submittedTransitionNonce by remember { mutableStateOf(0) }
    var pendingDraft by remember { mutableStateOf<PendingActivationDraft?>(null) }
    var forceShowAuth by rememberSaveable { mutableStateOf(false) }
    var openSettingsAfterAuth by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            GoogleAuthHelper.attemptAutoSignIn(context = context)
        }
    }

    val signedInUser = currentUser
    val trialState = trialStateOrNull
    val nowMillis = System.currentTimeMillis()
    val deviceApprovedSession: UserAccessSession? = effectiveDeviceActivation
        ?.takeIf {
            it.status == ActivationStatus.APPROVED &&
                it.approvedRole != AccessRole.NONE &&
                !it.isExpiredAt(nowMillis) &&
                it.isAllowedOnDevice(deviceSignatureKey)
        }
        ?.let { act ->
            UserAccessSession(
                uid = act.userId,
                email = act.email.takeIf { e ->
                    e.isNotBlank() && !e.endsWith("@ramadanquiz.local", ignoreCase = true)
                }.orEmpty(),
                displayName = act.displayName.ifBlank { "مستخدم مفعل" },
                role = act.approvedRole,
                expiresAtMillis = act.expiresAtMillis,
                isLifetime = act.isLifetimeApproval,
                isTrial = act.isTrialSubscription,
                activation = act
            )
        }

    LaunchedEffect(deviceApprovedSession != null) {
        if (deviceApprovedSession != null) {
            forceShowAuth = false
            authError = null
            statusInfoMessage = null
        }
    }

    if (signedInUser != null) {
        var useLocalTrialWhilePending by rememberSaveable(signedInUser.uid) {
            mutableStateOf(false)
        }
        var signedInFromSettingsSession by rememberSaveable(signedInUser.uid) {
            mutableStateOf(openSettingsAfterAuth)
        }
        LaunchedEffect(openSettingsAfterAuth) {
            if (openSettingsAfterAuth) {
                signedInFromSettingsSession = true
            }
        }
        LaunchedEffect(pendingDraft) {
            if (pendingDraft != null) {
                useLocalTrialWhilePending = false
            }
        }
        val effectiveDraft = pendingDraft ?: (if (localRequestState.hasPendingRequest) localRequestState.toDraft() else null)
        key(signedInUser.uid) {
            AccessGateContent(
                user = signedInUser,
                initialPendingDraft = effectiveDraft,
                onDraftConsumed = {
                    pendingDraft = null
                    scope.launch { localActivationManager.clearRequest() }
                },
                openSettingsOnLaunch = openSettingsAfterAuth,
                onSettingsOpened = { openSettingsAfterAuth = false },
                deviceApprovedSession = deviceApprovedSession,
                keepInAppOnSettingsSignIn = signedInFromSettingsSession,
                trialState = trialState,
                useLocalTrialWhilePending = useLocalTrialWhilePending,
                onStartLocalTrialWhilePending = { role ->
                    scope.launch {
                        val started = localTrialManager.startDirectTrial(role)
                        val now = System.currentTimeMillis()
                        if (started || (trialState?.isActiveNow(now) == true)) {
                            useLocalTrialWhilePending = true
                        }
                    }
                },
                onResumeLocalTrialWhilePending = {
                    forceShowAuth = false
                    openSettingsAfterAuth = false
                    useLocalTrialWhilePending = true
                },
                onExitLocalTrialToWaiting = {
                    useLocalTrialWhilePending = false
                },
                onTouchTrialClock = {
                    scope.launch {
                        localTrialManager.touchClock()
                    }
                },
                onSignOut = {
                    pendingDraft = null
                    useLocalTrialWhilePending = false
                    signedInFromSettingsSession = false
                    forceShowAuth = true
                    openSettingsAfterAuth = false
                    scope.launch {
                        GoogleAuthHelper.signOut(context)
                    }
                }
            )
        }
    } else if (trialState == null) {
        LoadingIndicator(modifier = Modifier.fillMaxSize())
    } else if (!forceShowAuth && deviceApprovedSession != null) {
        RamadanQuizNavGraph(
            userAccess = deviceApprovedSession,
            onBeforeSettingsGoogleSignIn = {
                openSettingsAfterAuth = true
            },
            onSignOut = {
                forceShowAuth = true
            }
        )
    } else if (!forceShowAuth && trialState.isActiveNow(nowMillis)) {
        LaunchedEffect(trialState.startedAtMillis) {
            localTrialManager.touchClock()
        }
        RamadanQuizNavGraph(
            userAccess = trialState.toSession(),
            onBeforeSettingsGoogleSignIn = {
                openSettingsAfterAuth = true
            },
            onSignOut = {
                forceShowAuth = true
            }
        )
    } else {
        AuthScreen(
            isLoading = isSubmittingRequest,
            isCheckingStatus = isCheckingStatus || (isSyncingDeviceStatus && effectiveDeviceActivation == null),
            errorMessage = authError,
            statusInfoMessage = statusInfoMessage,
            trialState = trialState,
            deviceSignatureKey = deviceSignatureKey,
            localRequestState = localRequestState,
            serverActivation = effectiveDeviceActivation,
            submittedTransitionNonce = submittedTransitionNonce,
            onStartDirectTrial = { role ->
                scope.launch {
                    val started = localTrialManager.startDirectTrial(role)
                    if (started || trialState.isActiveNow(System.currentTimeMillis())) {
                        forceShowAuth = false
                        authError = null
                        statusInfoMessage = null
                    } else {
                        authError = "تم استخدام التجربة المجانية على هذا الجهاز مسبقاً. أرسل طلب التفعيل إلى قاعدة البيانات أدناه."
                    }
                }
            },
            onResumeDirectTrial = {
                forceShowAuth = false
                authError = null
                statusInfoMessage = null
            },
            onSubmitDirectRequest = { draft ->
                if (isSubmittingRequest) return@AuthScreen
                scope.launch {
                    isSubmittingRequest = true
                    authError = null
                    statusInfoMessage = null
                    val result = activationRepository.submitDeviceActivationRequest(
                        displayName = draft.displayName,
                        organizationName = draft.organizationName,
                        note = draft.note,
                        email = draft.email,
                        requestedRole = draft.requestedRole,
                        requestedPlan = draft.requestedPlan
                    )
                    result.fold(
                        onSuccess = { submitResult ->
                            val confirmed = submitResult.activation
                            lastManualSyncMillis = System.currentTimeMillis()
                            manualServerActivation = confirmed
                            deviceSyncRetryNonce++
                            localActivationManager.saveRequest(
                                draft = draft,
                                deviceSignatureKey = deviceSignatureKey
                            )
                            submittedTransitionNonce++
                            when (submitResult.outcome) {
                                SubmitActivationOutcome.SUBMITTED -> {
                                    statusInfoMessage =
                                        "تم حفظ الطلب في قاعدة البيانات السحابية بنجاح، وهو الآن قيد انتظار موافقة المالك."
                                }
                                SubmitActivationOutcome.ALREADY_PENDING -> {
                                    statusInfoMessage =
                                        "لديك طلب تفعيل مسجّل بالفعل في قاعدة البيانات وقيد مراجعة المالك."
                                }
                                SubmitActivationOutcome.ALREADY_APPROVED -> {
                                    forceShowAuth = false
                                    statusInfoMessage = "جهازك مفعّل بالفعل، جارٍ فتح البرنامج..."
                                }
                            }
                        },
                        onFailure = { err ->
                            authError = "تعذر إرسال الطلب إلى قاعدة البيانات: ${activationRepository.describeFirestoreFailure(err)}"
                        }
                    )
                    isSubmittingRequest = false
                }
            },
            onCheckDatabaseStatus = {
                if (isCheckingStatus) return@AuthScreen
                scope.launch {
                    isCheckingStatus = true
                    authError = null
                    statusInfoMessage = null
                    val res = activationRepository.checkDeviceActivationOnServer(deviceSignatureKey)
                    res.fold(
                        onSuccess = { act ->
                            lastManualSyncMillis = System.currentTimeMillis()
                            manualServerActivation = act
                            deviceSyncRetryNonce++
                            val now = System.currentTimeMillis()
                            when {
                                act == null -> {
                                    localActivationManager.clearRequest()
                                    statusInfoMessage =
                                        "لا يوجد طلب مسجل لهذا الجهاز في قاعدة البيانات حتى الآن. يمكنك تعبئة النموذج وإرساله."
                                }
                                act.status == ActivationStatus.PENDING -> {
                                    submittedTransitionNonce++
                                    statusInfoMessage =
                                        "تم الفحص من قاعدة البيانات: طلبك محفوظ بنجاح وما زال قيد مراجعة المالك."
                                }
                                act.status == ActivationStatus.REJECTED -> {
                                    submittedTransitionNonce++
                                    authError =
                                        "تم رفض الطلب السابق من قِبل المالك: ${act.rejectionReason.ifBlank { "يمكنك تعديل البيانات وإعادة الإرسال." }}"
                                }
                                act.status == ActivationStatus.SUSPENDED -> {
                                    submittedTransitionNonce++
                                    authError =
                                        "تم إيقاف هذا الاشتراك مؤقتاً: ${act.rejectionReason.ifBlank { "تواصل مع المالك." }}"
                                }
                                act.status == ActivationStatus.APPROVED -> {
                                    when {
                                        act.approvedRole == AccessRole.NONE -> {
                                            submittedTransitionNonce++
                                            statusInfoMessage = "طلبك قيد المراجعة."
                                        }
                                        act.isExpiredAt(now) -> {
                                            submittedTransitionNonce++
                                            authError = "انتهت مدة اشتراك هذا الجهاز. يمكنك إرسال طلب تجديد أدناه."
                                        }
                                        !act.isAllowedOnDevice(deviceSignatureKey) -> {
                                            submittedTransitionNonce++
                                            authError = "هذا الاشتراك مقيد بجهاز آخر (${act.boundDeviceKey})."
                                        }
                                        else -> {
                                            forceShowAuth = false
                                            statusInfoMessage = "تم التحقق من التفعيل بنجاح!"
                                        }
                                    }
                                }
                            }
                        },
                        onFailure = { err ->
                            authError = activationRepository.describeFirestoreFailure(err)
                        }
                    )
                    isCheckingStatus = false
                }
            },
            onClearLocalRequest = {
                authError = null
                statusInfoMessage = null
                scope.launch {
                    localActivationManager.clearRequest()
                }
            }
        )
    }
}

@Composable
private fun AccessGateContent(
    user: FirebaseUser,
    initialPendingDraft: PendingActivationDraft?,
    onDraftConsumed: () -> Unit,
    openSettingsOnLaunch: Boolean,
    onSettingsOpened: () -> Unit,
    deviceApprovedSession: UserAccessSession?,
    keepInAppOnSettingsSignIn: Boolean,
    trialState: LocalTrialState?,
    useLocalTrialWhilePending: Boolean,
    onStartLocalTrialWhilePending: (AccessRole) -> Unit,
    onResumeLocalTrialWhilePending: () -> Unit,
    onExitLocalTrialToWaiting: () -> Unit,
    onTouchTrialClock: () -> Unit,
    onSignOut: () -> Unit
) {
    val viewModel: AccessGateViewModel = appViewModel(key = "access_gate_${user.uid}") { container ->
        AccessGateViewModel(
            user = user,
            activationRepository = container.activationRepository,
            initialPendingDraft = initialPendingDraft,
            onDraftConsumed = onDraftConsumed
        )
    }

    val gateState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val submissionError by viewModel.submissionError.collectAsStateWithLifecycle()

    val now = System.currentTimeMillis()
    val activeTrialState = trialState?.takeIf { it.isActiveNow(now) }
    val activeLocalTrialDays = activeTrialState?.remainingDaysAt(now)
    val canStartLocalTrial = trialState != null && !trialState.hasUsedTrial

    val state = gateState
    val isPendingTrial = (state is AccessGateUiState.WaitingApproval && useLocalTrialWhilePending && activeTrialState != null && (activeLocalTrialDays ?: 0) > 0) ||
        (keepInAppOnSettingsSignIn && deviceApprovedSession == null && activeTrialState != null && state !is AccessGateUiState.Unlocked && state !is AccessGateUiState.Loading)

    when {
        state is AccessGateUiState.Loading && deviceApprovedSession == null -> {
            LoadingIndicator(modifier = Modifier.fillMaxSize())
        }

        state is AccessGateUiState.Unlocked || deviceApprovedSession != null || isPendingTrial -> {
            val activeSession = when {
                state is AccessGateUiState.Unlocked -> state.session
                deviceApprovedSession != null -> deviceApprovedSession
                else -> activeTrialState!!.toSession()
            }

            if (isPendingTrial) {
                LaunchedEffect(activeTrialState?.startedAtMillis) {
                    onTouchTrialClock()
                }
            }

            val gateContext = LocalContext.current
            LaunchedEffect(
                user.uid,
                state is AccessGateUiState.Unlocked,
                deviceApprovedSession != null,
                activeSession.role
            ) {
                val unlockedReal = state is AccessGateUiState.Unlocked || deviceApprovedSession != null
                if (unlockedReal && activeSession.role.canManageCompetition) {
                    val container = (gateContext.applicationContext as? RamadanQuizApp)?.container
                    container?.cloudBackupRepository?.syncIfAutoBackupDue(user)
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = state is AccessGateUiState.WaitingApproval && isPendingTrial && deviceApprovedSession == null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    PendingActivationTopBanner(
                        remainingTrialDays = activeLocalTrialDays ?: 0,
                        onViewRequestStatus = onExitLocalTrialToWaiting
                    )
                }

                val showBanner = state is AccessGateUiState.WaitingApproval && isPendingTrial && deviceApprovedSession == null
                val graphContainerModifier = if (showBanner) {
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .consumeWindowInsets(WindowInsets.statusBars)
                } else {
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                }

                Box(modifier = graphContainerModifier) {
                    RamadanQuizNavGraph(
                        userAccess = activeSession,
                        openSettingsOnLaunch = openSettingsOnLaunch,
                        onSettingsOpened = onSettingsOpened,
                        onSignOut = onSignOut
                    )
                }
            }
        }

        else -> {
            val waitingRole = (state as? AccessGateUiState.WaitingApproval)
                ?.activation
                ?.requestedRole
                ?: AccessRole.MANAGER
            ActivationScreen(
                state = state,
                userEmail = user.email.orEmpty(),
                deviceSignatureKey = viewModel.currentDeviceInfo.deviceSignatureKey,
                submissionError = submissionError,
                isSubmitting = isSubmitting,
                events = viewModel.events,
                onSubmitRequest = { name, org, note, role, plan ->
                    viewModel.submitActivationRequest(
                        displayName = name,
                        organizationName = org,
                        note = note,
                        requestedRole = role,
                        requestedPlan = plan
                    )
                },
                activeLocalTrialDays = activeLocalTrialDays,
                canStartLocalTrial = canStartLocalTrial,
                onStartLocalTrialWhilePending = { onStartLocalTrialWhilePending(waitingRole) },
                onResumeLocalTrial = onResumeLocalTrialWhilePending,
                onRetry = viewModel::retry,
                onSignOut = onSignOut
            )
        }
    }
}

@Composable
private fun PendingActivationTopBanner(
    remainingTrialDays: Int,
    onViewRequestStatus: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_activation_top_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.HourglassTop,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "طلب التفعيل قيد انتظار موافقة المالك • التجربة المجانية (متبقي $remainingTrialDays يوم)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onViewRequestStatus,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier.testTag("pending_banner_status_button")
            ) {
                Text(
                    text = "حالة الطلب",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
