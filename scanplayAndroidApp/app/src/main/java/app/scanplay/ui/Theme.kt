package app.scanplay.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.scanplay.data.ThemeMode

private val Light = lightColorScheme(
    primary = Color(0xFF2F6FED), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE7FF), onPrimaryContainer = Color(0xFF0B1F52),
    secondaryContainer = Color(0xFFE4E9F5), onSecondaryContainer = Color(0xFF1B2438),
    background = Color(0xFFECECE7), onBackground = Color(0xFF1B1D21),
    //background = Color(0xFFFF4D4D), onBackground = Color(0xFF1B1D21),
    surface = Color.White, onSurface = Color(0xFF1B1D21),
    surfaceVariant = Color(0xFFEBEBE6), onSurfaceVariant = Color(0xFF6A6E76),
    outline = Color(0xFFD6D6CF), error = Color(0xFFD33F49),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF7FA6FF), onPrimary = Color(0xFF0B1020),
    primaryContainer = Color(0xFF23345E), onPrimaryContainer = Color(0xFFDDE7FF),
    secondaryContainer = Color(0xFF2A3040), onSecondaryContainer = Color(0xFFE7E9EE),
    background = Color(0xFF0F1115), onBackground = Color(0xFFE7E9EE),
    surface = Color(0xFF171A20), onSurface = Color(0xFFE7E9EE),
    surfaceVariant = Color(0xFF20242B), onSurfaceVariant = Color(0xFF9096A1),
    outline = Color(0xFF2C3038), error = Color(0xFFFF8A8F),
)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun ScanPlayTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = mode.isDark()
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let {
            WindowCompat.getInsetsController(it, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}