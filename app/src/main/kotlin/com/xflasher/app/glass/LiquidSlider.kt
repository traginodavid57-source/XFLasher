// Adapted from Kyant0/AndroidLiquidGlass catalog 1.0.6 (896a94a), Apache-2.0.
// https://github.com/Kyant0/AndroidLiquidGlass/blob/896a94a/catalog/src/main/java/com/kyant/backdrop/catalog/components/LiquidSlider.kt
// License: assets/licenses/AndroidLiquidGlass.txt. Adapted for app theme, semantics and persistence.
package com.xflasher.app.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LiquidSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    visibilityThreshold: Float,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    steps: Int = 0,
) {
    val appearance = com.xflasher.app.LocalAppearance.current
    val isLightTheme = !appearance.dark
    val accentColor =
        if (isLightTheme) Color(0xFF0088FF)
        else Color(0xFF0091FF)
    val trackColor =
        if (isLightTheme) Color(0xFF787878).copy(0.2f)
        else Color(0xFF787880).copy(0.36f)

    val trackBackdrop = rememberLayerBackdrop()
    val currentValue by rememberUpdatedState(value())
    val change by rememberUpdatedState(onValueChange)
    val finish by rememberUpdatedState(onValueChangeFinished)

    BoxWithConstraints(
        modifier.fillMaxWidth().height(48.dp).semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(currentValue, valueRange, steps)
            setProgress { requested ->
                val next = requested.coerceIn(valueRange)
                if (next == currentValue) false else {
                    change(next)
                    finish()
                    true
                }
            }
        },
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidth = constraints.maxWidth

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        val dampedDragAnimation = remember(animationScope, trackWidth, valueRange, isLtr) {
            var draggedValue = currentValue
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = value(),
                valueRange = valueRange,
                visibilityThreshold = visibilityThreshold,
                initialScale = 1f,
                pressedScale = 1.5f,
                onDragStarted = { draggedValue = currentValue },
                onDragStopped = { finish() },
                onDragCancelled = { finish() },
                onDrag = { _, dragAmount ->
                    val delta = (valueRange.endInclusive - valueRange.start) * (dragAmount.x / trackWidth)
                    draggedValue = (draggedValue + if (isLtr) delta else -delta).coerceIn(valueRange)
                    change(draggedValue)
                }
            ).apply { motionSpring = appearance::motionSpring }
        }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentValue }
                .collectLatest { value ->
                    if (dampedDragAnimation.targetValue != value) {
                        dampedDragAnimation.updateValue(value)
                    }
                }
        }

        // Track the finger in the fixed track coordinates, including its last position on up.
        Box(
            Modifier.fillMaxWidth().height(48.dp)
                .pointerInput(dampedDragAnimation) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val start = down.position
                        val animation = dampedDragAnimation
                        val thumb = animation.progress * trackWidth
                        val onThumb = kotlin.math.abs(
                            start.x - if (isLtr) thumb else trackWidth - thumb
                        ) <= 20.dp.toPx()
                        var dragging = false
                        var lastX = start.x
                        while (true) {
                            val event = awaitPointerEvent()
                            val touch = event.changes.firstOrNull { it.id == down.id }
                            if (touch == null || touch.isConsumed) {
                                if (dragging) {
                                    with(animation) { onDragCancelled() }
                                    animation.release()
                                }
                                break
                            }
                            val dx = touch.position.x - start.x
                            val dy = touch.position.y - start.y
                            if (!dragging && kotlin.math.abs(dy) > viewConfiguration.touchSlop &&
                                kotlin.math.abs(dy) > kotlin.math.abs(dx)) break
                            if (!dragging && kotlin.math.abs(dx) > viewConfiguration.touchSlop) {
                                dragging = true
                                with(animation) { onDragStarted(start) }
                                animation.press()
                            }
                            if (dragging) {
                                val delta = touch.position.x - lastX
                                lastX = touch.position.x
                                with(animation) { onDrag(IntSize.Zero, Offset(delta, 0f)) }
                                touch.consume()
                            }
                            if (!touch.pressed) {
                                if (dragging) {
                                    with(animation) { onDragStopped() }
                                    animation.release()
                                } else if (!onThumb) {
                                    val fraction = (touch.position.x / trackWidth).coerceIn(0f, 1f)
                                    val target = lerp(valueRange.start, valueRange.endInclusive,
                                        if (isLtr) fraction else 1f - fraction)
                                    animation.animateToValue(target)
                                    change(target)
                                    finish()
                                    touch.consume()
                                }
                                break
                            }
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                Modifier.fillMaxWidth().height(6.dp).layerBackdrop(trackBackdrop)
            ) {
                Box(
                    Modifier
                        .clip(Capsule())
                        .background(trackColor)
                        .height(6f.dp)
                        .fillMaxWidth()
                )

                Box(
                    Modifier
                        .clip(Capsule())
                        .background(accentColor)
                        .height(6f.dp)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val width = (constraints.maxWidth * dampedDragAnimation.progress).fastRoundToInt()
                            layout(width, placeable.height) {
                                placeable.place(0, 0)
                            }
                        }
                )
            }

        }

        Box(
            Modifier
                .graphicsLayer {
                    translationX =
                        (-size.width / 2f + trackWidth * dampedDragAnimation.progress)
                            .fastCoerceIn(-size.width / 4f, trackWidth - size.width * 3f / 4f) * if (isLtr) 1f else -1f
                }
                .size(40.dp, 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.drawBackdrop(
                    backdrop = rememberCombinedBackdrop(
                        backdrop,
                        rememberBackdrop(trackBackdrop) { drawBackdrop ->
                            val progress = dampedDragAnimation.pressProgress
                            val scaleX = lerp(2f / 3f, 1f, progress)
                            val scaleY = lerp(0f, 1f, progress)
                            scale(scaleX, scaleY) {
                                drawBackdrop()
                            }
                        }
                    ),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        blur((if (appearance.economyActive) 4f else 8f).dp.toPx() * (1f - progress))
                        lens(
                            10f.dp.toPx() * progress,
                            14f.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = progress
                        )
                    },
                    shadow = {
                        Shadow(
                            radius = 4f.dp,
                            color = Color.Black.copy(alpha = 0.05f)
                        )
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(
                            radius = 4f.dp * progress,
                            alpha = progress
                        )
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(Color.White.copy(alpha = 1f - progress))
                    }
                )
                .size(40f.dp, 24f.dp)
            )
        }
    }
}
