package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PortalTab
import com.example.ui.theme.LocalGlassPalette
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.abs
import kotlin.math.roundToInt

data class LiquidTabSpec(
    val tab: PortalTab,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val testTag: String,
    val badgeCount: Int = 0
)

/**
 * Kyant0/AndroidLiquidGlass LiquidBottomTabs:
 * 1. Outer dock draws against [LocalContentBackdrop] with vibrancy + frosted blur + subtle chromatic rim lens,
 *    preventing underlying bright cards from magnifying onto tab icons.
 * 2. Inner tab Row is captured into [tabsBackdrop] via Modifier.layerBackdrop(tabsBackdrop).
 * 3. Floating refractive lens thumb refracts [tabsBackdrop] exclusively with DampedDragAnimation +
 *    InteractiveHighlight so icons and labels shimmer clearly under the sliding crystal capsule.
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
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val count = tabs.size.coerceAtLeast(1)
    val selectedIndex = tabs.indexOfFirst { it.selected }.coerceAtLeast(0)
    val maxIndexFloat = (count - 1).toFloat().coerceAtLeast(0f)

    val tabsBackdrop = rememberLayerBackdrop()

    val barPaddingDp = if (isInlineCollapsed) 5.dp else 6.dp
    val pillHeightDp by animateDpAsState(
        targetValue = if (isInlineCollapsed) 48.dp else 58.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pillHeight"
    )

    val interactiveHighlight = remember(scope) {
        InteractiveHighlight(animationScope = scope, highlightColor = Color.White)
    }

    val dampedDrag = remember(count) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..maxIndexFloat,
            pressedScale = 1.08f,
            onDrag = { size, dragAmount ->
                val tabWidthPx = (size.width.toFloat() / count.toFloat()).coerceAtLeast(1f)
                val deltaIndex = dragAmount.x / tabWidthPx
                updateValue((value + deltaIndex).coerceIn(0f, maxIndexFloat))
            },
            onDragStopped = {
                val snapIdx = value.roundToInt().coerceIn(0, count - 1)
                animateToValueWithVelocity(snapIdx.toFloat(), 0f)
                tabs.getOrNull(snapIdx)?.let { onSelectTab(it.tab) }
            }
        )
    }

    LaunchedEffect(selectedIndex, count) {
        if (dampedDrag.pressProgress < 0.05f) {
            dampedDrag.animateToValue(selectedIndex.toFloat())
        }
    }

    val outerBlurPx = with(density) { config.blurDp.coerceIn(12f, 26f).dp.toPx() }
    val outerLensHeightPx = with(density) { (config.refractionDp * 0.35f).coerceIn(4f, 9f).dp.toPx() }
    val outerLensAmountPx = with(density) { (config.refractionDp * 0.6f).coerceIn(6f, 14f).dp.toPx() }

    val outerContainerMod = if (contentBackdrop != null) {
        Modifier.drawBackdrop(
            backdrop = contentBackdrop,
            shape = { CircleShape },
            effects = {
                vibrancy()
                blur(outerBlurPx)
                lens(
                    refractionHeight = outerLensHeightPx,
                    refractionAmount = outerLensAmountPx,
                    depthEffect = true,
                    chromaticAberration = true
                )
            },
            highlight = { Highlight.Default },
            shadow = { Shadow(radius = 20.dp, color = palette.accentShadow.copy(alpha = 0.28f)) },
            onDrawSurface = {
                drawRect(
                    color = palette.navBgTop.copy(alpha = if (palette.isDark) 0.76f else 0.68f)
                )
            }
        )
    } else {
        Modifier
            .clip(CircleShape)
            .background(palette.navBgTop.copy(alpha = 0.94f), CircleShape)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(outerContainerMod)
            .clip(CircleShape)
            .then(dampedDrag.modifier(count))
            .then(interactiveHighlight.modifier)
            .then(interactiveHighlight.drawModifier)
            .padding(barPaddingDp)
    ) {
        val tabWidthDp = maxWidth / count
        val tabWidthPx = with(density) { tabWidthDp.toPx() }
        val activeDragFraction = dampedDrag.pressProgress
        val clampedPos = dampedDrag.value.coerceIn(0f, maxIndexFloat)

        // Base Layer: crisp tab icons & labels captured into tabsBackdrop
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(pillHeightDp)
                .layerBackdrop(tabsBackdrop),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { idx, spec ->
                val isNearest = abs(clampedPos - idx.toFloat()) < 0.5f
                val tintColor by animateColorAsState(
                    targetValue = if (spec.selected || isNearest) palette.accent else palette.tabIdle,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "tabIconTint"
                )
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(pillHeightDp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelectTab(spec.tab) }
                        )
                        .testTag(spec.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = spec.label,
                                tint = tintColor,
                                modifier = Modifier.size(21.dp)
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
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp,
                                color = tintColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        // Floating Crystal Lens Thumb refracting ONLY tabsBackdrop (never background list cards)
        val thumbHeightPx = with(density) { (7f + 4f * activeDragFraction).dp.toPx() }
        val thumbAmountPx = with(density) { (12f + 8f * activeDragFraction).dp.toPx() }

        Box(
            modifier = Modifier
                .width(tabWidthDp)
                .height(pillHeightDp)
                .graphicsLayer {
                    translationX = tabWidthPx * clampedPos
                    scaleX = dampedDrag.scaleX
                    scaleY = dampedDrag.scaleY
                }
                .drawBackdrop(
                    backdrop = tabsBackdrop,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        lens(
                            refractionHeight = thumbHeightPx,
                            refractionAmount = thumbAmountPx,
                            depthEffect = true,
                            chromaticAberration = true
                        )
                    },
                    highlight = { Highlight.Default },
                    shadow = {
                        Shadow(
                            radius = (6f + 4f * activeDragFraction).dp,
                            color = if (palette.isDark) {
                                Color.Black.copy(alpha = 0.30f)
                            } else {
                                palette.accentShadow.copy(alpha = 0.18f)
                            }
                        )
                    },
                    onDrawSurface = {
                        val surfaceTint = if (palette.isDark) {
                            palette.accent.copy(alpha = 0.18f + 0.06f * activeDragFraction)
                        } else {
                            palette.accent.copy(alpha = 0.11f + 0.05f * activeDragFraction)
                        }
                        drawRect(surfaceTint)
                    }
                )
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }
    }
}
