package cn.xzh.thermalassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ThermalAssistantApp() }
    }
}

@Composable
fun ThermalAssistantApp(model: MainViewModel = viewModel()) {
    val settings by model.settings.collectAsState()
    val dark = when (settings.theme) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides androidx.compose.ui.unit.Density(
            density = density.density,
            fontScale = if (settings.largeText) 1.25f else density.fontScale,
        ),
        LocalDisplayDecimals provides settings.decimals,
    ) {
        ThermalTheme(dark = dark, highContrast = settings.highContrast) {
            Surface(modifier = Modifier.fillMaxSize()) { AppNavigation(model) }
        }
    }
}
