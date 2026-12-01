package ru.mesh.expressive.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class SnowMode(val key: String) {
    HEADER("HEADER"),
    BACKGROUND("BACKGROUND"),
    BLIZZARD("BLIZZARD"),
    CUSTOM("CUSTOM");

    companion object {
        fun fromKey(key: String): SnowMode = entries.find { it.key == key } ?: HEADER
    }
}

enum class SnowShape(val key: String) {
    CIRCLE("CIRCLE"),
    SNOWFLAKE("SNOWFLAKE"),
    RAIN("RAIN");

    companion object {
        fun fromKey(key: String): SnowShape = entries.find { it.key == key } ?: CIRCLE
    }
}

private const val DEG60_RAD = (PI / 3.0).toFloat()
private const val DEG120_RAD = (2.0 * PI / 3.0).toFloat()
private const val MAX_CUSTOM_FLAKES = 150

private class Snowflake(
    var xNorm: Float,
    var yNorm: Float,
    val baseRadiusDp: Float,
    val speedFactor: Float,
    val windFactor: Float,
    val baseSpeedYDp: Float,
    val baseWindXDp: Float,
    val swayAmpPx: Float,
    val swayFreq: Float,
    var phase: Float,
    var angle: Float,
    val spinSpeed: Float,
    val alpha: Float,
    var drawX: Float = 0f,
    var drawY: Float = 0f,
    var ax1: Float = 0f,
    var ay1: Float = 0f,
    var ax2: Float = 0f,
    var ay2: Float = 0f,
    var ax3: Float = 0f,
    var ay3: Float = 0f,
    var cachedColor: Color = Color.White
)

/**
 * Оптимизированный слой снегопада для Material 3 Expressive.
 * Изолирован в собственный RenderNode через graphicsLayer(), не пересоздаёт частицы
 * при изменении слайдеров и выносит всю физику/тригонометрию за пределы Canvas.onDraw.
 */
@Composable
fun SnowfallOverlay(
    mode: SnowMode,
    modifier: Modifier = Modifier,
    shape: SnowShape = SnowShape.CIRCLE,
    customCount: Int = 60,
    customSpeed: Float = 65f,
    customWind: Float = 25f,
    customSizeScale: Float = 1f,
    alphaMultiplier: Float = 1f
) {
    val density = LocalDensity.current
    val pxPerDp = density.density
    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer

    val isDarkTheme = surfaceColor.luminance() < 0.5f
    val baseSnowColor = remember(isDarkTheme, primaryColor, primaryContainerColor, shape) {
        if (shape == SnowShape.RAIN) {
            if (isDarkTheme) {
                lerp(Color(0xFF93C5FD), primaryColor, 0.30f)
            } else {
                lerp(Color(0xFF3B82F6), primaryColor, 0.30f)
            }
        } else if (isDarkTheme) {
            lerp(Color.White, primaryContainerColor, 0.12f)
        } else {
            lerp(Color(0xFF7EB6FF), primaryColor, 0.35f)
        }
    }

    val currentShape by rememberUpdatedState(shape)
    val currentCustomCount by rememberUpdatedState(customCount.coerceIn(10, MAX_CUSTOM_FLAKES))
    val currentCustomSpeed by rememberUpdatedState(customSpeed)
    val currentCustomWind by rememberUpdatedState(customWind)
    val currentCustomSize by rememberUpdatedState(customSizeScale.coerceIn(0.5f, 2.0f))

    val poolSize = when (mode) {
        SnowMode.HEADER -> 20
        SnowMode.BACKGROUND -> 42
        SnowMode.BLIZZARD -> 88
        SnowMode.CUSTOM -> MAX_CUSTOM_FLAKES
    }

    val flakes = remember(mode, pxPerDp) {
        val rng = Random(42 + mode.ordinal * 1337)
        Array(poolSize) {
            Snowflake(
                xNorm = rng.nextFloat(),
                yNorm = rng.nextFloat(),
                baseRadiusDp = when (mode) {
                    SnowMode.HEADER -> 1.4f + rng.nextFloat() * 1.9f
                    SnowMode.BACKGROUND -> 1.5f + rng.nextFloat() * 2.3f
                    SnowMode.BLIZZARD -> 1.3f + rng.nextFloat() * 3.0f
                    SnowMode.CUSTOM -> 1.4f + rng.nextFloat() * 2.4f
                },
                speedFactor = 0.7f + rng.nextFloat() * 0.6f,
                windFactor = 0.75f + rng.nextFloat() * 0.5f,
                baseSpeedYDp = when (mode) {
                    SnowMode.HEADER -> 16f + rng.nextFloat() * 20f
                    SnowMode.BACKGROUND -> 34f + rng.nextFloat() * 36f
                    SnowMode.BLIZZARD -> 82f + rng.nextFloat() * 78f
                    SnowMode.CUSTOM -> 65f
                },
                baseWindXDp = when (mode) {
                    SnowMode.HEADER -> (rng.nextFloat() - 0.5f) * 8f
                    SnowMode.BACKGROUND -> 6f + rng.nextFloat() * 12f
                    SnowMode.BLIZZARD -> 46f + rng.nextFloat() * 52f
                    SnowMode.CUSTOM -> 25f
                },
                swayAmpPx = when (mode) {
                    SnowMode.HEADER -> (4f + rng.nextFloat() * 6f) * pxPerDp
                    SnowMode.BACKGROUND -> (8f + rng.nextFloat() * 10f) * pxPerDp
                    SnowMode.BLIZZARD -> (10f + rng.nextFloat() * 12f) * pxPerDp
                    SnowMode.CUSTOM -> (6f + rng.nextFloat() * 10f) * pxPerDp
                },
                swayFreq = if (mode == SnowMode.BLIZZARD) 1.6f + rng.nextFloat() * 1.8f else 1.0f + rng.nextFloat() * 1.3f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                angle = rng.nextFloat() * PI.toFloat(),
                spinSpeed = (rng.nextFloat() - 0.5f) * 1.8f,
                alpha = 0.35f + rng.nextFloat() * 0.53f
            )
        }
    }

    remember(flakes, baseSnowColor, alphaMultiplier) {
        for (flake in flakes) {
            flake.cachedColor = baseSnowColor.copy(
                alpha = (flake.alpha * alphaMultiplier).coerceIn(0f, 1f)
            )
        }
        true
    }

    var frameTick by remember { mutableLongStateOf(0L) }
    val sizeHolder = remember { floatArrayOf(1080f, 1920f) }

    LaunchedEffect(flakes, mode, pxPerDp) {
        var lastNanos = 0L
        var seed = 17
        while (true) {
            withFrameNanos { nanos ->
                val w = sizeHolder[0].coerceAtLeast(1f)
                val h = sizeHolder[1].coerceAtLeast(1f)

                val targetMax = if (mode == SnowMode.CUSTOM) currentCustomCount else flakes.size
                val activeCount = if (mode == SnowMode.HEADER) {
                    targetMax
                } else {
                    val heightDp = h / pxPerDp
                    val scale = (heightDp / 760f).coerceIn(0.12f, 1f)
                    (targetMax * scale).roundToInt().coerceIn(4, targetMax)
                }

                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    val invW = 1f / w
                    val invH = 1f / h
                    val isCustom = mode == SnowMode.CUSTOM
                    val isSnowflakeShape = currentShape == SnowShape.SNOWFLAKE
                    val isRainShape = currentShape == SnowShape.RAIN
                    val sizeScale = if (isCustom) currentCustomSize else 1f
                    val cSpeed = currentCustomSpeed
                    val cWind = currentCustomWind

                    for (i in 0 until activeCount) {
                        val flake = flakes[i]
                        val speedMult = if (isRainShape) 3.8f else 1f
                        val speedYPx = (if (isCustom) cSpeed * flake.speedFactor else flake.baseSpeedYDp) * speedMult * pxPerDp
                        val windXPx = (if (isCustom) cWind * flake.windFactor else flake.baseWindXDp) * pxPerDp

                        flake.phase += flake.swayFreq * dt
                        flake.yNorm += speedYPx * dt * invH
                        flake.xNorm += windXPx * dt * invW

                        if (flake.yNorm > 1.05f) {
                            flake.yNorm = -0.05f
                            seed = (seed * 1103515245 + 12345) and 0x7fffffff
                            flake.xNorm = (seed % 10000) / 10000f
                        }
                        if (flake.xNorm > 1.05f) {
                            flake.xNorm -= 1.1f
                        } else if (flake.xNorm < -0.05f) {
                            flake.xNorm += 1.1f
                        }

                        flake.drawX = flake.xNorm * w + if (isRainShape) 0f else sin(flake.phase) * flake.swayAmpPx
                        flake.drawY = flake.yNorm * h

                        if (isRainShape) {
                            val lenPx = (11f + flake.baseRadiusDp * 4.5f) * sizeScale * pxPerDp
                            val angleNorm = windXPx / speedYPx.coerceAtLeast(1f)
                            flake.ax1 = angleNorm * lenPx
                            flake.ay1 = lenPx
                        } else if (isSnowflakeShape) {
                            flake.angle += flake.spinSpeed * dt
                            val arm = flake.baseRadiusDp * sizeScale * pxPerDp * 1.45f
                            val a1 = flake.angle
                            val a2 = a1 + DEG60_RAD
                            val a3 = a1 + DEG120_RAD
                            flake.ax1 = cos(a1) * arm
                            flake.ay1 = sin(a1) * arm
                            flake.ax2 = cos(a2) * arm
                            flake.ay2 = sin(a2) * arm
                            flake.ax3 = cos(a3) * arm
                            flake.ay3 = sin(a3) * arm
                        }
                    }
                    frameTick = nanos
                }
                lastNanos = nanos
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer()
    ) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        sizeHolder[0] = size.width
        sizeHolder[1] = size.height
        if (size.width <= 0f || size.height <= 0f) return@Canvas

        val targetMax = if (mode == SnowMode.CUSTOM) currentCustomCount else flakes.size
        val activeCount = if (mode == SnowMode.HEADER) {
            targetMax
        } else {
            val heightDp = size.height / pxPerDp
            val scale = (heightDp / 760f).coerceIn(0.12f, 1f)
            (targetMax * scale).roundToInt().coerceIn(4, targetMax)
        }

        val sizeScale = if (mode == SnowMode.CUSTOM) currentCustomSize else 1f
        val isSnowflakeShape = currentShape == SnowShape.SNOWFLAKE
        val isRainShape = currentShape == SnowShape.RAIN

        if (isRainShape) {
            for (i in 0 until activeCount) {
                val flake = flakes[i]
                val cx = flake.drawX
                val cy = flake.drawY
                val c = flake.cachedColor
                val sw = (1.15f * sizeScale * pxPerDp).coerceAtLeast(1.0f * pxPerDp)
                drawLine(c, Offset(cx, cy), Offset(cx + flake.ax1, cy + flake.ay1), sw, StrokeCap.Round)
            }
        } else if (isSnowflakeShape) {
            for (i in 0 until activeCount) {
                val flake = flakes[i]
                val cx = flake.drawX
                val cy = flake.drawY
                val c = flake.cachedColor
                val sw = (flake.baseRadiusDp * sizeScale * pxPerDp * 0.42f).coerceAtLeast(1.1f * pxPerDp)
                drawLine(c, Offset(cx - flake.ax1, cy - flake.ay1), Offset(cx + flake.ax1, cy + flake.ay1), sw, StrokeCap.Round)
                drawLine(c, Offset(cx - flake.ax2, cy - flake.ay2), Offset(cx + flake.ax2, cy + flake.ay2), sw, StrokeCap.Round)
                drawLine(c, Offset(cx - flake.ax3, cy - flake.ay3), Offset(cx + flake.ax3, cy + flake.ay3), sw, StrokeCap.Round)
            }
        } else {
            for (i in 0 until activeCount) {
                val flake = flakes[i]
                drawCircle(
                    color = flake.cachedColor,
                    radius = flake.baseRadiusDp * sizeScale * pxPerDp,
                    center = Offset(flake.drawX, flake.drawY)
                )
            }
        }
    }
}
