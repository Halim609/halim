package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class StudioExtendedColors(
    val successText: Color,
    val successBg: Color,
    val warningText: Color,
    val warningBg: Color,
    val infoText: Color,
    val infoBg: Color,
    val neutralText: Color,
    val neutralBg: Color,
    val dangerText: Color,
    val dangerBg: Color,
    val border: Color,
    val isDark: Boolean
)

val LocalStudioColors = staticCompositionLocalOf {
    StudioExtendedColors(
        successText = StatusSuccessText,
        successBg = StatusSuccessBg,
        warningText = StatusWarningText,
        warningBg = StatusWarningBg,
        infoText = StatusInfoText,
        infoBg = StatusInfoBg,
        neutralText = StatusNeutralText,
        neutralBg = StatusNeutralBg,
        dangerText = StatusDangerText,
        dangerBg = StatusDangerBg,
        border = StudioBorder,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = StudioCopper,
    onPrimary = Color.White,
    primaryContainer = StudioCopperContainer,
    onPrimaryContainer = StudioInk,
    secondary = StudioInk,
    onSecondary = Color.White,
    secondaryContainer = StudioSurfaceVariant,
    onSecondaryContainer = StudioInk,
    tertiary = StudioCopperPressed,
    onTertiary = Color.White,
    background = StudioBackground,
    onBackground = StudioInk,
    surface = StudioSurface,
    onSurface = StudioInk,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = StudioMuted,
    outline = StudioBorder,
    outlineVariant = StudioBorder,
    error = StatusDangerText,
    onError = Color.White,
    errorContainer = StatusDangerBg,
    onErrorContainer = StatusDangerText
)

private val DarkColorScheme = darkColorScheme(
    primary = StudioCopperLight,
    onPrimary = StudioInk,
    primaryContainer = StudioCopperContainerDark,
    onPrimaryContainer = StudioDarkOnSurface,
    secondary = StudioDarkOnSurface,
    onSecondary = StudioInk,
    secondaryContainer = StudioDarkSurfaceVariant,
    onSecondaryContainer = StudioDarkOnSurface,
    tertiary = StudioCopper,
    onTertiary = Color.White,
    background = StudioDarkBackground,
    onBackground = StudioDarkOnSurface,
    surface = StudioDarkSurface,
    onSurface = StudioDarkOnSurface,
    surfaceVariant = StudioDarkSurfaceVariant,
    onSurfaceVariant = StudioDarkMuted,
    outline = StudioDarkBorder,
    outlineVariant = StudioDarkBorder,
    error = Color(0xFFF87171),
    onError = StudioInk,
    errorContainer = StatusDangerBgDark,
    onErrorContainer = Color(0xFFFCA5A5)
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun StyleStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        StudioExtendedColors(
            successText = Color(0xFF4ADE80),
            successBg = StatusSuccessBgDark,
            warningText = Color(0xFFFBBF24),
            warningBg = StatusWarningBgDark,
            infoText = Color(0xFF60A5FA),
            infoBg = StatusInfoBgDark,
            neutralText = Color(0xFFD1D5DB),
            neutralBg = StatusNeutralBgDark,
            dangerText = Color(0xFFF87171),
            dangerBg = StatusDangerBgDark,
            border = StudioDarkBorder,
            isDark = true
        )
    } else {
        StudioExtendedColors(
            successText = StatusSuccessText,
            successBg = StatusSuccessBg,
            warningText = StatusWarningText,
            warningBg = StatusWarningBg,
            infoText = StatusInfoText,
            infoBg = StatusInfoBg,
            neutralText = StatusNeutralText,
            neutralBg = StatusNeutralBg,
            dangerText = StatusDangerText,
            dangerBg = StatusDangerBg,
            border = StudioBorder,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalStudioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StudioTypography,
            shapes = StudioShapes,
            content = content
        )
    }
}
