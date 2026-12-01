package ru.mesh.expressive.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Минималистичная геометрическая иконка клана (ТЗ п. 3.2):
 * три человека (два внизу, один по центру выше остальных).
 * Голова — круг, тело — геометрическая фигура с мягкими закруглениями.
 */
@Composable
fun ClanIcon(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
    secondaryTint: Color = tint.copy(alpha = 0.78f)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Два нижних силуэта (слева и справа)
        drawPersonSilhouette(
            centerX = w * 0.25f,
            headCenterY = h * 0.48f,
            headRadius = w * 0.115f,
            bodyTop = h * 0.63f,
            bodyWidth = w * 0.34f,
            bodyHeight = h * 0.29f,
            color = secondaryTint
        )
        drawPersonSilhouette(
            centerX = w * 0.75f,
            headCenterY = h * 0.48f,
            headRadius = w * 0.115f,
            bodyTop = h * 0.63f,
            bodyWidth = w * 0.34f,
            bodyHeight = h * 0.29f,
            color = secondaryTint
        )

        // Центральный верхний силуэт (выше остальных, визуально объединяет группу)
        drawPersonSilhouette(
            centerX = w * 0.50f,
            headCenterY = h * 0.22f,
            headRadius = w * 0.135f,
            bodyTop = h * 0.39f,
            bodyWidth = w * 0.42f,
            bodyHeight = h * 0.36f,
            color = tint
        )
    }
}

private fun DrawScope.drawPersonSilhouette(
    centerX: Float,
    headCenterY: Float,
    headRadius: Float,
    bodyTop: Float,
    bodyWidth: Float,
    bodyHeight: Float,
    color: Color
) {
    // Голова — круг
    drawCircle(
        color = color,
        radius = headRadius,
        center = Offset(centerX, headCenterY)
    )

    // Тело — скруглённая арка/капсула с мягкими закруглениями
    val left = centerX - bodyWidth / 2f
    val right = centerX + bodyWidth / 2f
    val bottom = bodyTop + bodyHeight
    val topRadius = bodyWidth * 0.42f
    val bottomRadius = bodyWidth * 0.22f

    val path = Path().apply {
        moveTo(left + topRadius, bodyTop)
        lineTo(right - topRadius, bodyTop)
        quadraticTo(right, bodyTop, right, bodyTop + topRadius)
        lineTo(right, bottom - bottomRadius)
        quadraticTo(right, bottom, right - bottomRadius, bottom)
        lineTo(left + bottomRadius, bottom)
        quadraticTo(left, bottom, left, bottom - bottomRadius)
        lineTo(left, bodyTop + topRadius)
        quadraticTo(left, bodyTop, left + topRadius, bodyTop)
        close()
    }
    drawPath(path = path, color = color)

    // Мягкая подложка-основание для идеальной читаемости в 16dp
    drawRoundRect(
        color = color,
        topLeft = Offset(left + bodyWidth * 0.06f, bodyTop + bodyHeight * 0.35f),
        size = Size(bodyWidth * 0.88f, bodyHeight * 0.65f),
        cornerRadius = CornerRadius(bottomRadius, bottomRadius)
    )
}

@Preview(showBackground = true)
@Composable
private fun ClanIconPreview() {
    ClanIcon(size = 48.dp, tint = Color(0xFF1F4E79))
}
