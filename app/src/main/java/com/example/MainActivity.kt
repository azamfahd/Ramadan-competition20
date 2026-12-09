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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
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
        val now = System.currentTimeMillis()
        val activeLocalDays = trialState?.takeIf { it.isActiveNow(now) }?.remainingDaysAt(now)
        key(signedInUser.uid) {
            AccessGateContent(
                user = signedInUser,
                initialPendingDraft = pendingDraft,
                onDraftConsumed = { pendingDraft = null },
                openSettingsOnLaunch = openSettingsAfterAuth,
                onSettingsOpened = { openSettingsAfterAuth = false },
                activeLocalTrialDays = activeLocalDays,
                onResumeLocalTrial = {
                    pendingDraft = null
                    forceShowAuth = false
                    openSettingsAfterAuth = false
                    scope.launch {
                        GoogleAuthHelper.signOut(context)
                    }
                },
                onSignOut = {
                    pendingDraft = null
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
    activeLocalTrialDays: Int?,
    onResumeLocalTrial: () -> Unit,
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

    when (val state = gateState) {
        is AccessGateUiState.Loading -> {
            LoadingIndicator(modifier = Modifier.fillMaxSize())
        }

        is AccessGateUiState.Unlocked -> {
            RamadanQuizNavGraph(
                userAccess = state.session,
                openSettingsOnLaunch = openSettingsOnLaunch,
                onSettingsOpened = onSettingsOpened,
                onSignOut = onSignOut
            )
        }

        else -> {
            ActivationScreen(
                state = state,
                userEmail = user.email.orEmpty(),
                deviceSignatureKey = viewModel.currentDeviceInfo.deviceSignatureKey,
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
                onActivateTrial = { name, org, note, role ->
                    viewModel.activateThreeDayTrial(
                        displayName = name,
                        organizationName = org,
                        note = note,
                        requestedRole = role
                    )
                },
                activeLocalTrialDays = activeLocalTrialDays,
                onResumeLocalTrial = onResumeLocalTrial,
                onRetry = viewModel::retry,
                onSignOut = onSignOut
            )
        }
    }
}
