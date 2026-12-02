package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val emoji: String, val label: String) {
    LIGHT("☀️", "Light"),
    DARK("🌙", "Dark"),
    CYBER("🤖", "Cyber");

    fun next(): AppThemeMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

@Immutable
data class GlassPalette(
    val mode: AppThemeMode,
    val bgBase: Color,
    val bgGrad1: Color,
    val bgGrad2: Color,
    val bgGrad3: Color,
    val glassBg: Color,
    val glassBorder: Color,
    val glassSheenTop: Color,
    val inputBg: Color,
    val inputBorder: Color,
    val surfaceElevated: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentHover: Color,
    val accentLight: Color,
    val accentShadow: Color,
    val navBgTop: Color,
    val navBgBottom: Color,
    val navBorder: Color,
    val tabIdle: Color,
    val modalBg: Color,
    val overlayBg: Color,
    val isDark: Boolean
)

val LightGlassPalette = GlassPalette(
    mode = AppThemeMode.LIGHT,
    bgBase = Color(0xFFF0F2F7),
    bgGrad1 = Color(0x146366F1),
    bgGrad2 = Color(0x12304C89),
    bgGrad3 = Color(0x12A855F7),
    glassBg = Color(0xCCFFFFFF),
    glassBorder = Color(0xF2FFFFFF),
    glassSheenTop = Color(0x80FFFFFF),
    inputBg = Color(0xE6FFFFFF),
    inputBorder = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xE0FFFFFF),
    divider = Color(0x80CBD5E1),
    textPrimary = Color(0xFF0F1626),
    textSecondary = Color(0xFF52596B),
    textMuted = Color(0xFF7B859A),
    accent = Color(0xFF6366F1),
    accentHover = Color(0xFF4F52E3),
    accentLight = Color(0x1F6366F1),
    accentShadow = Color(0x4D6366F1),
    navBgTop = Color(0xF5FFFFFF),
    navBgBottom = Color(0xE8F5F7FF),
    navBorder = Color(0xFFFFFFFF),
    tabIdle = Color(0xB35A607D),
    modalBg = Color(0xF7FFFFFF),
    overlayBg = Color(0x730A0C1E),
    isDark = false
)

val DarkGlassPalette = GlassPalette(
    mode = AppThemeMode.DARK,
    bgBase = Color(0xFF0C0E1A),
    bgGrad1 = Color(0x66121A4A),
    bgGrad2 = Color(0x4D2A174F),
    bgGrad3 = Color(0x3313253B),
    glassBg = Color(0xCC12162C),
    glassBorder = Color(0x2E7882C8),
    glassSheenTop = Color(0x0DFFFFFF),
    inputBg = Color(0xBA161C37),
    inputBorder = Color(0x38646EB4),
    surfaceElevated = Color(0xCC161C37),
    divider = Color(0x1AFFFFFF),
    textPrimary = Color(0xF2E8ECFF),
    textSecondary = Color(0xCC9BA5DC),
    textMuted = Color(0xB37D88C4),
    accent = Color(0xFF818CF8),
    accentHover = Color(0xFF9399F9),
    accentLight = Color(0x24818CF8),
    accentShadow = Color(0x47818CF8),
    navBgTop = Color(0xF512162E),
    navBgBottom = Color(0xEB0D1024),
    navBorder = Color(0x33646EC8),
    tabIdle = Color(0x9E8C96D7),
    modalBg = Color(0xF212162C),
    overlayBg = Color(0xB8050714),
    isDark = true
)

val CyberGlassPalette = GlassPalette(
    mode = AppThemeMode.CYBER,
    bgBase = Color(0xFF070910),
    bgGrad1 = Color(0x47101459),
    bgGrad2 = Color(0x3B2A1044),
    bgGrad3 = Color(0x290E1B33),
    glassBg = Color(0xCC0A0C1A),
    glassBorder = Color(0x2E646CDA),
    glassSheenTop = Color(0x127882FF),
    inputBg = Color(0xC00E1124),
    inputBorder = Color(0x335A64C8),
    surfaceElevated = Color(0xCC0E1124),
    divider = Color(0x1F5A64C8),
    textPrimary = Color(0xF0DADEFC),
    textSecondary = Color(0xC2919BDC),
    textMuted = Color(0xAD6D78BE),
    accent = Color(0xFF7C83F7),
    accentHover = Color(0xFF9099F9),
    accentLight = Color(0x217C83F7),
    accentShadow = Color(0x407C83F7),
    navBgTop = Color(0xF50A0C1C),
    navBgBottom = Color(0xF0070812),
    navBorder = Color(0x30646CDC),
    tabIdle = Color(0x99828CDC),
    modalBg = Color(0xF50A0C1C),
    overlayBg = Color(0xC704050E),
    isDark = true
)

// Semantic Colors shared across themes
val EmeraldSolid = Color(0xFF10B981)
val EmeraldDark = Color(0xFF059669)
val EmeraldLightBg = Color(0xFFD1FAE5)
val EmeraldDarkBg = Color(0x2410B981)

val RoseSolid = Color(0xFFF43F5E)
val RoseDark = Color(0xFFE11D48)
val RoseLightBg = Color(0xFFFFE4E6)
val RoseDarkBg = Color(0x24F43F5E)

val AmberSolid = Color(0xFFF59E0B)
val AmberDark = Color(0xFFD97706)
val AmberLightBg = Color(0xFFFEF3C7)
val AmberDarkBg = Color(0x24F59E0B)

val BlueSolid = Color(0xFF3B82F6)
val BlueDark = Color(0xFF1D4ED8)
val BlueLightBg = Color(0xFFDBEAFE)
val BlueDarkBg = Color(0x243B82F6)

val OrangeSolid = Color(0xFFF97316)
val OrangeDark = Color(0xFFC2410C)
val OrangeLightBg = Color(0xFFFFEDD5)
val OrangeDarkBg = Color(0x24F97316)

val PurpleGradientEnd = Color(0xFFA855F7)

val LocalGlassPalette = staticCompositionLocalOf { LightGlassPalette }
