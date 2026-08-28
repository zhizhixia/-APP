package cn.xzh.thermalassistant

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class FieldColors(
    val navy: Color,
    val canvas: Color,
    val container: Color,
    val raised: Color,
    val border: Color,
    val text: Color,
    val textSecondary: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val highContrast: Boolean,
)

@Immutable
data class FieldSpacing(
    val xSmall: Dp = 4.dp,
    val small: Dp = 8.dp,
    val medium: Dp = 12.dp,
    val large: Dp = 16.dp,
    val xLarge: Dp = 20.dp,
    val xxLarge: Dp = 24.dp,
)

val LocalFieldColors = staticCompositionLocalOf { lightFieldColors(false) }
val LocalFieldSpacing = staticCompositionLocalOf { FieldSpacing() }

object ThermalTheme {
    val colors: FieldColors @Composable get() = LocalFieldColors.current
    val spacing: FieldSpacing @Composable get() = LocalFieldSpacing.current
}

private fun lightFieldColors(highContrast: Boolean) = FieldColors(
    navy = Color(if (highContrast) 0xFF001E2B else 0xFF12344A),
    canvas = Color(if (highContrast) 0xFFFFFFFF else 0xFFF7FAFC),
    container = Color(if (highContrast) 0xFFF0F5F7 else 0xFFEAF1F5),
    raised = Color.White,
    border = Color(if (highContrast) 0xFF30444E else 0xFF9BAFB9),
    text = Color(if (highContrast) 0xFF000000 else 0xFF102A38),
    textSecondary = Color(if (highContrast) 0xFF30444E else 0xFF435E6B),
    success = Color(if (highContrast) 0xFF004E22 else 0xFF1C6937),
    successContainer = Color(0xFFD7F8DE),
    warning = Color(if (highContrast) 0xFF5C3500 else 0xFF7C4A00),
    warningContainer = Color(0xFFFFE0AE),
    error = Color(if (highContrast) 0xFF8C0009 else 0xFFB3261E),
    errorContainer = Color(0xFFFFDAD6),
    info = Color(if (highContrast) 0xFF003F57 else 0xFF005F82),
    infoContainer = Color(0xFFC3E8FF),
    highContrast = highContrast,
)

private fun darkFieldColors(highContrast: Boolean) = FieldColors(
    navy = Color(if (highContrast) 0xFF000000 else 0xFF071F2B),
    canvas = Color(if (highContrast) 0xFF000000 else 0xFF0D171D),
    container = Color(if (highContrast) 0xFF101B20 else 0xFF14252E),
    raised = Color(if (highContrast) 0xFF101B20 else 0xFF1C303A),
    border = Color(if (highContrast) 0xFFD2E4EC else 0xFF78909B),
    text = Color.White,
    textSecondary = Color(if (highContrast) 0xFFD2E4EC else 0xFFB5C9D2),
    success = Color(if (highContrast) 0xFFADFFBD else 0xFF8DDB9E),
    successContainer = Color(0xFF103A22),
    warning = Color(if (highContrast) 0xFFFFD79A else 0xFFFFB951),
    warningContainer = Color(0xFF3B2A0A),
    error = Color(if (highContrast) 0xFFFFDAD6 else 0xFFFFB4AB),
    errorContainer = Color(0xFF4B1615),
    info = Color(if (highContrast) 0xFFB8EAFF else 0xFF74D1FF),
    infoContainer = Color(0xFF003A50),
    highContrast = highContrast,
)

@Composable
fun ThermalTheme(dark: Boolean, highContrast: Boolean, content: @Composable () -> Unit) {
    val field = if (dark) darkFieldColors(highContrast) else lightFieldColors(highContrast)
    val scheme = if (dark) darkColorScheme(
        primary = if (highContrast) Color(0xFF9CDEFF) else Color(0xFF74D1FF),
        onPrimary = Color(0xFF002F40),
        background = field.canvas,
        onBackground = field.text,
        surface = field.raised,
        onSurface = field.text,
        surfaceVariant = field.container,
        onSurfaceVariant = field.textSecondary,
        outline = field.border,
        error = field.error,
        errorContainer = field.errorContainer,
    ) else lightColorScheme(
        primary = Color(if (highContrast) 0xFF004A67 else 0xFF00658A),
        onPrimary = Color.White,
        background = field.canvas,
        onBackground = field.text,
        surface = field.raised,
        onSurface = field.text,
        surfaceVariant = field.container,
        onSurfaceVariant = field.textSecondary,
        outline = field.border,
        error = field.error,
        errorContainer = field.errorContainer,
    )
    androidx.compose.runtime.CompositionLocalProvider(
        LocalFieldColors provides field,
        LocalFieldSpacing provides FieldSpacing(),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
