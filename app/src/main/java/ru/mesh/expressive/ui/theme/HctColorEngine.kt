package ru.mesh.expressive.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin implementation of Google Material Color Utilities (CAM16 + HCT + TonalPalette + SchemeTonalSpot).
 * Ensures perceptually uniform hues across all luminance tones without CIELAB hue-skew or muddy dark surfaces.
 */
object HctColorEngine {

    private val SRGB_TO_XYZ = arrayOf(
        doubleArrayOf(0.41233895, 0.35762064, 0.18051042),
        doubleArrayOf(0.2126, 0.7152, 0.0722),
        doubleArrayOf(0.01932141, 0.11916382, 0.95034478)
    )

    private val XYZ_TO_SRGB = arrayOf(
        doubleArrayOf(3.2413774792388685, -1.5376652402851851, -0.49885366846268053),
        doubleArrayOf(-0.9691452513005321, 1.8758853451067872, 0.04156585616912061),
        doubleArrayOf(0.05562093689691305, -0.20395524564742123, 1.0571799111220335)
    )

    private val WHITE_POINT_D65 = doubleArrayOf(95.047, 100.0, 108.883)

    // Standard sRGB ViewingConditions (Y_b = ~18.4, L_A = ~11.72)
    private const val VC_N = 0.18418651851244416
    private const val VC_AW = 29.980997194447333
    private const val VC_NBB = 1.0169191804458755
    private const val VC_NCB = 1.0169191804458755
    private const val VC_C = 0.69
    private const val VC_NC = 1.0
    private const val VC_FL = 0.3884814537800353
    private const val VC_FL_ROOT = 0.7894826179304937
    private const val VC_Z = 1.909169568483652
    private val VC_RGB_D = doubleArrayOf(1.02117770275752, 0.9863077294280124, 0.9339605082802299)

    private fun linearized(rgbComponent: Int): Double {
        val normalized = rgbComponent / 255.0
        return if (normalized <= 0.040449936) {
            normalized / 12.92 * 100.0
        } else {
            ((normalized + 0.055) / 1.055).pow(2.4) * 100.0
        }
    }

    private fun delinearized(rgbComponent: Double): Int {
        val normalized = rgbComponent / 100.0
        val delinearized = if (normalized <= 0.0031308) {
            normalized * 12.92
        } else {
            1.055 * normalized.pow(1.0 / 2.4) - 0.055
        }
        return (delinearized * 255.0).roundToInt().coerceIn(0, 255)
    }

    private fun labF(t: Double): Double {
        val e = 216.0 / 24389.0
        val kappa = 24389.0 / 27.0
        return if (t > e) cbrt(t) else (kappa * t + 16.0) / 116.0
    }

    private fun labInvf(ft: Double): Double {
        val e = 216.0 / 24389.0
        val kappa = 24389.0 / 27.0
        val ft3 = ft * ft * ft
        return if (ft3 > e) ft3 else (116.0 * ft - 16.0) / kappa
    }

    private fun yFromLstar(lstar: Double): Double =
        100.0 * labInvf((lstar + 16.0) / 116.0)

    private fun lstarFromY(y: Double): Double =
        116.0 * labF(y / 100.0) - 16.0

    private fun argbFromLinrgb(r: Double, g: Double, b: Double): Int {
        val ri = delinearized(r)
        val gi = delinearized(g)
        val bi = delinearized(b)
        return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
    }

    private fun sanitizeDegreesDouble(degrees: Double): Double {
        var d = degrees % 360.0
        if (d < 0.0) d += 360.0
        return d
    }

    data class Cam16Hct(val hue: Double, val chroma: Double, val tone: Double)

    fun colorToHct(color: Color): Cam16Hct {
        val r = linearized((color.red * 255.0).roundToInt().coerceIn(0, 255))
        val g = linearized((color.green * 255.0).roundToInt().coerceIn(0, 255))
        val b = linearized((color.blue * 255.0).roundToInt().coerceIn(0, 255))

        val x = SRGB_TO_XYZ[0][0] * r + SRGB_TO_XYZ[0][1] * g + SRGB_TO_XYZ[0][2] * b
        val y = SRGB_TO_XYZ[1][0] * r + SRGB_TO_XYZ[1][1] * g + SRGB_TO_XYZ[1][2] * b
        val z = SRGB_TO_XYZ[2][0] * r + SRGB_TO_XYZ[2][1] * g + SRGB_TO_XYZ[2][2] * b

        val rT = 0.401288 * x + 0.650173 * y - 0.051461 * z
        val gT = -0.250268 * x + 1.204414 * y + 0.045854 * z
        val bT = -0.002079 * x + 0.048952 * y + 0.953127 * z

        val rD = VC_RGB_D[0] * rT
        val gD = VC_RGB_D[1] * gT
        val bD = VC_RGB_D[2] * bT

        val rAF = (VC_FL * abs(rD) / 100.0).pow(0.42)
        val gAF = (VC_FL * abs(gD) / 100.0).pow(0.42)
        val bAF = (VC_FL * abs(bD) / 100.0).pow(0.42)

        val rA = sign(rD) * 400.0 * rAF / (rAF + 27.13)
        val gA = sign(gD) * 400.0 * gAF / (gAF + 27.13)
        val bA = sign(bD) * 400.0 * bAF / (bAF + 27.13)

        val a = (11.0 * rA + -12.0 * gA + bA) / 11.0
        val bCam = (rA + gA - 2.0 * bA) / 9.0
        val u = (20.0 * rA + 20.0 * gA + 21.0 * bA) / 20.0
        val p2 = (40.0 * rA + 20.0 * gA + bA) / 20.0

        val atanRad = atan2(bCam, a)
        val atanDeg = atanRad * 180.0 / PI
        val hue = sanitizeDegreesDouble(atanDeg)

        val ac = p2 * VC_NBB
        val j = 100.0 * (ac / VC_AW).pow(VC_C * VC_Z)

        val huePrime = if (hue < 20.14) hue + 360.0 else hue
        val eHue = 0.25 * (cos(huePrime * PI / 180.0 + 2.0) + 3.8)
        val p1 = (50000.0 / 13.0) * eHue * VC_NC * VC_NCB
        val t = p1 * hypot(a, bCam) / (u + 0.305)
        val alpha = (1.64 - 0.29.pow(VC_N)).pow(0.73) * t.pow(0.9)
        val chroma = alpha * sqrt(j / 100.0)
        val tone = lstarFromY(y)
        return Cam16Hct(hue, chroma, tone)
    }

    private fun cam16FromJch(j: Double, c: Double, h: Double): Int {
        if (c <= 0.0001 || j <= 0.0001) {
            val y = 100.0 * (j / 100.0).pow(1.0 / (VC_C * VC_Z)) // approx
            val lstar = lstarFromY(y)
            val lin = yFromLstar(lstar)
            return argbFromLinrgb(lin, lin, lin)
        }
        val alpha = c / sqrt(j / 100.0)
        val t = (alpha / (1.64 - 0.29.pow(VC_N)).pow(0.73)).pow(1.0 / 0.9)
        val hRad = h * PI / 180.0
        val eHue = 0.25 * (cos(hRad + 2.0) + 3.8)
        val ac = VC_AW * (j / 100.0).pow(1.0 / VC_C / VC_Z)
        val p1 = eHue * (50000.0 / 13.0) * VC_NC * VC_NCB
        val p2 = ac / VC_NBB
        val hSin = sin(hRad)
        val hCos = cos(hRad)
        val gamma = 23.0 * (p2 + 0.305) * t / (23.0 * p1 + 11.0 * t * hCos + 108.0 * t * hSin)
        val a = gamma * hCos
        val b = gamma * hSin
        val rA = (460.0 * p2 + 451.0 * a + 288.0 * b) / 1403.0
        val gA = (460.0 * p2 - 891.0 * a - 261.0 * b) / 1403.0
        val bA = (460.0 * p2 - 220.0 * a - 6300.0 * b) / 1403.0

        fun invComp(xA: Double, d: Double): Double {
            val base = max(0.0, (27.13 * abs(xA)) / (400.0 - abs(xA)))
            return sign(xA) * (100.0 / VC_FL) * base.pow(1.0 / 0.42) / d
        }

        val rF = invComp(rA, VC_RGB_D[0])
        val gF = invComp(gA, VC_RGB_D[1])
        val bF = invComp(bA, VC_RGB_D[2])

        val x = 1.86206786 * rF - 1.01125463 * gF + 0.14918677 * bF
        val y = 0.38752654 * rF + 0.62144744 * gF - 0.00897398 * bF
        val z = -0.01584150 * rF - 0.03412294 * gF + 1.04996444 * bF

        val rL = XYZ_TO_SRGB[0][0] * x + XYZ_TO_SRGB[0][1] * y + XYZ_TO_SRGB[0][2] * z
        val gL = XYZ_TO_SRGB[1][0] * x + XYZ_TO_SRGB[1][1] * y + XYZ_TO_SRGB[1][2] * z
        val bL = XYZ_TO_SRGB[2][0] * x + XYZ_TO_SRGB[2][1] * y + XYZ_TO_SRGB[2][2] * z

        if (rL !in -0.01..100.01 || gL !in -0.01..100.01 || bL !in -0.01..100.01) {
            return -1
        }
        return argbFromLinrgb(rL.coerceIn(0.0, 100.0), gL.coerceIn(0.0, 100.0), bL.coerceIn(0.0, 100.0))
    }

    /**
     * Solves exact sRGB ARGB color for HCT(hue, chroma, tone) via J-bisection + chroma fallback.
     */
    fun solveColor(hueDeg: Double, chroma: Double, tone: Double): Color {
        if (tone <= 0.0001) return Color.Black
        if (tone >= 99.9999) return Color.White
        if (chroma <= 0.0001) {
            val y = yFromLstar(tone)
            return Color(argbFromLinrgb(y, y, y))
        }

        val hue = sanitizeDegreesDouble(hueDeg)
        var targetChroma = chroma
        val targetY = yFromLstar(tone)

        // Try exact chroma, then binary-search max in-gamut chroma if out of sRGB gamut
        fun findByJ(c: Double): Color? {
            var lowJ = 0.0
            var highJ = 100.0
            var bestColor: Color? = null
            var bestDiff = Double.MAX_VALUE
            for (step in 0 until 22) {
                val midJ = (lowJ + highJ) * 0.5
                val argb = cam16FromJch(midJ, c, hue)
                if (argb != -1) {
                    val cCandidate = Color(argb)
                    val r = linearized((cCandidate.red * 255.0).roundToInt().coerceIn(0, 255))
                    val g = linearized((cCandidate.green * 255.0).roundToInt().coerceIn(0, 255))
                    val b = linearized((cCandidate.blue * 255.0).roundToInt().coerceIn(0, 255))
                    val candY = SRGB_TO_XYZ[1][0] * r + SRGB_TO_XYZ[1][1] * g + SRGB_TO_XYZ[1][2] * b
                    val diff = abs(candY - targetY)
                    if (diff < bestDiff) {
                        bestDiff = diff
                        bestColor = cCandidate
                    }
                    if (candY < targetY) {
                        lowJ = midJ
                    } else {
                        highJ = midJ
                    }
                } else {
                    // Out of gamut for this J; move J toward mid-tone or reduce chroma
                    if (tone > 50.0) lowJ = midJ else highJ = midJ
                }
            }
            return if (bestColor != null && bestDiff < 0.8) bestColor else null
        }

        findByJ(targetChroma)?.let { return it }

        var loC = 0.0
        var hiC = targetChroma
        var fallback: Color? = null
        repeat(14) {
            val midC = (loC + hiC) * 0.5
            val attempt = findByJ(midC)
            if (attempt != null) {
                fallback = attempt
                loC = midC
            } else {
                hiC = midC
            }
        }
        if (fallback != null) return fallback!!

        val y = yFromLstar(tone)
        return Color(argbFromLinrgb(y, y, y))
    }

    /**
     * Generates a clean Google Material 3 Expressive / TonalSpot ColorScheme from any seed Color.
     */
    fun generateScheme(seedColor: Color, darkTheme: Boolean): ColorScheme {
        val hct = colorToHct(seedColor)
        val hue = hct.hue
        val isMonochrome = hct.chroma < 3.0

        val primaryChroma = if (isMonochrome) 0.0 else hct.chroma.coerceIn(32.0, 44.0)
        val secondaryChroma = if (isMonochrome) 0.0 else 16.0
        val tertiaryHue = sanitizeDegreesDouble(hue + 60.0)
        val tertiaryChroma = if (isMonochrome) 0.0 else 24.0
        val neutralChroma = if (isMonochrome) 0.0 else 5.0
        val neutralVariantChroma = if (isMonochrome) 0.0 else 8.0

        return if (darkTheme) {
            darkColorScheme(
                primary = solveColor(hue, primaryChroma, 80.0),
                onPrimary = solveColor(hue, primaryChroma, 20.0),
                primaryContainer = solveColor(hue, primaryChroma, 30.0),
                onPrimaryContainer = solveColor(hue, primaryChroma, 90.0),
                secondary = solveColor(hue, secondaryChroma, 80.0),
                onSecondary = solveColor(hue, secondaryChroma, 20.0),
                secondaryContainer = solveColor(hue, secondaryChroma, 30.0),
                onSecondaryContainer = solveColor(hue, secondaryChroma, 90.0),
                tertiary = solveColor(tertiaryHue, tertiaryChroma, 80.0),
                onTertiary = solveColor(tertiaryHue, tertiaryChroma, 20.0),
                tertiaryContainer = solveColor(tertiaryHue, tertiaryChroma, 30.0),
                onTertiaryContainer = solveColor(tertiaryHue, tertiaryChroma, 90.0),
                background = solveColor(hue, neutralChroma, 6.0),
                onBackground = solveColor(hue, neutralChroma, 90.0),
                surface = solveColor(hue, neutralChroma, 6.0),
                onSurface = solveColor(hue, neutralChroma, 90.0),
                surfaceVariant = solveColor(hue, neutralVariantChroma, 30.0),
                onSurfaceVariant = solveColor(hue, neutralVariantChroma, 80.0),
                surfaceContainerLowest = solveColor(hue, neutralChroma, 4.0),
                surfaceContainerLow = solveColor(hue, neutralChroma, 10.0),
                surfaceContainer = solveColor(hue, neutralChroma, 12.0),
                surfaceContainerHigh = solveColor(hue, neutralChroma, 17.0),
                surfaceContainerHighest = solveColor(hue, neutralChroma, 22.0),
                outline = solveColor(hue, neutralVariantChroma, 60.0),
                outlineVariant = solveColor(hue, neutralVariantChroma, 30.0)
            )
        } else {
            lightColorScheme(
                primary = solveColor(hue, primaryChroma, 40.0),
                onPrimary = solveColor(hue, primaryChroma, 100.0),
                primaryContainer = solveColor(hue, primaryChroma, 90.0),
                onPrimaryContainer = solveColor(hue, primaryChroma, 10.0),
                secondary = solveColor(hue, secondaryChroma, 40.0),
                onSecondary = solveColor(hue, secondaryChroma, 100.0),
                secondaryContainer = solveColor(hue, secondaryChroma, 90.0),
                onSecondaryContainer = solveColor(hue, secondaryChroma, 10.0),
                tertiary = solveColor(tertiaryHue, tertiaryChroma, 40.0),
                onTertiary = solveColor(tertiaryHue, tertiaryChroma, 100.0),
                tertiaryContainer = solveColor(tertiaryHue, tertiaryChroma, 90.0),
                onTertiaryContainer = solveColor(tertiaryHue, tertiaryChroma, 10.0),
                background = solveColor(hue, neutralChroma, 98.0),
                onBackground = solveColor(hue, neutralChroma, 10.0),
                surface = solveColor(hue, neutralChroma, 98.0),
                onSurface = solveColor(hue, neutralChroma, 10.0),
                surfaceVariant = solveColor(hue, neutralVariantChroma, 90.0),
                onSurfaceVariant = solveColor(hue, neutralVariantChroma, 30.0),
                surfaceContainerLowest = solveColor(hue, neutralChroma, 100.0),
                surfaceContainerLow = solveColor(hue, neutralChroma, 96.0),
                surfaceContainer = solveColor(hue, neutralChroma, 94.0),
                surfaceContainerHigh = solveColor(hue, neutralChroma, 92.0),
                surfaceContainerHighest = solveColor(hue, neutralChroma, 90.0),
                outline = solveColor(hue, neutralVariantChroma, 50.0),
                outlineVariant = solveColor(hue, neutralVariantChroma, 80.0)
            )
        }
    }
}
