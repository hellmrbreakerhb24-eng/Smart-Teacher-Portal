package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GradeTier
import com.example.model.SyncStatus
import com.example.model.UserRole
import com.example.model.getGradeLetter
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberDarkBg
import com.example.ui.theme.AmberLightBg
import com.example.ui.theme.AmberSolid
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.BlueDark
import com.example.ui.theme.BlueDarkBg
import com.example.ui.theme.BlueLightBg
import com.example.ui.theme.BlueSolid
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldDarkBg
import com.example.ui.theme.EmeraldLightBg
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.OrangeDark
import com.example.ui.theme.OrangeDarkBg
import com.example.ui.theme.OrangeLightBg
import com.example.ui.theme.OrangeSolid
import com.example.ui.theme.RoseDark
import com.example.ui.theme.RoseDarkBg
import com.example.ui.theme.RoseLightBg
import com.example.ui.theme.RoseSolid
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

@Composable
fun GlassMeshBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {}
) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .background(
                Brush.radialGradient(
                    colors = listOf(palette.bgGrad1.copy(alpha = (palette.bgGrad1.alpha * 2.2f).coerceAtMost(0.65f)), Color.Transparent),
                    center = Offset(140f, 160f),
                    radius = 950f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(palette.bgGrad2.copy(alpha = (palette.bgGrad2.alpha * 2.2f).coerceAtMost(0.55f)), Color.Transparent),
                    center = Offset(920f, 1650f),
                    radius = 980f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(palette.bgGrad3.copy(alpha = (palette.bgGrad3.alpha * 2f).coerceAtMost(0.45f)), Color.Transparent),
                    center = Offset(550f, 900f),
                    radius = 750f
                )
            )
    ) {
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    borderColor: Color? = null,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        borderColor = borderColor,
        tintColor = containerColor,
        onClick = onClick,
        content = content
    )
}

@Composable
fun TopStatusBar(
    assignedCode: String,
    activeRole: UserRole,
    syncStatus: SyncStatus,
    themeMode: AppThemeMode,
    onAccountKeyClick: () -> Unit,
    onLiquidSettingsClick: () -> Unit,
    onThemeCycle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val contentBackdrop = LocalContentBackdrop.current
    val config = LocalGlassConfig.current

    fun Modifier.topGlassPill(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp)): Modifier {
        return if (contentBackdrop != null) {
            this.drawBackdrop(
                backdrop = contentBackdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur((config.blurDp * 0.8f).dp.toPx())
                    lens(
                        refractionHeight = (config.refractionDp * 0.45f).dp.toPx(),
                        refractionAmount = (config.refractionDp * 0.9f).dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = true
                    )
                },
                highlight = { Highlight.Default },
                shadow = { Shadow(radius = 6.dp, color = palette.accentShadow.copy(alpha = 0.2f)) },
                onDrawSurface = { drawRect(palette.glassBg.copy(alpha = if (palette.isDark) 0.65f else 0.54f)) }
            )
        } else {
            this.background(palette.glassBg, shape)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 6-Digit Access ID Pill
            Surface(
                onClick = onAccountKeyClick,
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, palette.glassBorder),
                modifier = Modifier
                    .topGlassPill(RoundedCornerShape(16.dp))
                    .testTag("master_key_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = "Access ID",
                        tint = palette.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = assignedCode.ifBlank { "------" },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.4.sp,
                        color = palette.textPrimary
                    )
                }
            }

            // Locked End / Role Pill (Principal / Teacher / Student)
            Surface(
                onClick = onAccountKeyClick,
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
                modifier = Modifier
                    .topGlassPill(RoundedCornerShape(16.dp))
                    .testTag("active_role_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(activeRole.emoji, fontSize = 12.sp)
                    Text(
                        text = activeRole.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = palette.accent
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Liquid Glass Tuning Slider Button
            Surface(
                onClick = onLiquidSettingsClick,
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, palette.glassBorder),
                modifier = Modifier
                    .size(38.dp)
                    .topGlassPill(CircleShape)
                    .testTag("liquid_settings_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Liquid Glass Controls",
                        tint = palette.accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // 3-Way Theme Toggle Button
            Surface(
                onClick = onThemeCycle,
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, palette.glassBorder),
                modifier = Modifier
                    .size(38.dp)
                    .topGlassPill(CircleShape)
                    .testTag("theme_toggle_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = themeMode.emoji,
                        fontSize = 15.sp
                    )
                }
            }

            // Sync Status Pill
            val (icon, label, tint) = when (syncStatus) {
                SyncStatus.CONNECTING -> Triple(Icons.Rounded.CloudSync, "Sync", palette.textMuted)
                SyncStatus.SYNCED -> Triple(Icons.Rounded.CloudDone, "Live", EmeraldSolid)
                SyncStatus.ERROR -> Triple(Icons.Rounded.CloudOff, "Err", RoseSolid)
            }

            Surface(
                onClick = onAccountKeyClick,
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, palette.glassBorder),
                modifier = Modifier
                    .topGlassPill(RoundedCornerShape(16.dp))
                    .testTag("sync_status_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun GradeBadgeChip(
    percent: Int,
    textOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val grade = getGradeLetter(percent)
    val (bg, fg, border) = when (grade.tier) {
        GradeTier.A_PLUS -> Triple(
            palette.accentLight,
            palette.accent,
            palette.accent.copy(alpha = 0.35f)
        )
        GradeTier.A -> Triple(
            if (palette.isDark) EmeraldDarkBg else EmeraldLightBg,
            if (palette.isDark) EmeraldSolid else EmeraldDark,
            EmeraldSolid.copy(alpha = 0.35f)
        )
        GradeTier.B -> Triple(
            if (palette.isDark) BlueDarkBg else BlueLightBg,
            if (palette.isDark) Color(0xFF93C5FD) else BlueDark,
            BlueSolid.copy(alpha = 0.35f)
        )
        GradeTier.C -> Triple(
            if (palette.isDark) AmberDarkBg else AmberLightBg,
            if (palette.isDark) Color(0xFFFCD34D) else AmberDark,
            AmberSolid.copy(alpha = 0.35f)
        )
        GradeTier.D -> Triple(
            if (palette.isDark) OrangeDarkBg else OrangeLightBg,
            if (palette.isDark) Color(0xFFFDBA74) else OrangeDark,
            OrangeSolid.copy(alpha = 0.35f)
        )
        GradeTier.F -> Triple(
            if (palette.isDark) RoseDarkBg else RoseLightBg,
            if (palette.isDark) Color(0xFFFDA4AF) else RoseDark,
            RoseSolid.copy(alpha = 0.35f)
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Text(
            text = textOverride ?: grade.letter,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun ExamScoreProgressBar(
    percent: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val clamped = percent.coerceIn(0, 100) / 100f
    val animatedFraction = animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 700),
        label = "scoreProgress"
    ).value
    val barColor = when {
        percent >= 80 -> EmeraldSolid
        percent >= 60 -> BlueSolid
        percent >= 50 -> AmberSolid
        else -> RoseSolid
    }
    val trackColor = if (palette.isDark) Color(0x14FFFFFF) else Color(0x80E2E8F0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedFraction)
                .clip(CircleShape)
                .background(barColor)
        )
    }
}
