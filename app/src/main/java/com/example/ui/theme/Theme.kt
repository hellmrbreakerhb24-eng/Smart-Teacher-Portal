package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private fun paletteToColorScheme(palette: GlassPalette) = if (palette.isDark) {
    darkColorScheme(
        primary = palette.accent,
        onPrimary = Color.White,
        primaryContainer = palette.accentLight,
        onPrimaryContainer = palette.textPrimary,
        secondary = PurpleGradientEnd,
        onSecondary = Color.White,
        secondaryContainer = palette.surfaceElevated,
        onSecondaryContainer = palette.textPrimary,
        tertiary = AmberSolid,
        onTertiary = Color.White,
        background = palette.bgBase,
        onBackground = palette.textPrimary,
        surface = palette.glassBg,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.inputBg,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.glassBorder,
        error = RoseSolid,
        onError = Color.White,
        errorContainer = RoseDarkBg,
        onErrorContainer = Color(0xFFFDA4AF)
    )
} else {
    lightColorScheme(
        primary = palette.accent,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE0E7FF),
        onPrimaryContainer = Color(0xFF312E81),
        secondary = PurpleGradientEnd,
        onSecondary = Color.White,
        secondaryContainer = palette.surfaceElevated,
        onSecondaryContainer = palette.textPrimary,
        tertiary = AmberSolid,
        onTertiary = Color.White,
        background = palette.bgBase,
        onBackground = palette.textPrimary,
        surface = Color(0xFFFFFFFF),
        onSurface = palette.textPrimary,
        surfaceVariant = palette.inputBg,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.divider,
        error = RoseDark,
        onError = Color.White,
        errorContainer = RoseLightBg,
        onErrorContainer = Color(0xFF9F1239)
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SmartTeacherTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val palette = when (themeMode) {
        AppThemeMode.LIGHT -> LightGlassPalette
        AppThemeMode.DARK -> DarkGlassPalette
        AppThemeMode.CYBER -> CyberGlassPalette
    }

    CompositionLocalProvider(LocalGlassPalette provides palette) {
        MaterialTheme(
            colorScheme = paletteToColorScheme(palette),
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
