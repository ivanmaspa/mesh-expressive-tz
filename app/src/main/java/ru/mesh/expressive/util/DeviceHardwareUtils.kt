package ru.mesh.expressive.util

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.util.Locale

object DeviceHardwareUtils {

    /**
     * Проверяет, является ли устройство устройством Apple (iOS / iPadOS / macOS).
     * На устройствах Apple эффект Liquid Glass временно заблокирован.
     */
    fun isAppleDevice(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.ROOT)
        val model = Build.MODEL.orEmpty().lowercase(Locale.ROOT)
        val osName = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT)
        return manufacturer.contains("apple") ||
            brand.contains("apple") ||
            model.contains("iphone") ||
            model.contains("ipad") ||
            osName.contains("ios") ||
            osName.contains("darwin")
    }

    /**
     * Возвращает название SoC устройства (если доступно на Android 12+ или через системные свойства).
     */
    fun getSocModelName(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val socModel = Build.SOC_MODEL
            if (!socModel.isNullOrBlank() && socModel != Build.UNKNOWN) {
                return socModel.trim()
            }
        }
        val propSoc = getSystemProperty("ro.soc.model")
            .ifBlank { getSystemProperty("ro.hardware.chipname") }
            .ifBlank { getSystemProperty("ro.board.platform") }
        if (propSoc.isNotBlank()) return propSoc.trim()
        return Build.HARDWARE.orEmpty().ifBlank { Build.BOARD.orEmpty() }
    }

    /**
     * Возвращает true для процессоров Qualcomm Snapdragon 8 Gen 1 (SM8450) и выше:
     * 8 Gen 1 (SM8450), 8+ Gen 1 (SM8475), 8 Gen 2 (SM8550), 8s Gen 3 (SM8635),
     * 8 Gen 3 (SM8650), 8 Elite / 8 Gen 4 (SM8750), SM8850 и последующих поколений.
     */
    fun isSnapdragon8Gen1OrHigher(): Boolean {
        if (isAppleDevice()) return false

        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Build.SOC_MODEL.orEmpty())
                add(Build.SOC_MANUFACTURER.orEmpty())
            }
            add(getSystemProperty("ro.soc.model"))
            add(getSystemProperty("ro.soc.manufacturer"))
            add(getSystemProperty("ro.board.platform"))
            add(getSystemProperty("ro.hardware.chipname"))
            add(Build.HARDWARE.orEmpty())
            add(Build.BOARD.orEmpty())
        }.joinToString(" ").uppercase(Locale.ROOT)

        // Модели SM8450 (8 Gen 1) .. SM8999, SM9xxx
        val smMatch = Regex("""SM(\d{4})""").find(candidates)
        if (smMatch != null) {
            val code = smMatch.groupValues[1].toIntOrNull() ?: 0
            if (code >= 8450) return true
        }

        // Известные кодовые имена платформ Qualcomm 8 Gen 1+
        val highEndPlatforms = listOf(
            "TARO",       // Snapdragon 8 Gen 1 / 8+ Gen 1
            "KALAMA",     // Snapdragon 8 Gen 2
            "PINEAPPLE",  // Snapdragon 8 Gen 3
            "CLIFFS",     // Snapdragon 8s Gen 3 / 7+ Gen 3
            "SUN",        // Snapdragon 8 Elite
            "PAKALA",     // Snapdragon 8 Elite
            "CANOE",      // Snapdragon 8 Elite Gen 2 / next-gen
            "SNAPDRAGON 8 GEN",
            "SNAPDRAGON 8 ELITE",
            "SNAPDRAGON 8S GEN"
        )
        return highEndPlatforms.any { candidates.contains(it) }
    }

    /**
     * Общий объём оперативной памяти устройства в мегабайтах.
     */
    fun getTotalRamMb(context: Context): Long {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            memInfo.totalMem / (1024L * 1024L)
        } catch (_: Exception) {
            4096L
        }
    }

    /**
     * Доступная оперативная память в мегабайтах.
     */
    fun getAvailableRamMb(context: Context): Long {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            memInfo.availMem / (1024L * 1024L)
        } catch (_: Exception) {
            1024L
        }
    }

    private fun getSystemProperty(key: String): String {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java)
            (method.invoke(null, key) as? String).orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}
