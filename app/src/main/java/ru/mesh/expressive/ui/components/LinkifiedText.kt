package ru.mesh.expressive.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.util.LinkUtils

private const val URL_ANNOTATION_TAG = "URL"

@Composable
fun LinkifiedText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    linkColor: Color = MaterialTheme.colorScheme.primary
) {
    val context = LocalContext.current
    val links = remember(text) { LinkUtils.extractLinks(text) }

    if (links.isEmpty()) {
        Text(
            text = text,
            modifier = modifier,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow
        )
        return
    }

    val effectiveLinkColor = remember(linkColor, color) {
        if (color != Color.Unspecified && color.alpha < 1f) {
            linkColor.copy(alpha = (linkColor.alpha * color.alpha).coerceIn(0.4f, 1f))
        } else {
            linkColor
        }
    }

    val annotatedText = remember(text, links, effectiveLinkColor) {
        buildAnnotatedString {
            append(text)
            for (link in links) {
                addStyle(
                    style = SpanStyle(
                        color = effectiveLinkColor,
                        textDecoration = TextDecoration.Underline,
                        fontWeight = FontWeight.Medium
                    ),
                    start = link.start,
                    end = link.end
                )
                addStringAnnotation(
                    tag = URL_ANNOTATION_TAG,
                    annotation = link.targetUrl,
                    start = link.start,
                    end = link.end
                )
            }
        }
    }

    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    Text(
        text = annotatedText,
        modifier = modifier.pointerInput(annotatedText) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val layout = layoutResult ?: return@awaitEachGesture
                val urlAtDown = findUrlAtPosition(layout, annotatedText, down.position)
                    ?: return@awaitEachGesture
                val up = waitForUpOrCancellation()
                if (up != null) {
                    up.consume()
                    val urlAtUp = findUrlAtPosition(layout, annotatedText, up.position) ?: urlAtDown
                    LinkUtils.openUrlInDefaultBrowser(context, urlAtUp)
                }
            }
        },
        style = style,
        color = color,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
        onTextLayout = { layoutResult = it }
    )
}

private fun findUrlAtPosition(
    layout: TextLayoutResult,
    annotated: AnnotatedString,
    position: Offset
): String? {
    val rawOffset = layout.getOffsetForPosition(position)
    if (rawOffset < 0 || rawOffset > annotated.length) return null

    val line = layout.getLineForOffset(rawOffset)
    val lineLeft = layout.getLineLeft(line)
    val lineRight = layout.getLineRight(line)
    val lineTop = layout.getLineTop(line)
    val lineBottom = layout.getLineBottom(line)
    if (position.x < lineLeft || position.x > lineRight ||
        position.y < lineTop || position.y > lineBottom
    ) {
        return null
    }

    val annotations = annotated.getStringAnnotations(URL_ANNOTATION_TAG, 0, annotated.length)
    return annotations.firstOrNull { ann ->
        if (rawOffset in ann.start until ann.end) {
            true
        } else if (rawOffset == ann.end && rawOffset > ann.start) {
            val lastCharBox = layout.getBoundingBox(ann.end - 1)
            position.x >= lastCharBox.left && position.x <= lastCharBox.right + 6f &&
                position.y >= lastCharBox.top && position.y <= lastCharBox.bottom
        } else {
            false
        }
    }?.item
}

@Preview(showBackground = true)
@Composable
private fun LinkifiedTextPreview() {
    MeshExpressiveTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            LinkifiedText(
                text = "Выполнить задания ВПР, вариант 3 (задания 1, 2, 5, 6, 8-13; https://gordeevaln.ru/training/29492 )",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
