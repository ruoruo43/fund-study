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
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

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
            val view = LocalView.current
            // The app can explicitly override the device theme.
            SideEffect {
                val bars = WindowCompat.getInsetsController(window, view)
                if (bars.isAppearanceLightStatusBars == dark) bars.isAppearanceLightStatusBars = !dark
                if (bars.isAppearanceLightNavigationBars == dark) bars.isAppearanceLightNavigationBars = !dark
            }
            ReportDrawnWhen { !vm.loading && !vm.fonts.busy }
            StudyTheme(dark, vm.fonts.pack, vm.spacing) { App(vm) }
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
