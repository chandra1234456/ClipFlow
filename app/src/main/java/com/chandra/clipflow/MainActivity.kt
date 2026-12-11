package com.chandra.clipflow

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chandra.clipflow.core.AppLocale
import com.chandra.clipflow.core.ThemeMode
import com.chandra.clipflow.ui.AppViewModel
import com.chandra.clipflow.ui.ClipFlowRoot
import com.chandra.clipflow.ui.VmFactory
import com.chandra.clipflow.ui.theme.ClipFlowTheme

class MainActivity : ComponentActivity() {
    /** Applies the in-app language (see [AppLocale]). */
    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(AppLocale.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ClipFlowApp).container
        setContent {
            val factory = VmFactory(container)
            val vm: AppViewModel = viewModel(factory = factory)
            val config by vm.config.collectAsStateWithLifecycle()

            // Status/nav bar icon colors must follow the app's chosen theme, not just the system's,
            // otherwise "Dark" on a light phone gives dark icons on a dark background.
            val dark = when (config.theme) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }

            ClipFlowTheme(config.theme, config.font) { ClipFlowRoot(factory, vm) }
        }
    }
}
