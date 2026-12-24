package com.xflasher.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Liquid-glass treatment for the navigation chrome only.
 *
 * The glass is a translucent vertical wash with a soft lens highlight that follows
 * the active destination, a refracted rim line, and a faint caustic arc. Layout,
 * measurements, text, and colours stay unchanged; only the surface material is
 * enhanced. Glass stays limited to the navigation shell to avoid flattening the
 * hierarchy of the rest of the console.
 */
@Composable
fun Modifier.liquidGlassBar(
    highlightFraction: Float,
    vertical: Boolean = false
): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.primary
    val fraction = highlightFraction.coerceIn(0f, 1f)
    return this
        .clipToBounds()
        .drawBehind {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)

            // Base frosted wash.
            drawRect(
                brush = if (vertical) {
                    Brush.horizontalGradient(
                        0f to surface.copy(alpha = 0.94f),
                        0.55f to surface.copy(alpha = 0.87f),
                        1f to surface.copy(alpha = 0.95f)
                    )
                } else {
                    Brush.verticalGradient(
                        0f to surface.copy(alpha = 0.95f),
                        0.55f to surface.copy(alpha = 0.87f),
                        1f to surface.copy(alpha = 0.96f)
                    )
                }
            )

            // Refraction sheen across the pane.
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.055f),
                        Color.Transparent,
                        accent.copy(alpha = 0.055f),
                        Color.Transparent
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // Moving lens bloom under the current destination.
            val cx = if (vertical) w * 0.5f else w * fraction
            val cy = if (vertical) h * fraction else h * 0.42f
            val radius = (if (vertical) w * 1.15f else w * 0.24f).coerceAtLeast(24f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.20f),
                        accent.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = radius
                ),
                radius = radius,
                center = Offset(cx, cy)
            )

            // Glass rim: bright upper edge, thin inner highlight, refracted caustic.
            if (vertical) {
                drawLine(
                    color = Color.White.copy(alpha = 0.20f),
                    start = Offset(0f, 0f),
                    end = Offset(0f, h),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = accent.copy(alpha = 0.12f),
                    start = Offset(w - 1f, 0f),
                    end = Offset(w - 1f, h),
                    strokeWidth = 1.dp.toPx()
                )
            } else {
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(0f, 0f),
                    end = Offset(w, 0f),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.045f),
                    start = Offset(0f, 1.5f),
                    end = Offset(w, 1.5f),
                    strokeWidth = 1.5.dp.toPx()
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.075f),
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx - radius * 0.82f, -radius * 0.58f),
                    size = Size(radius * 1.64f, radius * 1.16f),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }
}

/** Glass lens used on the active navigation icon tile. */
@Composable
fun Modifier.liquidGlassLens(
    active: Boolean,
    radius: Dp = 6.dp
): Modifier {
    if (!active) return this
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .drawBehind {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.Transparent,
                        accent.copy(alpha = 0.12f)
                    )
                ),
                cornerRadius = CornerRadius(radius.toPx(), radius.toPx())
            )
            val rim = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.46f),
                    accent.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.06f)
                ),
                start = Offset(0f, 0f),
                end = Offset(0f, size.height)
            )
            drawRoundRect(
                brush = rim,
                cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(size.width * 0.22f, 1.dp.toPx()),
                end = Offset(size.width * 0.78f, 1.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
}
