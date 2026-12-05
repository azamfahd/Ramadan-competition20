package com.example.presentation.screens.display

import android.app.Presentation
import android.content.Context
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.presentation.theme.RamadanQuizTheme

class ExternalAudiencePresentation(
    private val hostActivity: ComponentActivity,
    display: Display,
    private val stateHolder: AudienceDisplayStateHolder
) : Presentation(hostActivity as Context, display) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(hostActivity)
            setViewTreeSavedStateRegistryOwner(hostActivity)
            setContent {
                val snapshot by stateHolder.snapshot.collectAsStateWithLifecycle()
                RamadanQuizTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        AudienceDisplayContent(snapshot = snapshot)
                    }
                }
            }
        }
        window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(hostActivity)
            decor.setViewTreeSavedStateRegistryOwner(hostActivity)
        }
        setContentView(composeView)
    }
}
