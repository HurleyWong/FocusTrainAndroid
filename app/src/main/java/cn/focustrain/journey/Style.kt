package cn.focustrain.journey

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * OpenUI-inspired neutral ink-and-canvas design system derived from thesysdev/openui
 * (`IntelligentUITheme` + `@openuidev/react-components` neutral swatches & semantic tints).
 */
@Immutable
data class OpenTokens(
    val canvas: Color,
    val page: Color,
    val ink: Color,
    val onInk: Color,
    val muted: Color,
    val faint: Color,
    val surface: Color,
    val surfaceStrong: Color,
    val border: Color,
    val borderStrong: Color,
    val glass: Color,
    val heroBg: Color,
    val heroBorder: Color,
    val brand: Color,
    val brandSoft: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val purple: Color,
    val purpleSoft: Color,
    val teal: Color,
    val tealSoft: Color,
    val pink: Color,
    val pinkSoft: Color,
)

private val OpenLightTokens =
    OpenTokens(
        canvas = Color(0xFFFDFDFD),       // neutral-25  oklch(0.994 0 89.876)
        page = Color(0xFFF5F5F5),         // neutral-100 oklch(0.97 0 89.876)
        ink = Color(0xFF0D0D0D),          // neutral-1000 oklch(0.097 0 0)
        onInk = Color(0xFFFDFDFD),
        muted = Color(0x990D0D0D),        // ink @ 60%
        faint = Color(0x5C0D0D0D),        // ink @ 36%
        surface = Color(0x0A0D0D0D),      // ink @ 4%  (sunk/surface wash)
        surfaceStrong = Color(0x140D0D0D),// ink @ 8%  (elevated/pressed wash)
        border = Color(0x140D0D0D),       // ink @ 8%  (1dp crisp hairline)
        borderStrong = Color(0x210D0D0D), // ink @ 13% (interactive outline)
        glass = Color(0xE8FDFDFD),        // frosted canvas pill over imagery
        heroBg = Color(0xFF111113),       // OpenUI obsidian editorial surface
        heroBorder = Color(0x24FFFFFF),
        brand = Color(0xFF0285FF),        // chart1 blue
        brandSoft = Color(0x1F0285FF),
        success = Color(0xFF146C3B),      // green-800
        successSoft = Color(0x1F00A67D),  // 12% emerald soft tint
        warning = Color(0xFF9A5B13),      // yellow-800
        warningSoft = Color(0x29F4A340),  // 16% amber soft tint
        danger = Color(0xFFC82829),       // red-700
        dangerSoft = Color(0x1FDC2626),   // 12% danger soft tint
        purple = Color(0xFF6D28D9),       // purple-800
        purpleSoft = Color(0x1F8B5CF6),
        teal = Color(0xFF0E7490),         // chart6 teal
        tealSoft = Color(0x1F4B9CA6),
        pink = Color(0xFFBE185D),         // pink-800
        pinkSoft = Color(0x1FE46D91),
    )

private val OpenDarkTokens =
    OpenTokens(
        canvas = Color(0xFF171719),       // neutral-900 oklch(0.205 0 0)
        page = Color(0xFF0A0A0B),         // neutral-950 oklch(0.145 0 0)
        ink = Color(0xFFFAFAFA),          // neutral-50  oklch(0.985 0 89.876)
        onInk = Color(0xFF0D0D0D),
        muted = Color(0x99FAFAFA),        // ink @ 60%
        faint = Color(0x5CFAFAFA),        // ink @ 36%
        surface = Color(0x0DFAFAFA),      // ink @ 5%
        surfaceStrong = Color(0x1AFAFAFA),// ink @ 10%
        border = Color(0x17FAFAFA),       // ink @ 9%
        borderStrong = Color(0x26FAFAFA), // ink @ 15%
        glass = Color(0xDC171719),
        heroBg = Color(0xFF1A1A1E),
        heroBorder = Color(0x21FAFAFA),
        brand = Color(0xFF4DA3FF),
        brandSoft = Color(0x240285FF),
        success = Color(0xFF4ADE80),      // green-300
        successSoft = Color(0x2200A67D),
        warning = Color(0xFFFACC15),      // yellow-300
        warningSoft = Color(0x26F4A340),
        danger = Color(0xFFF87171),       // red-300
        dangerSoft = Color(0x22EF4444),
        purple = Color(0xFFC084FC),       // purple-300
        purpleSoft = Color(0x228B5CF6),
        teal = Color(0xFF5EEAD4),
        tealSoft = Color(0x224B9CA6),
        pink = Color(0xFFF472B6),
        pinkSoft = Color(0x22E46D91),
    )

val LocalNight = staticCompositionLocalOf { false }
val LocalOpenTokens = staticCompositionLocalOf { OpenLightTokens }

val Open
    @Composable @ReadOnlyComposable get() = LocalOpenTokens.current

// Core OpenUI aliases kept ergonomic across all screens
val Accent
    @Composable @ReadOnlyComposable get() = Open.ink
val Ink
    @Composable @ReadOnlyComposable get() = Open.ink
val OnInk
    @Composable @ReadOnlyComposable get() = Open.onInk
val Paper
    @Composable @ReadOnlyComposable get() = Open.page
val Tile
    @Composable @ReadOnlyComposable get() = Open.canvas
val Muted
    @Composable @ReadOnlyComposable get() = Open.muted
val Faint
    @Composable @ReadOnlyComposable get() = Open.faint
val SoftBlue
    @Composable @ReadOnlyComposable get() = Open.surface
val SurfaceStrong
    @Composable @ReadOnlyComposable get() = Open.surfaceStrong
val AlertRed
    @Composable @ReadOnlyComposable get() = Open.danger
val Rule
    @Composable @ReadOnlyComposable get() = Open.border
val BorderStrong
    @Composable @ReadOnlyComposable get() = Open.borderStrong
val BrandBlue
    @Composable @ReadOnlyComposable get() = Open.brand
val BrandSoft
    @Composable @ReadOnlyComposable get() = Open.brandSoft

// OpenUI optical typography weights (440 / 560 / 640)
val OpenNormal = FontWeight(440)
val OpenMedium = FontWeight(560)
val OpenSemiBold = FontWeight(640)

// OpenUI radii scale (6 / 10 / 12 / 14 / 16 dp)
val RadiusSm = RoundedCornerShape(6.dp)
val RadiusMd = RoundedCornerShape(10.dp)
val RadiusLg = RoundedCornerShape(12.dp)
val RadiusXl = RoundedCornerShape(14.dp)
val RadiusCard = RoundedCornerShape(16.dp)

@Composable
fun Modifier.openCard(
    shape: Shape = RadiusCard,
    soft: Boolean = false,
): Modifier {
    val t = Open
    return if (soft) {
        this.clip(shape).background(t.surface, shape)
    } else {
        this.clip(shape).background(t.canvas, shape).border(1.dp, t.border, shape)
    }
}

private val OpenTypography =
    Typography(
        headlineMedium =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = OpenSemiBold,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                letterSpacing = (-0.5).sp,
                fontFeatureSettings = "tnum",
            ),
        titleLarge =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = OpenSemiBold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.4).sp,
                fontFeatureSettings = "tnum",
            ),
        titleMedium =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = OpenSemiBold,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                letterSpacing = (-0.2).sp,
                fontFeatureSettings = "tnum",
            ),
        bodyLarge =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = OpenNormal,
                fontSize = 15.sp,
                lineHeight = 23.sp,
                letterSpacing = (-0.15).sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = OpenNormal,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                letterSpacing = (-0.14).sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = OpenMedium,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                letterSpacing = (-0.12).sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = OpenMedium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = (-0.1).sp,
            ),
    )

private val DayColors =
    lightColorScheme(
        primary = OpenLightTokens.ink,
        surfaceTint = Color.Transparent,
        onPrimary = OpenLightTokens.onInk,
        primaryContainer = OpenLightTokens.surfaceStrong,
        onPrimaryContainer = OpenLightTokens.ink,
        onSurface = OpenLightTokens.ink,
        surface = OpenLightTokens.page,
        surfaceContainerLowest = OpenLightTokens.canvas,
        surfaceContainerLow = OpenLightTokens.canvas,
        surfaceContainer = OpenLightTokens.canvas,
        surfaceContainerHigh = OpenLightTokens.canvas,
        surfaceContainerHighest = OpenLightTokens.page,
        background = OpenLightTokens.page,
        onBackground = OpenLightTokens.ink,
        onSurfaceVariant = OpenLightTokens.muted,
        outline = OpenLightTokens.borderStrong,
        outlineVariant = OpenLightTokens.border,
        tertiary = OpenLightTokens.danger,
        secondary = OpenLightTokens.brand,
        secondaryContainer = OpenLightTokens.surfaceStrong,
        onSecondaryContainer = OpenLightTokens.ink,
    )

private val NightColors =
    darkColorScheme(
        primary = OpenDarkTokens.ink,
        surfaceTint = Color.Transparent,
        onPrimary = OpenDarkTokens.onInk,
        primaryContainer = OpenDarkTokens.surfaceStrong,
        onPrimaryContainer = OpenDarkTokens.ink,
        onSurface = OpenDarkTokens.ink,
        surface = OpenDarkTokens.page,
        surfaceContainerLowest = OpenDarkTokens.canvas,
        surfaceContainerLow = OpenDarkTokens.canvas,
        surfaceContainer = OpenDarkTokens.canvas,
        surfaceContainerHigh = OpenDarkTokens.canvas,
        surfaceContainerHighest = OpenDarkTokens.page,
        background = OpenDarkTokens.page,
        onBackground = OpenDarkTokens.ink,
        onSurfaceVariant = OpenDarkTokens.muted,
        outline = OpenDarkTokens.borderStrong,
        outlineVariant = OpenDarkTokens.border,
        tertiary = OpenDarkTokens.danger,
        secondary = OpenDarkTokens.brand,
        secondaryContainer = OpenDarkTokens.surfaceStrong,
        onSecondaryContainer = OpenDarkTokens.ink,
    )

@Composable
fun TrainTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val night =
        when (mode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
    CompositionLocalProvider(
        LocalNight provides night,
        LocalOpenTokens provides if (night) OpenDarkTokens else OpenLightTokens,
    ) {
        MaterialTheme(
            colorScheme = if (night) NightColors else DayColors,
            typography = OpenTypography,
            content = content,
        )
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
