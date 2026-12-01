package ru.mesh.expressive.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

class ThemeRevealController(
    private val onTrigger: (Offset?, () -> Unit) -> Unit
) {
    fun reveal(origin: Offset? = null, onApply: () -> Unit) {
        onTrigger(origin, onApply)
    }
}

val LocalThemeReveal = staticCompositionLocalOf<ThemeRevealController?> { null }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun ThemeRevealHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var snapshotBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var revealOrigin by remember { mutableStateOf(Offset.Zero) }
    val revealProgress = remember { Animatable(0f) }
    var isCapturing by remember { mutableStateOf(false) }

    val controller = remember(view, scope) {
        ThemeRevealController { origin, onApply ->
            val w = view.width
            val h = view.height
            val window = view.context.findActivity()?.window
            if (isCapturing || w <= 0 || h <= 0 || window == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                onApply()
                return@ThemeRevealController
            }
            isCapturing = true
            try {
                val loc = IntArray(2)
                view.getLocationInWindow(loc)
                val srcRect = android.graphics.Rect(loc[0], loc[1], loc[0] + w, loc[1] + h)
                val scaledW = (w / 2).coerceAtLeast(1)
                val scaledH = (h / 2).coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(scaledW, scaledH, Bitmap.Config.ARGB_8888)
                PixelCopy.request(
                    window,
                    srcRect,
                    bmp,
                    { result ->
                        isCapturing = false
                        if (result == PixelCopy.SUCCESS) {
                            revealOrigin = origin ?: Offset(w * 0.5f, h * 0.5f)
                            snapshotBitmap = bmp.asImageBitmap()
                            scope.launch {
                                revealProgress.snapTo(0f)
                                onApply()
                                // Let the new palette/wallpaper finish recomposing behind the frozen snapshot
                                repeat(2) { withFrameNanos { } }
                                revealProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = 520,
                                        easing = CubicBezierEasing(0.22f, 0.0f, 0.0f, 1.0f)
                                    )
                                )
                                snapshotBitmap = null
                            }
                        } else {
                            bmp.recycle()
                            onApply()
                        }
                    },
                    Handler(Looper.getMainLooper())
                )
            } catch (_: Throwable) {
                isCapturing = false
                onApply()
            }
        }
    }

    CompositionLocalProvider(LocalThemeReveal provides controller) {
        Box(modifier = modifier.fillMaxSize()) {
            content()

            val snap = snapshotBitmap
            if (snap != null) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                ) {
                    val progress = revealProgress.value.coerceIn(0f, 1f)
                    drawImage(
                        image = snap,
                        dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
                    )
                    if (progress > 0f) {
                        val maxRadius = hypot(
                            max(revealOrigin.x, size.width - revealOrigin.x),
                            max(revealOrigin.y, size.height - revealOrigin.y)
                        ) * 1.12f
                        val radius = (maxRadius * progress).coerceAtLeast(1f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to Color.Black,
                                0.85f to Color.Black,
                                1.0f to Color.Transparent,
                                center = revealOrigin,
                                radius = radius
                            ),
                            radius = radius,
                            center = revealOrigin,
                            blendMode = BlendMode.DstOut
                        )
                    }
                }
            }
        }
    }
}
