package ru.mesh.expressive.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * Highlights a card/item jumped to from Search with a smooth M3 Expressive ripple wave + border glow.
 */
fun Modifier.searchHighlight(
    highlighted: Boolean,
    cornerRadius: Dp = 20.dp
): Modifier = composed {
    val waveProgress = remember { Animatable(0f) }
    val glowAlpha = remember { Animatable(0f) }
    val highlightColor = MaterialTheme.colorScheme.primary

    LaunchedEffect(highlighted) {
        if (highlighted) {
            waveProgress.snapTo(0f)
            glowAlpha.snapTo(1f)
            waveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680, easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f))
            )
            glowAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 750, easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f))
            )
        } else {
            waveProgress.snapTo(0f)
            glowAlpha.snapTo(0f)
        }
    }

    this.drawWithContent {
        drawContent()
        val alpha = glowAlpha.value
        val progress = waveProgress.value
        if (alpha > 0.01f) {
            val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
            val maxR = hypot(size.width * 0.5f, size.height * 0.5f) * 1.15f
            val r = (maxR * progress).coerceAtLeast(1f)
            val center = Offset(size.width * 0.5f, size.height * 0.5f)

            drawRoundRect(
                color = highlightColor.copy(alpha = alpha * 0.14f),
                cornerRadius = cr
            )
            if (progress in 0.01f..0.99f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color.Transparent,
                        0.55f to highlightColor.copy(alpha = (1f - progress) * 0.22f),
                        1f to Color.Transparent,
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )
            }
            drawRoundRect(
                color = highlightColor.copy(alpha = alpha * 0.65f),
                cornerRadius = cr,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}
