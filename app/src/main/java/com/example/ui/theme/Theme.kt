package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class LuxuryColors(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val cardBgTop: Color,
    val cardBgBottom: Color,
    val cardBorder: Color,
    val cardBorderStrong: Color,
    val goldAccent: Color,
    val goldMuted: Color,
    val primaryHeading: Color,
    val secondaryText: Color,
    val searchBg: Color,
    val navBarBg: Color,
    val navBarBorder: Color,
    val divider: Color,
    val proPillBg: Color,
    val proPillText: Color,
    val activeNavText: Color,
    val inactiveNavTint: Color,
    val ambientGlow: Color
)

val DarkLuxuryColors = LuxuryColors(
    isDark = true,
    bgTop = Color(0xFF1A0208),
    bgMid = Color(0xFF2D0510),
    bgBottom = Color(0xFF1E030A),
    cardBgTop = Color(0xFF560D21),
    cardBgBottom = Color(0xFF330613),
    cardBorder = Color(0xFFD9A441).copy(alpha = 0.50f),
    cardBorderStrong = Color(0xFFF6C65B).copy(alpha = 0.85f),
    goldAccent = GoldLight,
    goldMuted = GoldMetallic,
    primaryHeading = CreamText,
    secondaryText = SoftCreamText,
    searchBg = Color(0xFF3A0716).copy(alpha = 0.86f),
    navBarBg = Color(0xFF2A040E).copy(alpha = 0.96f),
    navBarBorder = Color(0xFFD9A441).copy(alpha = 0.45f),
    divider = Color(0xFFD9A441).copy(alpha = 0.28f),
    proPillBg = GoldLight,
    proPillText = Color(0xFF3B0513),
    activeNavText = GoldBright,
    inactiveNavTint = CreamText.copy(alpha = 0.82f),
    ambientGlow = Color(0xFFA3183A).copy(alpha = 0.30f)
)

val LightLuxuryColors = LuxuryColors(
    isDark = false,
    bgTop = Color(0xFFFFF8F2),
    bgMid = Color(0xFFFCEEE4),
    bgBottom = Color(0xFFF9E5DA),
    cardBgTop = Color(0xFFFFFFFF),
    cardBgBottom = Color(0xFFFFFBF8),
    cardBorder = Color(0xFFDDA236).copy(alpha = 0.30f),
    cardBorderStrong = Color(0xFF8C142B).copy(alpha = 0.35f),
    goldAccent = Color(0xFFB87812),
    goldMuted = GoldDeep,
    primaryHeading = Color(0xFF3B0512),
    secondaryText = Color(0xFF6B3E47),
    searchBg = Color(0xFFFFFFFF),
    navBarBg = Color(0xFFFFFAF6).copy(alpha = 0.97f),
    navBarBorder = Color(0xFFDDA236).copy(alpha = 0.35f),
    divider = Color(0xFF8C142B).copy(alpha = 0.14f),
    proPillBg = Color(0xFF9C4B0C),
    proPillText = Color(0xFFFFFFFF),
    activeNavText = GoldBright,
    inactiveNavTint = Color(0xFF4A0A19),
    ambientGlow = Color(0xFFE6B44A).copy(alpha = 0.16f)
)

val LocalLuxuryColors = staticCompositionLocalOf { DarkLuxuryColors }

private val DarkColorScheme = darkColorScheme(
    primary = GoldLight,
    onPrimary = Color(0xFF380412),
    primaryContainer = BurgundyRich,
    onPrimaryContainer = GoldBright,
    secondary = BurgundyCrimson,
    onSecondary = CreamText,
    secondaryContainer = BurgundyWine,
    onSecondaryContainer = CreamText,
    tertiary = GoldMetallic,
    onTertiary = BurgundyAbyss,
    background = BurgundyAbyss,
    onBackground = CreamText,
    surface = BurgundyDark,
    onSurface = CreamText,
    surfaceVariant = BurgundyWine,
    onSurfaceVariant = SoftCreamText,
    outline = Color(0xFF8E5F29),
    outlineVariant = Color(0xFF5A1A29),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0000)
)

private val LightColorScheme = lightColorScheme(
    primary = BurgundyRich,
    onPrimary = PureWhite,
    primaryContainer = Color(0xFFFDE3E0),
    onPrimaryContainer = BurgundyDark,
    secondary = GoldDeep,
    onSecondary = PureWhite,
    secondaryContainer = BlushSoft,
    onSecondaryContainer = WarmCharcoal,
    tertiary = BurgundyCrimson,
    onTertiary = PureWhite,
    background = IvoryBg,
    onBackground = WarmCharcoal,
    surface = PureWhite,
    onSurface = WarmCharcoal,
    surfaceVariant = IvoryWarm,
    onSurfaceVariant = MutedWine,
    outline = Color(0xFFD1B3A4),
    outlineVariant = Color(0xFFEEDCD2),
    error = Color(0xFFB91C1C),
    onError = PureWhite
)

private val LuxuryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MsPdfToolboxTheme(
    themeMode: String = "dark", // "dark", "light", "system"
    languageCode: String = "en",
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val luxuryColors = if (useDark) DarkLuxuryColors else LightLuxuryColors
    val typography = buildAppTypography(appFontFamilyForLanguage(languageCode))

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalLuxuryColors provides luxuryColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = LuxuryShapes,
            content = content
        )
    }
}
