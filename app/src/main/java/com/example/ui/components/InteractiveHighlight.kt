package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Modeled after Kyant0/AndroidLiquidGlass InteractiveHighlight.
 * Renders a localized specular glass glow under the active touch/drag point.
 */
class InteractiveHighlight(
    private val animationScope: CoroutineScope,
    private val highlightColor: Color = Color.White
) {
    private val alphaAnimatable = Animatable(0f)
    private var pointerOffset by mutableStateOf(Offset.Unspecified)

    val modifier: Modifier = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            pointerOffset = down.position
            animationScope.launch {
                alphaAnimatable.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                )
            }
            do {
                val event = awaitPointerEvent()
                val active = event.changes.firstOrNull { it.pressed }
                if (active != null) {
                    pointerOffset = active.position
                }
            } while (event.changes.any { it.pressed })

            animationScope.launch {
                alphaAnimatable.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                )
            }
        }
    }

    val drawModifier: Modifier = Modifier.drawWithContent {
        drawContent()
        val alpha = alphaAnimatable.value
        if (alpha > 0.01f) {
            val center = if (pointerOffset == Offset.Unspecified) {
                Offset(size.width * 0.5f, size.height * 0.5f)
            } else {
                pointerOffset
            }
            val radius = (size.maxDimension * 0.72f).coerceAtLeast(32f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        highlightColor.copy(alpha = 0.28f * alpha),
                        highlightColor.copy(alpha = 0.10f * alpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                blendMode = BlendMode.Plus
            )
        }
    }
}
