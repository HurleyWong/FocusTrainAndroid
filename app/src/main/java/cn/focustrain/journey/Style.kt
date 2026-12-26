package cn.focustrain.journey

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color

val Accent
    @Composable get() = MaterialTheme.colorScheme.primary
val Ink
    @Composable get() = MaterialTheme.colorScheme.onSurface
val Paper
    @Composable get() = MaterialTheme.colorScheme.surface
val Tile
    @Composable get() = MaterialTheme.colorScheme.surfaceContainerLowest
val Muted
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val SoftBlue
    @Composable get() = MaterialTheme.colorScheme.primaryContainer
val AlertRed
    @Composable get() = MaterialTheme.colorScheme.tertiary
val Rule
    @Composable get() = MaterialTheme.colorScheme.outlineVariant
val LocalNight = staticCompositionLocalOf { false }

private val DayColors =
    lightColorScheme(
        primary = Color(0xFF147DC1),
        surfaceTint = Color.Transparent,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDCEFFF),
        onPrimaryContainer = Color(0xFF145C98),
        onSurface = Color(0xFF192735),
        surface = Color(0xFFEFF2F5),
        surfaceContainerLowest = Color.White,
        background = Color(0xFFEFF2F5),
        onBackground = Color(0xFF192735),
        onSurfaceVariant = Color(0xFF617181),
        outlineVariant = Color(0xFFD9E0E7),
        tertiary = Color(0xFFD74750),
        surfaceContainerHigh = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDCEFFF),
        onSecondaryContainer = Color(0xFF1A628F),
    )
private val NightColors =
    darkColorScheme(
        primary = Color(0xFF65BBFA),
        surfaceTint = Color.Transparent,
        onPrimary = Color(0xFF07263D),
        primaryContainer = Color(0xFF234666),
        onPrimaryContainer = Color(0xFFB6E2FF),
        onSurface = Color(0xFFF3F7FB),
        surface = Color(0xFF111C27),
        surfaceContainerLowest = Color(0xFF1D2C3B),
        background = Color(0xFF111C27),
        onBackground = Color(0xFFF3F7FB),
        onSurfaceVariant = Color(0xFF97AABB),
        outlineVariant = Color(0xFF324354),
        tertiary = Color(0xFFFF868C),
        surfaceContainerHigh = Color(0xFF203448),
        secondaryContainer = Color(0xFF284966),
        onSecondaryContainer = Color(0xFFC5E4FA),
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
