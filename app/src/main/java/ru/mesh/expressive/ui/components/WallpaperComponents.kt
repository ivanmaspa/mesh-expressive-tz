package ru.mesh.expressive.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun WallpaperBackground(
    wallpaperPath: String?,
    dimAlpha: Float,
    blurRadius: Float,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    if (wallpaperPath.isNullOrBlank()) return
    val file = remember(wallpaperPath) { File(wallpaperPath) }
    if (!file.exists()) return

    val context = LocalContext.current
    val imageModifier = if (blurRadius > 0f) {
        Modifier
            .fillMaxSize()
            .blur(blurRadius.dp)
    } else {
        Modifier.fillMaxSize()
    }

    val scrimColor = if (isDarkTheme) {
        Color.Black.copy(alpha = dimAlpha.coerceIn(0f, 1f))
    } else {
        Color.White.copy(alpha = (dimAlpha * 0.85f).coerceIn(0f, 1f))
    }

    Box(modifier = modifier.fillMaxSize()) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(file)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = imageModifier
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
        )
    }
}

@Composable
fun WallpaperCropDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onCropped: (String) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var activeFrameW by remember { mutableFloatStateOf(0f) }
    var activeFrameH by remember { mutableFloatStateOf(0f) }
    val cropModes = remember { listOf("CROP" to "Обрезка", "STRETCH" to "Растянуть") }
    var selectedCropMode by remember { mutableStateOf(cropModes.first()) }

    LaunchedEffect(imageUri) {
        isLoading = true
        sourceBitmap = withContext(Dispatchers.IO) {
            decodeSampledBitmap(context, imageUri, maxDim = 3840)
        }
        scale = 1f
        offset = Offset.Zero
        isLoading = false
    }

    val screenAspect = remember(configuration) {
        val w = configuration.screenWidthDp.coerceAtLeast(1).toFloat()
        val h = configuration.screenHeightDp.coerceAtLeast(1).toFloat()
        w / h
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0E0E12)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Отмена",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "Обрезка обоев",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    IconButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        enabled = !isSaving && sourceBitmap != null,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Сбросить",
                            tint = Color.White
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val maxW = constraints.maxWidth.toFloat()
                    val maxH = constraints.maxHeight.toFloat()
                    val frameW: Float
                    val frameH: Float
                    if (maxW / maxH > screenAspect) {
                        frameH = maxH
                        frameW = frameH * screenAspect
                    } else {
                        frameW = maxW
                        frameH = frameW / screenAspect
                    }

                    val frameWidthDp = with(density) { frameW.toDp() }
                    val frameHeightDp = with(density) { frameH.toDp() }
                    activeFrameW = frameW
                    activeFrameH = frameH
                    val bmp = sourceBitmap

                    if (isLoading) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    } else if (bmp == null) {
                        Text(
                            text = "Не удалось загрузить изображение",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    } else {
                        val bmpW = bmp.width.toFloat()
                        val bmpH = bmp.height.toFloat()
                        val baseScale = max(frameW / bmpW, frameH / bmpH)
                        val baseWidthDp = with(density) { (bmpW * baseScale).toDp() }
                        val baseHeightDp = with(density) { (bmpH * baseScale).toDp() }

                        fun clampOffset(candidate: Offset, targetScale: Float): Offset {
                            val maxPanX = ((bmpW * baseScale * targetScale) - frameW).coerceAtLeast(0f) / 2f
                            val maxPanY = ((bmpH * baseScale * targetScale) - frameH).coerceAtLeast(0f) / 2f
                            return Offset(
                                x = candidate.x.coerceIn(-maxPanX, maxPanX),
                                y = candidate.y.coerceIn(-maxPanY, maxPanY)
                            )
                        }

                        val isStretchMode = selectedCropMode.first == "STRETCH"
                        Box(
                            modifier = Modifier
                                .size(frameWidthDp, frameHeightDp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.Black)
                                .then(
                                    if (!isStretchMode) {
                                        Modifier.pointerInput(bmp, frameW, frameH) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                val newScale = (scale * zoom).coerceIn(1f, 5f)
                                                val newOffset = clampOffset(offset + pan, newScale)
                                                scale = newScale
                                                offset = newOffset
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isStretchMode) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .size(baseWidthDp, baseHeightDp)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            translationX = offset.x
                                            translationY = offset.y
                                        }
                                )

                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val lineColor = Color.White.copy(alpha = 0.35f)
                                    val strokePx = 1.dp.toPx()
                                    val thirdW = size.width / 3f
                                    val thirdH = size.height / 3f

                                    for (i in 1..2) {
                                        drawLine(
                                            color = lineColor,
                                            start = Offset(thirdW * i, 0f),
                                            end = Offset(thirdW * i, size.height),
                                            strokeWidth = strokePx
                                        )
                                        drawLine(
                                            color = lineColor,
                                            start = Offset(0f, thirdH * i),
                                            end = Offset(size.width, thirdH * i),
                                            strokeWidth = strokePx
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(
                                        width = 2.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(24.dp)
                                    )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    M3ConnectedButtonGroup(
                        items = cropModes,
                        selectedItem = selectedCropMode,
                        onItemSelected = { selectedCropMode = it },
                        label = { it.second },
                        showCheckmark = true,
                        scrollable = false
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (!isSaving) onDismiss() },
                        enabled = !isSaving,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text(
                            text = "Отмена",
                            color = Color.White
                        )
                    }

                    Button(
                        onClick = {
                            val bmp = sourceBitmap ?: return@Button
                            if (isSaving) return@Button
                            isSaving = true
                            val stretchMode = selectedCropMode.first == "STRETCH"
                            scope.launch {
                                val savedPath = withContext(Dispatchers.IO) {
                                    cropAndSaveWallpaper(
                                        context = context,
                                        bitmap = bmp,
                                        frameW = activeFrameW,
                                        frameH = activeFrameH,
                                        scale = scale,
                                        offset = offset,
                                        stretchToScreen = stretchMode
                                    )
                                }
                                isSaving = false
                                if (savedPath != null) {
                                    onCropped(savedPath)
                                } else {
                                    onDismiss()
                                }
                            }
                        },
                        enabled = !isSaving && sourceBitmap != null,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Применить",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while (max(rawW / sampleSize, rawH / sampleSize) > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }
    } catch (_: Exception) {
        null
    }
}

private fun cropAndSaveWallpaper(
    context: Context,
    bitmap: Bitmap,
    frameW: Float,
    frameH: Float,
    scale: Float,
    offset: Offset,
    stretchToScreen: Boolean = false
): String? {
    return try {
        val safeFrameW = frameW.coerceAtLeast(1f)
        val safeFrameH = frameH.coerceAtLeast(1f)
        val finalBitmap = if (stretchToScreen) {
            val screenAspect = safeFrameW / safeFrameH
            val targetH = max(bitmap.height, 2160).coerceAtMost(3200)
            val targetW = (targetH * screenAspect).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            val bmpW = bitmap.width.toFloat()
            val bmpH = bitmap.height.toFloat()
            val baseScale = max(safeFrameW / bmpW, safeFrameH / bmpH)
            val effectiveScale = baseScale * scale

            val centerBmpX = bmpW / 2f - offset.x / effectiveScale
            val centerBmpY = bmpH / 2f - offset.y / effectiveScale
            val visBmpW = safeFrameW / effectiveScale
            val visBmpH = safeFrameH / effectiveScale

            val cropLeft = (centerBmpX - visBmpW / 2f).roundToInt().coerceIn(0, bitmap.width - 1)
            val cropTop = (centerBmpY - visBmpH / 2f).roundToInt().coerceIn(0, bitmap.height - 1)
            val cropW = visBmpW.roundToInt().coerceIn(1, bitmap.width - cropLeft)
            val cropH = visBmpH.roundToInt().coerceIn(1, bitmap.height - cropTop)

            Bitmap.createBitmap(bitmap, cropLeft, cropTop, cropW, cropH)
        }

        context.filesDir.listFiles { _, name ->
            name.startsWith("custom_wallpaper_") && (name.endsWith(".jpg") || name.endsWith(".png"))
        }?.forEach { oldFile ->
            oldFile.delete()
        }

        val outFile = File(context.filesDir, "custom_wallpaper_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
            finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        if (finalBitmap != bitmap) {
            finalBitmap.recycle()
        }
        outFile.absolutePath
    } catch (_: Exception) {
        null
    }
}
