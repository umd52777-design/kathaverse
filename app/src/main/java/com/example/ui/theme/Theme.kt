package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = CandleAmber,
    onPrimary = CandleAmberOn,
    primaryContainer = CandleAmberContainer,
    onPrimaryContainer = CandleAmberOnContainer,
    secondary = MysticRose,
    onSecondary = MysticRoseOn,
    secondaryContainer = MysticRoseContainer,
    onSecondaryContainer = MysticRoseOnContainer,
    tertiary = TwilightTeal,
    onTertiary = TwilightTealOn,
    tertiaryContainer = TwilightTealContainer,
    onTertiaryContainer = TwilightTealOnContainer,
    background = ObsidianBackground,
    onBackground = IvoryText,
    surface = VelvetSurface,
    onSurface = IvoryText,
    surfaceVariant = VelvetSurfaceHigh,
    onSurfaceVariant = LavenderMuted,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = VelvetSurfaceLow,
    surfaceContainer = VelvetSurface,
    surfaceContainerHigh = VelvetSurfaceHigh,
    surfaceContainerHighest = VelvetSurfaceHighest,
    outline = VelvetOutline,
    outlineVariant = VelvetOutlineVariant,
    error = VelvetError,
    onError = VelvetErrorOn,
    errorContainer = VelvetErrorContainer,
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColorScheme = lightColorScheme(
    primary = DeepAmber,
    onPrimary = DeepAmberOn,
    primaryContainer = DeepAmberContainer,
    onPrimaryContainer = DeepAmberOnContainer,
    secondary = BerryRose,
    onSecondary = BerryRoseOn,
    secondaryContainer = BerryRoseContainer,
    onSecondaryContainer = BerryRoseOnContainer,
    tertiary = SlateTeal,
    onTertiary = SlateTealOn,
    tertiaryContainer = SlateTealContainer,
    onTertiaryContainer = SlateTealOnContainer,
    background = ParchmentBackground,
    onBackground = EspressoInk,
    surface = ParchmentSurface,
    onSurface = EspressoInk,
    surfaceVariant = ParchmentSurfaceHigh,
    onSurfaceVariant = WarmTaupe,
    surfaceContainerLowest = ParchmentSurface,
    surfaceContainerLow = ParchmentSurfaceLow,
    surfaceContainer = ParchmentSurfaceLow,
    surfaceContainerHigh = ParchmentSurfaceHigh,
    surfaceContainerHighest = ParchmentSurfaceHighest,
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutlineVariant,
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF410002),
)

val KathaVerseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Immutable
data class RoleplayPalette(
    val isDark: Boolean,
    val narrationColor: Color,
    val directorBg: Color,
    val directorText: Color,
    val userBubbleBg: Color,
    val userBubbleText: Color,
    val aiBubbleBg: Color,
    val aiBubbleText: Color,
)

private val DarkRoleplayPalette = RoleplayPalette(
    isDark = true,
    narrationColor = Color(0xFFE7B67F),
    directorBg = DirectorGoldDark,
    directorText = DirectorGoldTextDark,
    userBubbleBg = Color(0xFF4B320B),
    userBubbleText = Color(0xFFFFECD2),
    aiBubbleBg = VelvetSurfaceHigh,
    aiBubbleText = IvoryText,
)

private val LightRoleplayPalette = RoleplayPalette(
    isDark = false,
    narrationColor = Color(0xFF8A5300),
    directorBg = DirectorGoldLight,
    directorText = DirectorGoldTextLight,
    userBubbleBg = Color(0xFF8A5300),
    userBubbleText = Color.White,
    aiBubbleBg = Color(0xFFF3EDE4),
    aiBubbleText = EspressoInk,
)

val LocalRoleplayPalette = staticCompositionLocalOf { DarkRoleplayPalette }

@Composable
fun KathaVerseTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (useDark) DarkColorScheme else LightColorScheme
    val roleplay = if (useDark) DarkRoleplayPalette else LightRoleplayPalette

    CompositionLocalProvider(LocalRoleplayPalette provides roleplay) {
        MaterialTheme(
            colorScheme = colors,
            typography = KathaVerseTypography,
            shapes = KathaVerseShapes,
            content = content,
        )
    }
}
