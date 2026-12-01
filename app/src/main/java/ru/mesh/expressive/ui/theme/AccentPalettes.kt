package ru.mesh.expressive.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.concurrent.ConcurrentHashMap

data class AccentPreset(
    val id: String,
    val name: String,
    val seedColor: Color
)

const val ACCENT_MONET_ID = "MONET"
const val ACCENT_WALLPAPER_ID = "WALLPAPER"
const val ACCENT_CUSTOM_ID = "CUSTOM"

val PRESET_ACCENTS: List<AccentPreset> = listOf(
    AccentPreset("INDIGO", "Индиго", Color(0xFF4F5BD5)),
    AccentPreset("COBALT", "Кобальт", Color(0xFF2B6CB0)),
    AccentPreset("CYAN", "Небо", Color(0xFF00838F)),
    AccentPreset("TEAL", "Бирюза", Color(0xFF00796B)),
    AccentPreset("EMERALD", "Изумруд", Color(0xFF1B8A5A)),
    AccentPreset("MINT", "Шалфей", Color(0xFF4F7942)),
    AccentPreset("LIME", "Лайм", Color(0xFF7A8F28)),
    AccentPreset("AMBER", "Янтарь", Color(0xFFC27803)),
    AccentPreset("CORAL", "Коралл", Color(0xFFD95B43)),
    AccentPreset("RUBY", "Рубин", Color(0xFFC62828)),
    AccentPreset("ROSE", "Малина", Color(0xFFC2185B)),
    AccentPreset("SAKURA", "Сакура", Color(0xFFD84B8C)),
    AccentPreset("PLUM", "Слива", Color(0xFF8E24AA)),
    AccentPreset("VIOLET", "Фиалка", Color(0xFF6750A4)),
    AccentPreset("GRAPHITE", "Графит", Color(0xFF546E7A)),
    AccentPreset("MONOCHROME", "Монохром", Color(0xFF757575))
)

private val schemeCache = ConcurrentHashMap<Long, ColorScheme>()

fun generateM3ColorScheme(seedColor: Color, darkTheme: Boolean): ColorScheme {
    val argb = seedColor.toArgb()
    val key = (argb.toLong() shl 1) or (if (darkTheme) 1L else 0L)
    return schemeCache.getOrPut(key) {
        HctColorEngine.generateScheme(seedColor, darkTheme)
    }
}

fun prewarmPresetSchemes() {
    for (preset in PRESET_ACCENTS) {
        generateM3ColorScheme(preset.seedColor, darkTheme = true)
        generateM3ColorScheme(preset.seedColor, darkTheme = false)
    }
}

fun extractWallpaperSeedColor(path: String?): Color? {
    if (path.isNullOrBlank()) return null
    return try {
        val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
        val bmp = BitmapFactory.decodeFile(path, opts) ?: return null
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) {
            bmp.recycle()
            return null
        }
        val hueScores = FloatArray(36)
        val hueRedSum = IntArray(36)
        val hueGreenSum = IntArray(36)
        val hueBlueSum = IntArray(36)
        val hueCount = IntArray(36)
        val hsv = FloatArray(3)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var total = 0

        val stepX = (w / 48).coerceAtLeast(1)
        val stepY = (h / 48).coerceAtLeast(1)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = bmp.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                rSum += r
                gSum += g
                bSum += b
                total++
                android.graphics.Color.RGBToHSV(r, g, b, hsv)
                val sat = hsv[1]
                val valBr = hsv[2]
                if (valBr in 0.14f..0.96f && sat >= 0.18f) {
                    val bin = ((hsv[0] / 10f).toInt()).coerceIn(0, 35)
                    hueScores[bin] += (sat * sat * 2.5f + 0.5f)
                    hueRedSum[bin] += r
                    hueGreenSum[bin] += g
                    hueBlueSum[bin] += b
                    hueCount[bin]++
                }
                x += stepX
            }
            y += stepY
        }
        bmp.recycle()

        var bestBin = -1
        var bestScore = 0f
        for (i in 0 until 36) {
            if (hueScores[i] > bestScore && hueCount[i] > 0) {
                bestScore = hueScores[i]
                bestBin = i
            }
        }
        if (bestBin >= 0) {
            val cnt = hueCount[bestBin]
            Color(
                red = (hueRedSum[bestBin] / cnt).coerceIn(0, 255),
                green = (hueGreenSum[bestBin] / cnt).coerceIn(0, 255),
                blue = (hueBlueSum[bestBin] / cnt).coerceIn(0, 255)
            )
        } else if (total > 0) {
            Color(
                red = (rSum / total).toInt().coerceIn(0, 255),
                green = (gSum / total).toInt().coerceIn(0, 255),
                blue = (bSum / total).toInt().coerceIn(0, 255)
            )
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }
}
