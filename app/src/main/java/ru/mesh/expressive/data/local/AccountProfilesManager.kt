package ru.mesh.expressive.data.local

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID

data class SavedAccountProfile(
    val slotId: String,
    val displayName: String,
    val className: String,
    val schoolName: String,
    val lastSyncTimestamp: Long = 0L
)

/**
 * Изолированное управление несколькими профилями на одном устройстве (ТЗ п. 8):
 * каждый профиль имеет собственный снимок токенов, локальной БД/кэша, настроек ИИ,
 * фильтра подгрупп и клана.
 */
class AccountProfilesManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val indexPrefs: SharedPreferences =
        appContext.getSharedPreferences("mesh_account_profiles_index", Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        private const val KEY_PROFILES_LIST = "saved_profiles_list"
        private const val KEY_ACTIVE_SLOT = "active_profile_slot_id"
    }

    fun getActiveSlotId(): String {
        val existing = indexPrefs.getString(KEY_ACTIVE_SLOT, null)
        if (!existing.isNullOrBlank()) return existing
        val initial = "slot_default"
        indexPrefs.edit().putString(KEY_ACTIVE_SLOT, initial).apply()
        return initial
    }

    fun getSavedProfiles(): List<SavedAccountProfile> {
        val json = indexPrefs.getString(KEY_PROFILES_LIST, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<SavedAccountProfile>>() {}.type
            gson.fromJson<List<SavedAccountProfile>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveProfilesList(list: List<SavedAccountProfile>) {
        indexPrefs.edit().putString(KEY_PROFILES_LIST, gson.toJson(list)).apply()
    }

    fun registerOrUpdateCurrentProfile(
        displayName: String,
        className: String,
        schoolName: String,
        lastSyncTimestamp: Long
    ) {
        val slotId = getActiveSlotId()
        val cleanName = displayName.trim().ifBlank { "Профиль" }
        val updated = getSavedProfiles().toMutableList()
        val entry = SavedAccountProfile(
            slotId = slotId,
            displayName = cleanName,
            className = className.trim(),
            schoolName = schoolName.trim(),
            lastSyncTimestamp = lastSyncTimestamp
        )
        val idx = updated.indexOfFirst { it.slotId == slotId }
        if (idx >= 0) updated[idx] = entry else updated.add(entry)
        saveProfilesList(updated)
    }

    fun snapshotCurrentSessionToSlot(sessionManager: SessionManager, slotId: String = getActiveSlotId()) {
        val slotPrefs = appContext.getSharedPreferences("mesh_slot_$slotId", Context.MODE_PRIVATE)
        val dump = sessionManager.exportAllEntries()
        val editor = slotPrefs.edit().clear()
        dump.forEach { (k, v) ->
            when (v) {
                is String -> editor.putString(k, v)
                is Int -> editor.putInt(k, v)
                is Long -> editor.putLong(k, v)
                is Float -> editor.putFloat(k, v)
                is Boolean -> editor.putBoolean(k, v)
                is Set<*> -> @Suppress("UNCHECKED_CAST") editor.putStringSet(k, v as Set<String>)
            }
        }
        editor.apply()
    }

    fun restoreSlotToSession(sessionManager: SessionManager, targetSlotId: String) {
        val currentSlot = getActiveSlotId()
        if (currentSlot != targetSlotId) {
            snapshotCurrentSessionToSlot(sessionManager, currentSlot)
        }
        val slotPrefs = appContext.getSharedPreferences("mesh_slot_$targetSlotId", Context.MODE_PRIVATE)
        val entries = slotPrefs.all
        sessionManager.replaceAllEntries(entries)
        indexPrefs.edit().putString(KEY_ACTIVE_SLOT, targetSlotId).apply()
    }

    fun createAndSwitchToNewEmptySlot(sessionManager: SessionManager): String {
        snapshotCurrentSessionToSlot(sessionManager, getActiveSlotId())
        val newSlotId = "slot_${UUID.randomUUID().toString().take(8)}"
        sessionManager.logout()
        indexPrefs.edit().putString(KEY_ACTIVE_SLOT, newSlotId).apply()
        return newSlotId
    }

    fun removeSlot(slotId: String) {
        val updated = getSavedProfiles().filterNot { it.slotId == slotId }
        saveProfilesList(updated)
        runCatching { appContext.deleteSharedPreferences("mesh_slot_$slotId") }
    }
}
