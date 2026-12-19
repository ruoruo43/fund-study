package app.lumos.fund

import android.content.ComponentCallbacks2
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection

class MainActivity : ComponentActivity() {
    private val model: StudyModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        val vm = model
        setContent {
            val systemDark = isSystemInDarkTheme()
            val dark = when (vm.themeMode) { 1 -> false; 2 -> true; else -> systemDark }
            val density = LocalDensity.current
            val direction = LocalLayoutDirection.current
            val taps = WindowInsets.tappableElement
            val buttons = taps.getBottom(density) > 0 || taps.getLeft(density, direction) > 0 ||
                taps.getRight(density, direction) > 0
            // Some launchers tint their three-button icons by the device theme even when
            // the app overrides it. Pair the button area with that theme; gestures follow the page.
            val navDark = if (buttons) systemDark else dark
            DisposableEffect(dark, navDark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(0, 0) { dark },
                    navigationBarStyle = SystemBarStyle.auto(0, 0) { navDark }
                )
                if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
                onDispose { }
            }
            ReportDrawnWhen { !vm.loading && !vm.fonts.busy }
            StudyTheme(dark, vm.fonts.pack, vm.spacing) { App(vm, navDark) }
        }
    }

    override fun onResume() {
        super.onResume()
        model.refreshDate()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) model.releaseImages()
    }
}
