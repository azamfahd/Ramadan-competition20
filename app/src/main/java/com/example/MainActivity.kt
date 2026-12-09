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
import com.example.data.preferences.LocalTrialState
import com.example.di.appViewModel
import com.example.domain.model.AppSettings
import com.example.domain.model.PendingActivationDraft
import com.example.domain.model.ThemeMode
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

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    val trialStateOrNull by localTrialManager.trialStateFlow
        .collectAsStateWithLifecycle(initialValue = null)

    var isAuthLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var pendingDraft by remember { mutableStateOf<PendingActivationDraft?>(null) }
    var forceShowAuth by rememberSaveable { mutableStateOf(false) }
    var openSettingsAfterAuth by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            GoogleAuthHelper.attemptAutoSignIn(
                context = context,
                onLoading = { isAuthLoading = it },
                onError = { authError = it }
            )
        }
    }

    val signedInUser = currentUser
    val trialState = trialStateOrNull

    if (signedInUser != null) {
        var useLocalTrialWhilePending by rememberSaveable(signedInUser.uid) {
            mutableStateOf(false)
        }
        LaunchedEffect(pendingDraft) {
            if (pendingDraft != null) {
                useLocalTrialWhilePending = false
            }
        }
        key(signedInUser.uid) {
            AccessGateContent(
                user = signedInUser,
                initialPendingDraft = pendingDraft,
                onDraftConsumed = { pendingDraft = null },
                openSettingsOnLaunch = openSettingsAfterAuth,
                onSettingsOpened = { openSettingsAfterAuth = false },
                trialState = trialState,
                useLocalTrialWhilePending = useLocalTrialWhilePending,
                onStartLocalTrialWhilePending = { role ->
                    scope.launch {
                        val started = localTrialManager.startDirectTrial(role)
                        val nowMillis = System.currentTimeMillis()
                        if (started || (trialState?.isActiveNow(nowMillis) == true)) {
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
    } else if (!forceShowAuth && trialState.isActiveNow(System.currentTimeMillis())) {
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
            isLoading = isAuthLoading,
            errorMessage = authError,
            trialState = trialState,
            deviceSignatureKey = appContainer.deviceSignatureInfo.deviceSignatureKey,
            onStartDirectTrial = { role ->
                scope.launch {
                    val started = localTrialManager.startDirectTrial(role)
                    if (started) {
                        forceShowAuth = false
                        authError = null
                    } else if (trialState.isActiveNow(System.currentTimeMillis())) {
                        forceShowAuth = false
                        authError = null
                    } else {
                        authError = "تم استخدام التجربة المجانية على هذا الجهاز مسبقاً. أرسل طلب التفعيل ثم تابع عبر جوجل."
                    }
                }
            },
            onResumeDirectTrial = {
                forceShowAuth = false
                authError = null
            },
            onContinueWithRequest = { draft ->
                pendingDraft = draft
                openSettingsAfterAuth = false
                scope.launch {
                    GoogleAuthHelper.onGoogleSignInClicked(
                        context = context,
                        onLoading = { isAuthLoading = it },
                        onError = { authError = it }
                    )
                }
            },
            onDirectGoogleSignInClick = {
                pendingDraft = null
                openSettingsAfterAuth = false
                scope.launch {
                    GoogleAuthHelper.onGoogleSignInClicked(
                        context = context,
                        onLoading = { isAuthLoading = it },
                        onError = { authError = it }
                    )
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
    trialState: LocalTrialState?,
    useLocalTrialWhilePending: Boolean,
    onStartLocalTrialWhilePending: (com.example.domain.model.AccessRole) -> Unit,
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
    val isPendingTrial = state is AccessGateUiState.WaitingApproval &&
        useLocalTrialWhilePending &&
        activeTrialState != null &&
        activeLocalTrialDays != null &&
        activeLocalTrialDays > 0

    when {
        state is AccessGateUiState.Loading -> {
            LoadingIndicator(modifier = Modifier.fillMaxSize())
        }

        state is AccessGateUiState.Unlocked || isPendingTrial -> {
            val activeSession = if (state is AccessGateUiState.Unlocked) {
                state.session
            } else {
                activeTrialState!!.toSession()
            }

            if (isPendingTrial) {
                LaunchedEffect(activeTrialState?.startedAtMillis) {
                    onTouchTrialClock()
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = isPendingTrial,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    PendingActivationTopBanner(
                        remainingTrialDays = activeLocalTrialDays ?: 0,
                        onViewRequestStatus = onExitLocalTrialToWaiting
                    )
                }

                val graphContainerModifier = if (isPendingTrial) {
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
                ?: com.example.domain.model.AccessRole.MANAGER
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
