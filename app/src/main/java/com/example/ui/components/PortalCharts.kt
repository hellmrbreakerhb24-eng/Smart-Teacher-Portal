package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GradeTier
import com.example.model.PortalTab
import com.example.model.SyncStatus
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

@Composable
fun GlassMeshBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgBase)
            .background(
                Brush.radialGradient(
                    colors = listOf(palette.bgGrad1, Color.Transparent),
                    center = Offset(120f, 120f),
                    radius = 900f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(palette.bgGrad2, Color.Transparent),
                    center = Offset(900f, 1600f),
                    radius = 950f
                )
            )
    ) {
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    borderColor: Color? = null,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalGlassPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedBorder = borderColor ?: palette.glassBorder
    val resolvedBg = containerColor ?: palette.glassBg

    Surface(
        modifier = modifier
            .shadow(
                elevation = if (palette.isDark) 10.dp else 6.dp,
                shape = shape,
                ambientColor = palette.accentShadow.copy(alpha = 0.25f),
                spotColor = palette.accentShadow.copy(alpha = 0.25f)
            )
            .then(
                if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier
            ),
        shape = shape,
        color = resolvedBg,
        border = BorderStroke(1.dp, resolvedBorder)
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(palette.glassSheenTop, Color.Transparent)
                )
            )
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun TopStatusBar(
    masterId: String,
    syncStatus: SyncStatus,
    themeMode: AppThemeMode,
    onMasterKeyClick: () -> Unit,
    onThemeCycle: () -> Unit,
    onAccountAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Master Key Pill
        Surface(
            onClick = onMasterKeyClick,
            shape = RoundedCornerShape(16.dp),
            color = palette.glassBg,
            border = BorderStroke(1.dp, palette.glassBorder),
            shadowElevation = 2.dp,
            modifier = Modifier.testTag("master_key_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = "Master Key",
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = masterId,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.8.sp,
                    color = palette.textPrimary
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 3-Way Theme Toggle Button
            Surface(
                onClick = onThemeCycle,
                shape = CircleShape,
                color = palette.glassBg,
                border = BorderStroke(1.dp, palette.glassBorder),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("theme_toggle_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = themeMode.emoji,
                        fontSize = 16.sp
                    )
                }
            }

            // Sync Status Indicator (tap to switch/sign out)
            val (icon, label, tint) = when (syncStatus) {
                SyncStatus.CONNECTING -> Triple(Icons.Rounded.CloudSync, "Syncing...", palette.textMuted)
                SyncStatus.SYNCED -> Triple(Icons.Rounded.CloudDone, "Live", EmeraldSolid)
                SyncStatus.OFFLINE -> Triple(Icons.Rounded.Smartphone, "Local", palette.accent)
                SyncStatus.ERROR -> Triple(Icons.Rounded.CloudOff, "Error", RoseSolid)
            }

            Surface(
                onClick = onAccountAction,
                shape = RoundedCornerShape(16.dp),
                color = palette.glassBg,
                border = BorderStroke(1.dp, palette.glassBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.testTag("sync_status_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(15.dp)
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
fun FloatingGlassBottomBar(
    activeTab: PortalTab,
    isInlineCollapsed: Boolean,
    onSelectTab: (PortalTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val isCls = activeTab == PortalTab.CLASSES
    val isDir = activeTab == PortalTab.DIRECTORY || activeTab == PortalTab.STUDENT_DETAIL
    val isAtt = activeTab == PortalTab.ATTENDANCE || activeTab == PortalTab.MARK_ATTENDANCE

    Surface(
        modifier = modifier
            .width(332.dp)
            .shadow(
                elevation = 18.dp,
                shape = RoundedCornerShape(36.dp),
                ambientColor = palette.accentShadow,
                spotColor = palette.accentShadow
            ),
        shape = RoundedCornerShape(36.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, palette.navBorder)
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.navBgTop, palette.navBgBottom)
                    )
                )
                .padding(if (isInlineCollapsed) 5.dp else 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingTabItem(
                    label = "Classes",
                    icon = Icons.Rounded.LibraryBooks,
                    selected = isCls,
                    collapsed = isInlineCollapsed,
                    onClick = { onSelectTab(PortalTab.CLASSES) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_classes")
                )
                FloatingTabItem(
                    label = "Roster",
                    icon = Icons.Rounded.Groups,
                    selected = isDir,
                    collapsed = isInlineCollapsed,
                    onClick = { onSelectTab(PortalTab.DIRECTORY) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_directory")
                )
                FloatingTabItem(
                    label = "Attend",
                    icon = Icons.Rounded.CalendarMonth,
                    selected = isAtt,
                    collapsed = isInlineCollapsed,
                    onClick = { onSelectTab(PortalTab.ATTENDANCE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_attendance")
                )
            }
        }
    }
}

@Composable
private fun FloatingTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    collapsed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.accent else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tabBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else palette.tabIdle,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tabContent"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(30.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = if (collapsed) 11.dp else 9.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            AnimatedVisibility(
                visible = !collapsed,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Text(
                    text = label.uppercase(),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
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
    val animatedFraction by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 700),
        label = "scoreProgress"
    )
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
