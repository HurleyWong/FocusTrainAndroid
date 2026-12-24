package cn.focustrain.journey

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color

val Pine
    @Composable get() = MaterialTheme.colorScheme.primary
val Ink
    @Composable get() = MaterialTheme.colorScheme.onSurface
val Paper
    @Composable get() = MaterialTheme.colorScheme.surface
val Tile
    @Composable get() = MaterialTheme.colorScheme.surfaceContainerLowest
val Muted
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Mint
    @Composable get() = MaterialTheme.colorScheme.primaryContainer
val Rust
    @Composable get() = MaterialTheme.colorScheme.tertiary
val Rule
    @Composable get() = MaterialTheme.colorScheme.outlineVariant
val LocalNight = staticCompositionLocalOf { false }

private val DayColors =
    lightColorScheme(
        primary = Color(0xFF096855),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDBF0E6),
        onPrimaryContainer = Color(0xFF0D5246),
        onSurface = Color(0xFF163E36),
        surface = Color(0xFFF6F7F1),
        surfaceContainerLowest = Color.White,
        background = Color(0xFFF6F7F1),
        onBackground = Color(0xFF163E36),
        onSurfaceVariant = Color(0xFF597169),
        outlineVariant = Color(0xFFDCE5DD),
        tertiary = Color(0xFFAF4C26),
        surfaceContainerHigh = Color(0xFFF8FAF5),
        secondaryContainer = Color(0xFFDBF0E6),
        onSecondaryContainer = Color(0xFF115746),
    )
private val NightColors =
    darkColorScheme(
        primary = Color(0xFF8CE1C1),
        onPrimary = Color(0xFF073C31),
        primaryContainer = Color(0xFF204C42),
        onPrimaryContainer = Color(0xFFB1F7DC),
        onSurface = Color(0xFFE7F6EC),
        surface = Color(0xFF0E1D1D),
        surfaceContainerLowest = Color(0xFF192F2D),
        background = Color(0xFF0E1D1D),
        onBackground = Color(0xFFE7F6EC),
        onSurfaceVariant = Color(0xFFA3BDB6),
        outlineVariant = Color(0xFF324944),
        tertiary = Color(0xFFFFAE83),
        surfaceContainerHigh = Color(0xFF1F3835),
        secondaryContainer = Color(0xFF25564A),
        onSecondaryContainer = Color(0xFFAAEBD0),
    )

@Composable
fun TrainTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val night =
        when (mode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
    CompositionLocalProvider(LocalNight provides night) {
        MaterialTheme(colorScheme = if (night) NightColors else DayColors, content = content)
    }
}

@Composable
fun SystemBars(night: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(night, activity) {
        val style = if (night) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
