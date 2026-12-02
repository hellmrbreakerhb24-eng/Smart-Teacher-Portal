package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LiquidGlassConfig
import com.example.model.PortalTab
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.PurpleGradientEnd
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.roundToInt

val LocalMeshBackdrop = compositionLocalOf<Backdrop?> { null }
val LocalContentBackdrop = compositionLocalOf<Backdrop?> { null }
val LocalGlassConfig = compositionLocalOf { LiquidGlassConfig() }

data class LiquidTabSpec(
    val tab: PortalTab,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val testTag: String,
    val badgeCount: Int = 0
)

/**
 * Liquid glass card powered by Kyant0 AndroidLiquidGlass (Backdrop) drawBackdrop + lens + blur + vibrancy.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    borderColor: Color? = null,
    tintColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalGlassPalette.current
    val meshBackdrop = LocalMeshBackdrop.current
    val config = LocalGlassConfig.current
    val resolvedRadius = cornerRadius ?: config.cornerRadiusDp.dp
    val shape: Shape = RoundedCornerShape(resolvedRadius)
    val resolvedTint = tintColor ?: palette.glassBg

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "cardScale"
    )

    val cardModifier = modifier
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .then(
            if (meshBackdrop != null) {
                Modifier.drawBackdrop(
                    backdrop = meshBackdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        blur(config.blurDp.dp.toPx())
                        lens(
                            refractionHeight = (config.refractionDp * 0.6f).dp.toPx(),
                            refractionAmount = config.refractionDp.dp.toPx()
                        )
                    },
                    highlight = { Highlight.Default },
                    shadow = { Shadow(radius = if (palette.isDark) 12.dp else 8.dp, color = palette.accentShadow.copy(alpha = 0.2f)) },
                    onDrawSurface = {
                        drawRect(resolvedTint.copy(alpha = if (palette.isDark) 0.64f else 0.56f))
                    }
                )
            } else {
                Modifier.background(resolvedTint, shape)
            }
        )
        .clip(shape)
        .then(
            if (borderColor != null) {
                Modifier.background(Color.Transparent, shape)
            } else {
                Modifier
            }
        )
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
            } else {
                Modifier
            }
        )

    Surface(
        modifier = cardModifier,
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor ?: palette.glassBorder)
    ) {
        Column(content = content)
    }
}

/**
 * Interactive Liquid Glass Button modeled after Kyant0/AndroidLiquidGlass LiquidButton.
 */
@Composable
fun LiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
    isAccent: Boolean = false,
    shape: Shape = CircleShape,
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalGlassPalette.current
    val meshBackdrop = LocalMeshBackdrop.current
    val config = LocalGlassConfig.current

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "liquidBtnScale"
    )

    val effectiveTint = when {
        tint != null -> tint
        isAccent -> palette.accent
        else -> palette.glassBg
    }

    val backdropMod = if (meshBackdrop != null) {
        Modifier.drawBackdrop(
            backdrop = meshBackdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur((config.blurDp * 0.7f).dp.toPx())
                lens(
                    refractionHeight = (config.refractionDp * 0.65f).dp.toPx(),
                    refractionAmount = (config.refractionDp * 1.15f).dp.toPx()
                )
            },
            highlight = { Highlight.Default },
            shadow = { Shadow(radius = if (isAccent) 12.dp else 6.dp, color = palette.accentShadow.copy(alpha = 0.25f)) },
            onDrawSurface = {
                val alpha = when {
                    !enabled -> 0.35f
                    isAccent -> 0.85f
                    palette.isDark -> 0.65f
                    else -> 0.62f
                }
                drawRect(effectiveTint.copy(alpha = alpha))
            }
        )
    } else {
        Modifier.background(effectiveTint.copy(alpha = if (enabled) 1f else 0.5f), shape)
    }

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .then(backdropMod)
            .clip(shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Liquid Glass Toggle modeled after Kyant0/AndroidLiquidGlass LiquidToggle with sliding lens thumb.
 */
@Composable
fun LiquidToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDescriptionText: String = "Toggle"
) {
    val palette = LocalGlassPalette.current
    val meshBackdrop = LocalMeshBackdrop.current
    val fraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "toggleFrac"
    )
    var pressed by remember { mutableStateOf(false) }
    val thumbScale by animateFloatAsState(
        targetValue = if (pressed) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "thumbScale"
    )

    val trackColor = lerp(
        if (palette.isDark) Color(0x33FFFFFF) else Color(0x3364748B),
        EmeraldSolid,
        fraction
    )

    val trackWidth = 60.dp
    val trackHeight = 34.dp
    val thumbWidth = 28.dp
    val thumbHeight = 26.dp
    val maxOffset = trackWidth - thumbWidth - 8.dp
    val thumbOffset = 4.dp + (maxOffset * fraction)

    Box(
        modifier = modifier
            .size(width = trackWidth, height = 48.dp)
            .semantics { contentDescription = contentDescriptionText }
            .pointerInput(checked) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onCheckedChange(!checked) }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(width = trackWidth, height = trackHeight)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            val thumbShape = CircleShape
            val thumbMod = if (meshBackdrop != null) {
                Modifier.drawBackdrop(
                    backdrop = meshBackdrop,
                    shape = { thumbShape },
                    effects = {
                        vibrancy()
                        lens(8f.dp.toPx(), 16f.dp.toPx())
                    },
                    highlight = { Highlight.Default },
                    shadow = { Shadow(radius = 6.dp, color = Color.Black.copy(alpha = 0.22f)) },
                    onDrawSurface = { drawRect(Color.White.copy(alpha = if (pressed) 0.72f else 0.94f)) }
                )
            } else {
                Modifier.background(Color.White, thumbShape)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = thumbOffset)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .size(width = thumbWidth, height = thumbHeight)
                    .then(thumbMod)
            )
        }
    }
}

/**
 * Liquid Glass Slider modeled after Kyant0/AndroidLiquidGlass LiquidSlider with refractive draggable lens thumb.
 */
@Composable
fun LiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val meshBackdrop = LocalMeshBackdrop.current
    val density = LocalDensity.current

    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }

    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.24f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "sliderThumbScale"
    )

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val rawFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    fun snapAndEmit(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val rawVal = valueRange.start + clamped * span
        val finalVal = if (steps > 0) {
            val stepSize = span / (steps + 1)
            val idx = ((rawVal - valueRange.start) / stepSize).roundToInt().coerceIn(0, steps + 1)
            valueRange.start + idx * stepSize
        } else {
            rawVal
        }
        onValueChange(finalVal)
    }

    val thumbWidthDp = 36.dp
    val thumbHeightDp = 26.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(valueRange, steps) {
                detectTapGestures { offset ->
                    snapAndEmit(offset.x / widthPx)
                }
            }
            .pointerInput(valueRange, steps) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        snapAndEmit(offset.x / widthPx)
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, _ ->
                        change.consume()
                        snapAndEmit(change.position.x / widthPx)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val maxTravelDp = (maxWidth - thumbWidthDp).coerceAtLeast(0.dp)
        val thumbOffsetX = maxTravelDp * rawFraction
        val trackBg = if (palette.isDark) Color(0x26FFFFFF) else Color(0x2464748B)

        // Track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(trackBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(rawFraction.coerceAtLeast(0.04f))
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(palette.accent, PurpleGradientEnd)
                        )
                    )
            )
        }

        // Refractive Lens Thumb
        val thumbShape = CircleShape
        val thumbGlass = if (meshBackdrop != null) {
            Modifier.drawBackdrop(
                backdrop = meshBackdrop,
                shape = { thumbShape },
                effects = {
                    vibrancy()
                    blur(with(density) { if (isDragging) 2.dp.toPx() else 6.dp.toPx() })
                    lens(
                        refractionHeight = with(density) { (if (isDragging) 14.dp else 10.dp).toPx() },
                        refractionAmount = with(density) { (if (isDragging) 28.dp else 18.dp).toPx() }
                    )
                },
                highlight = { Highlight.Default },
                shadow = { Shadow(radius = if (isDragging) 12.dp else 6.dp, color = palette.accentShadow) },
                onDrawSurface = {
                    drawRect(Color.White.copy(alpha = if (isDragging) 0.45f else 0.88f))
                }
            )
        } else {
            Modifier.background(Color.White, thumbShape)
        }

        Box(
            modifier = Modifier
                .offset(x = thumbOffsetX)
                .graphicsLayer {
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .size(width = thumbWidthDp, height = thumbHeightDp)
                .then(thumbGlass)
        )
    }
}

/**
 * Floating Liquid Glass Bottom Navigation Bar modeled after Kyant0/AndroidLiquidGlass LiquidBottomTabs.
 * Samples LocalContentBackdrop so scrolling content visibly refracts & blurs beneath the capsule!
 */
@Composable
fun LiquidBottomTabs(
    tabs: List<LiquidTabSpec>,
    isInlineCollapsed: Boolean,
    onSelectTab: (PortalTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val contentBackdrop = LocalContentBackdrop.current
    val config = LocalGlassConfig.current

    val selectedIndex = tabs.indexOfFirst { it.selected }.coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "liquidTabSlide"
    )

    val outerShape = RoundedCornerShape(36.dp)
    val barPadding = if (isInlineCollapsed) 5.dp else 6.dp

    val containerMod = if (contentBackdrop != null) {
        Modifier.drawBackdrop(
            backdrop = contentBackdrop,
            shape = { outerShape },
            effects = {
                vibrancy()
                blur((config.blurDp * 1.15f).dp.toPx())
                lens(
                    refractionHeight = (config.refractionDp * 0.8f).dp.toPx(),
                    refractionAmount = (config.refractionDp * 1.35f).dp.toPx()
                )
            },
            highlight = { Highlight.Default },
            shadow = { Shadow(radius = 22.dp, color = palette.accentShadow.copy(alpha = 0.35f)) },
            onDrawSurface = {
                drawRect(palette.navBgTop.copy(alpha = if (palette.isDark) 0.68f else 0.58f))
            }
        )
    } else {
        Modifier.background(
            Brush.verticalGradient(listOf(palette.navBgTop, palette.navBgBottom)),
            outerShape
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = outerShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, palette.navBorder)
    ) {
        BoxWithConstraints(
            modifier = containerMod.padding(barPadding)
        ) {
            val count = tabs.size.coerceAtLeast(1)
            val tabWidth = maxWidth / count
            val pillHeight by animateDpAsState(
                targetValue = if (isInlineCollapsed) 44.dp else 54.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "pillHeight"
            )

            // Sliding Liquid Capsule Indicator behind selected tab
            Box(
                modifier = Modifier
                    .offset(x = tabWidth * animatedIndex)
                    .width(tabWidth)
                    .height(pillHeight)
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(palette.accent, palette.accent.copy(alpha = 0.88f))
                        )
                    )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { spec ->
                    val contentColor by animateColorAsState(
                        targetValue = if (spec.selected) Color.White else palette.tabIdle,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "tabColor"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(pillHeight)
                            .clip(RoundedCornerShape(30.dp))
                            .clickable { onSelectTab(spec.tab) }
                            .testTag(spec.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = spec.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (spec.badgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 6.dp, y = (-3).dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFF43F5E))
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = !isInlineCollapsed,
                                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
                            ) {
                                Text(
                                    text = spec.label.uppercase(),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.8.sp,
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
