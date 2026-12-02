package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Modeled after Kyant0/AndroidLiquidGlass DampedDragAnimation.
 * Provides spring-damped dragging with velocity-driven jelly deformation and tap-target settling.
 */
class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    initialValue: Float,
    private val valueRange: ClosedFloatingPointRange<Float>,
    private val visibilityThreshold: Float = 0.001f,
    private val initialScale: Float = 1f,
    private val pressedScale: Float = 1.08f,
    private val onDragStarted: DampedDragAnimation.(position: Offset) -> Unit = {},
    private val onDragStopped: DampedDragAnimation.() -> Unit = {},
    private val onDrag: DampedDragAnimation.(size: IntSize, dragAmount: Offset) -> Unit = { _, _ -> }
) {
    private val valueAnimatable: Animatable<Float, AnimationVector1D> = Animatable(
        initialValue = initialValue.coerceIn(valueRange),
        visibilityThreshold = visibilityThreshold
    )
    private val pressAnimatable: Animatable<Float, AnimationVector1D> = Animatable(0f)
    private val stretchAnimatable: Animatable<Float, AnimationVector1D> = Animatable(0f)

    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()

    val value: Float get() = valueAnimatable.value
    val targetValue: Float get() = valueAnimatable.targetValue
    val pressProgress: Float get() = pressAnimatable.value

    val scaleX: Float
        get() {
            val p = pressAnimatable.value
            val stretch = (abs(stretchAnimatable.value) * 0.14f).coerceAtMost(0.22f)
            return initialScale + (pressedScale - initialScale) * p + stretch
        }

    val scaleY: Float
        get() {
            val p = pressAnimatable.value
            val squash = (abs(stretchAnimatable.value) * 0.08f).coerceAtMost(0.14f)
            return initialScale + (pressedScale - initialScale) * p - squash
        }

    fun updateValue(newValue: Float) {
        val clamped = newValue.coerceIn(valueRange)
        animationScope.launch {
            valueAnimatable.snapTo(clamped)
        }
    }

    fun animateToValue(newValue: Float) {
        val clamped = newValue.coerceIn(valueRange)
        animationScope.launch {
            mutatorMutex.mutate {
                valueAnimatable.animateTo(
                    targetValue = clamped,
                    animationSpec = spring(
                        dampingRatio = 0.68f,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = visibilityThreshold
                    )
                )
            }
        }
    }

    fun animateToValueWithVelocity(newValue: Float, velocityX: Float) {
        val clamped = newValue.coerceIn(valueRange)
        animationScope.launch {
            mutatorMutex.mutate {
                launch {
                    stretchAnimatable.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
                valueAnimatable.animateTo(
                    targetValue = clamped,
                    initialVelocity = velocityX,
                    animationSpec = spring(
                        dampingRatio = 0.64f,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = visibilityThreshold
                    )
                )
            }
        }
    }

    fun modifier(key1: Any? = Unit): Modifier = Modifier.pointerInput(key1, valueRange) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: continue
                val startPos = down.position
                var prevPos = startPos
                velocityTracker.resetTracking()
                velocityTracker.addPosition(down.uptimeMillis, startPos)

                animationScope.launch {
                    pressAnimatable.animateTo(
                        1f,
                        spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
                    )
                }
                onDragStarted(startPos)

                var pointerId = down.id
                var isDragging = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (!change.pressed) {
                        break
                    }
                    val delta = change.position - prevPos
                    prevPos = change.position
                    velocityTracker.addPosition(change.uptimeMillis, change.position)

                    if (!isDragging && (abs(change.position.x - startPos.x) > viewConfiguration.touchSlop)) {
                        isDragging = true
                    }
                    if (isDragging && (delta.x != 0f || delta.y != 0f)) {
                        change.consume()
                        val vx = (delta.x / (size.width.coerceAtLeast(1).toFloat())) * 18f
                        animationScope.launch {
                            stretchAnimatable.snapTo(vx.coerceIn(-1.2f, 1.2f))
                        }
                        onDrag(size, delta)
                    }
                }

                animationScope.launch {
                    pressAnimatable.animateTo(
                        0f,
                        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
                    )
                    stretchAnimatable.animateTo(
                        0f,
                        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
                    )
                }
                if (isDragging) {
                    onDragStopped()
                }
            }
        }
    }

    fun consumeHorizontalVelocityNormalized(widthPx: Float): Float {
        if (widthPx <= 1f) return 0f
        return velocityTracker.calculateVelocity().x / widthPx
    }
}
