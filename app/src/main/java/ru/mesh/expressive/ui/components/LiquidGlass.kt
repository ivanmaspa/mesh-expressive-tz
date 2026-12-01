package ru.mesh.expressive.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ru.mesh.expressive.util.DeviceHardwareUtils

/**
 * CompositionLocal, управляющий активностью эффекта Liquid Glass.
 * Автоматически включается на Snapdragon 8 Gen 1+ (или вручную в настройках),
 * заблокирован на устройствах Apple.
 */
val LocalLiquidGlassEnabled = compositionLocalOf { false }

/**
 * AGSL-шейдер (Android 13+, API 33+) для эффекта Liquid Glass в полном разрешении:
 * - SDF скруглённой капсулы
 * - Краевое преломление (refraction) и лёгкая дисперсия
 * - Спекулярный блик по контуру (Fresnel highlight)
 * Основано на open-source подходах (PrismalAGSL / AndroidLiquidGlass).
 */
private const val LIQUID_GLASS_AGSL = """
    uniform shader content;
    uniform float2 size;
    uniform float cornerRadius;
    uniform float refractionStrength;
    uniform float isDark;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 fragCoord) {
        float2 safeSize = max(size, float2(1.0, 1.0));
        float2 halfSize = safeSize * 0.5;
        float2 p = fragCoord - halfSize;
        float r = min(cornerRadius, min(halfSize.x, halfSize.y));

        float d = sdRoundedBox(p, halfSize, r);
        float edgeDist = clamp(-d / max(r, 1.0), 0.0, 1.0);

        // Вектор нормали к краю для оптического преломления
        float2 dir = length(p) > 0.001 ? normalize(p) : float2(0.0, 0.0);
        float lensCurve = pow(1.0 - edgeDist, 2.4);
        float2 offset = dir * lensCurve * refractionStrength;

        // Хроматическая дисперсия (лёгкое разделение R/G/B по краю линзы)
        float2 uvBase = clamp(fragCoord - offset, float2(0.0), safeSize - float2(1.0));
        float2 uvR = clamp(fragCoord - offset * 1.15, float2(0.0), safeSize - float2(1.0));
        float2 uvB = clamp(fragCoord - offset * 0.85, float2(0.0), safeSize - float2(1.0));

        half4 colBase = content.eval(uvBase);
        half rCh = content.eval(uvR).r;
        half bCh = content.eval(uvB).b;
        half4 refracted = half4(rCh, colBase.g, bCh, colBase.a);

        // Спекулярный блик (Fresnel rim)
        float rim = smoothstep(0.0, 0.22, 1.0 - edgeDist) * (1.0 - smoothstep(0.22, 0.55, 1.0 - edgeDist));
        float topLight = clamp((-p.y / max(halfSize.y, 1.0)) * 0.5 + 0.5, 0.0, 1.0);
        float specular = rim * (0.12 + 0.20 * topLight) * (isDark > 0.5 ? 0.85 : 1.15);

        half3 tint = isDark > 0.5 ? half3(0.92, 0.95, 1.0) : half3(1.0, 1.0, 1.0);
        half3 finalRgb = clamp(refracted.rgb + tint * half3(specular), half3(0.0), half3(1.0));
        return half4(finalRgb, refracted.a);
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createLiquidGlassRenderEffect(
    width: Float,
    height: Float,
    cornerRadiusPx: Float,
    blurRadiusPx: Float,
    refractionPx: Float,
    isDark: Boolean
): RenderEffect {
    val blurEffect = RenderEffect.createBlurEffect(
        blurRadiusPx,
        blurRadiusPx,
        Shader.TileMode.CLAMP
    )
    return try {
        val shader = RuntimeShader(LIQUID_GLASS_AGSL).apply {
            setFloatUniform("size", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
            setFloatUniform("cornerRadius", cornerRadiusPx.coerceAtLeast(1f))
            setFloatUniform("refractionStrength", refractionPx)
            setFloatUniform("isDark", if (isDark) 1f else 0f)
        }
        val shaderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        RenderEffect.createChainEffect(shaderEffect, blurEffect)
    } catch (_: Throwable) {
        blurEffect
    }
}

/**
 * Контейнер с эффектом Liquid Glass для плавающих элементов управления (нижний док, строка поиска, плавающие панели).
 * Рисует стеклянную подложку в отдельном слое в полном разрешении (без урезания разрешения),
 * сохраняя 100% чёткость текста и иконок поверх.
 */
@Composable
fun LiquidGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    enabled: Boolean = LocalLiquidGlassEnabled.current,
    tintColor: Color,
    fallbackColor: Color = tintColor,
    shadowElevation: Dp = 8.dp,
    blurRadiusDp: Dp = 20.dp,
    cornerRadiusDp: Dp = 28.dp,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val isGlassActive = enabled && !DeviceHardwareUtils.isAppleDevice()
    val isDark = isSystemInDarkTheme()
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val glassBackgroundBrush = remember(isDark, tintColor, isGlassActive) {
        if (isGlassActive) {
            Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(
                        tintColor.copy(alpha = 0.62f),
                        tintColor.copy(alpha = 0.48f),
                        tintColor.copy(alpha = 0.56f)
                    )
                } else {
                    listOf(
                        tintColor.copy(alpha = 0.78f),
                        tintColor.copy(alpha = 0.64f),
                        tintColor.copy(alpha = 0.72f)
                    )
                }
            )
        } else {
            Brush.verticalGradient(listOf(fallbackColor, fallbackColor))
        }
    }

    val specularBorder = remember(isDark, isGlassActive) {
        if (isGlassActive) {
            BorderStroke(
                width = borderWidth,
                brush = Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.20f)
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = 0.92f),
                            Color.White.copy(alpha = 0.38f),
                            Color.Black.copy(alpha = 0.08f)
                        )
                    }
                )
            )
        } else {
            BorderStroke(
                width = 0.5.dp,
                color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
            )
        }
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (isGlassActive) shadowElevation else 4.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f)
            )
            .clip(shape)
            .onSizeChanged { boxSize = it }
    ) {
        // Нижний слой — чистое стекло/шейдер без размытия дочерних иконок и текста
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    if (isGlassActive && boxSize.width > 0 && boxSize.height > 0) {
                        val blurPx = blurRadiusDp.toPx().coerceAtLeast(1f)
                        val cornerPx = cornerRadiusDp.toPx().coerceAtLeast(1f)
                        val refractionPx = 10.dp.toPx()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            renderEffect = createLiquidGlassRenderEffect(
                                width = boxSize.width.toFloat(),
                                height = boxSize.height.toFloat(),
                                cornerRadiusPx = cornerPx,
                                blurRadiusPx = blurPx,
                                refractionPx = refractionPx,
                                isDark = isDark
                            ).asComposeRenderEffect()
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            renderEffect = RenderEffect.createBlurEffect(
                                blurPx,
                                blurPx,
                                Shader.TileMode.CLAMP
                            ).asComposeRenderEffect()
                        }
                    }
                }
                .background(glassBackgroundBrush)
                .border(specularBorder, shape)
        )

        // Верхний слой — чёткий контент (иконки, подписи, кнопки)
        content()
    }
}
