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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode
import com.example.presentation.navigation.RamadanQuizNavGraph
import com.example.presentation.screens.display.ExternalAudiencePresentation
import com.example.presentation.theme.RamadanQuizTheme
import com.example.updates.ReleaseUpdateMonitor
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
                        RamadanQuizNavGraph()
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
