package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentPreset
import com.example.data.model.DarkModePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.vesperDataStore by preferencesDataStore(name = "vesper_ui_prefs")

data class LocalAppearancePrefs(
  val darkModePreset: DarkModePreset = DarkModePreset.LIGHT,
  val accentPreset: AccentPreset = AccentPreset.EMERALD,
  val e2eeDefault: Boolean = true,
)

data class WellbeingPrefs(
  val enabled: Boolean = false,
  val dailyLimitMinutes: Int = 30,
  val usedSecondsToday: Long = 0L,
  val trackedDateKey: String = "",
  val extraMinutesGrantedToday: Int = 0,
  val lockUntilEpochMs: Long = 0L,
) {
  val totalAllowedSeconds: Long
    get() = (dailyLimitMinutes + extraMinutesGrantedToday).coerceAtLeast(1) * 60L

  fun remainingSeconds(todayKey: String = currentDateKey()): Long {
    val effectiveUsed = if (trackedDateKey == todayKey) usedSecondsToday else 0L
    val effectiveExtra = if (trackedDateKey == todayKey) extraMinutesGrantedToday else 0
    val allowed = (dailyLimitMinutes + effectiveExtra).coerceAtLeast(1) * 60L
    return (allowed - effectiveUsed).coerceAtLeast(0L)
  }

  fun effectiveUsedSeconds(todayKey: String = currentDateKey()): Long =
    if (trackedDateKey == todayKey) usedSecondsToday else 0L

  fun effectiveTotalAllowedSeconds(todayKey: String = currentDateKey()): Long {
    val effectiveExtra = if (trackedDateKey == todayKey) extraMinutesGrantedToday else 0
    return (dailyLimitMinutes + effectiveExtra).coerceAtLeast(1) * 60L
  }

  fun isDailyLimitReached(todayKey: String = currentDateKey()): Boolean =
    enabled && effectiveUsedSeconds(todayKey) >= effectiveTotalAllowedSeconds(todayKey)

  fun isManualFocusLocked(nowMs: Long = System.currentTimeMillis()): Boolean =
    lockUntilEpochMs > nowMs

  fun isLocked(nowMs: Long = System.currentTimeMillis(), todayKey: String = currentDateKey(nowMs)): Boolean =
    isDailyLimitReached(todayKey) || isManualFocusLocked(nowMs)

  companion object {
    fun currentDateKey(nowMs: Long = System.currentTimeMillis()): String {
      val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      return fmt.format(Date(nowMs))
    }
  }
}

class ThemePreferencesStore(private val context: Context) {

  val preferences: Flow<LocalAppearancePrefs> =
    context.applicationContext.vesperDataStore.data.map { prefs ->
      val preset = if (prefs[KEY_MIGRATED_WHITE_V1] == true) {
        DarkModePreset.safeValueOf(prefs[KEY_DARK_PRESET])
      } else {
        DarkModePreset.LIGHT
      }
      LocalAppearancePrefs(
        darkModePreset = preset,
        accentPreset = AccentPreset.safeValueOf(prefs[KEY_ACCENT_PRESET]),
        e2eeDefault = prefs[KEY_E2EE_DEFAULT] ?: true,
      )
    }

  val wellbeingPreferences: Flow<WellbeingPrefs> =
    context.applicationContext.vesperDataStore.data.map { prefs ->
      val today = WellbeingPrefs.currentDateKey()
      val storedDate = prefs[KEY_WELLBEING_DATE].orEmpty()
      val sameDay = storedDate == today
      WellbeingPrefs(
        enabled = prefs[KEY_WELLBEING_ENABLED] ?: false,
        dailyLimitMinutes = (prefs[KEY_WELLBEING_LIMIT_MIN] ?: 30).coerceIn(5, 360),
        usedSecondsToday = if (sameDay) (prefs[KEY_WELLBEING_USED_SEC] ?: 0L).coerceAtLeast(0L) else 0L,
        trackedDateKey = if (sameDay) storedDate else today,
        extraMinutesGrantedToday = if (sameDay) (prefs[KEY_WELLBEING_EXTRA_MIN] ?: 0).coerceAtLeast(0) else 0,
        lockUntilEpochMs = prefs[KEY_WELLBEING_LOCK_UNTIL_MS] ?: 0L,
      )
    }

  suspend fun setWellbeingConfig(enabled: Boolean, dailyLimitMinutes: Int) {
    val safeLimit = dailyLimitMinutes.coerceIn(5, 360)
    val today = WellbeingPrefs.currentDateKey()
    context.applicationContext.vesperDataStore.edit { prefs ->
      prefs[KEY_WELLBEING_ENABLED] = enabled
      prefs[KEY_WELLBEING_LIMIT_MIN] = safeLimit
      if (prefs[KEY_WELLBEING_DATE] != today) {
        prefs[KEY_WELLBEING_DATE] = today
        prefs[KEY_WELLBEING_USED_SEC] = 0L
        prefs[KEY_WELLBEING_EXTRA_MIN] = 0
      }
    }
  }

  suspend fun recordActiveUsageSeconds(deltaSeconds: Long, todayKey: String = WellbeingPrefs.currentDateKey()) {
    if (deltaSeconds <= 0L) return
    context.applicationContext.vesperDataStore.edit { prefs ->
      val storedDate = prefs[KEY_WELLBEING_DATE].orEmpty()
      val baseSeconds = if (storedDate == todayKey) {
        (prefs[KEY_WELLBEING_USED_SEC] ?: 0L).coerceAtLeast(0L)
      } else {
        prefs[KEY_WELLBEING_EXTRA_MIN] = 0
        0L
      }
      prefs[KEY_WELLBEING_DATE] = todayKey
      prefs[KEY_WELLBEING_USED_SEC] = baseSeconds + deltaSeconds
    }
  }

  suspend fun activateFocusPause(durationMinutes: Int, nowMs: Long = System.currentTimeMillis()) {
    val safeMinutes = durationMinutes.coerceIn(1, 480)
    context.applicationContext.vesperDataStore.edit { prefs ->
      prefs[KEY_WELLBEING_LOCK_UNTIL_MS] = nowMs + safeMinutes * 60_000L
    }
  }

  suspend fun clearFocusPause() {
    context.applicationContext.vesperDataStore.edit { prefs ->
      prefs[KEY_WELLBEING_LOCK_UNTIL_MS] = 0L
    }
  }

  suspend fun grantExtraMinutesToday(extraMinutes: Int, todayKey: String = WellbeingPrefs.currentDateKey()) {
    val safeExtra = extraMinutes.coerceIn(1, 60)
    context.applicationContext.vesperDataStore.edit { prefs ->
      val storedDate = prefs[KEY_WELLBEING_DATE].orEmpty()
      val currentExtra = if (storedDate == todayKey) {
        (prefs[KEY_WELLBEING_EXTRA_MIN] ?: 0).coerceAtLeast(0)
      } else {
        prefs[KEY_WELLBEING_USED_SEC] = 0L
        0
      }
      prefs[KEY_WELLBEING_DATE] = todayKey
      prefs[KEY_WELLBEING_EXTRA_MIN] = currentExtra + safeExtra
    }
  }

  suspend fun resetTodayUsage(todayKey: String = WellbeingPrefs.currentDateKey()) {
    context.applicationContext.vesperDataStore.edit { prefs ->
      prefs[KEY_WELLBEING_DATE] = todayKey
      prefs[KEY_WELLBEING_USED_SEC] = 0L
      prefs[KEY_WELLBEING_EXTRA_MIN] = 0
      prefs[KEY_WELLBEING_LOCK_UNTIL_MS] = 0L
    }
  }

  suspend fun saveAppearance(darkModePreset: DarkModePreset, accentPreset: AccentPreset) {
    context.applicationContext.vesperDataStore.edit { prefs ->
      prefs[KEY_DARK_PRESET] = darkModePreset.name
      prefs[KEY_ACCENT_PRESET] = accentPreset.name
      prefs[KEY_MIGRATED_WHITE_V1] = true
    }
  }

  suspend fun isWhiteMigrationDone(): Boolean {
    return context.applicationContext.vesperDataStore.data.first()[KEY_MIGRATED_WHITE_V1] == true
  }

  suspend fun markWhiteMigrationDone() {
    context.applicationContext.vesperDataStore.edit { prefs ->
      prefs[KEY_DARK_PRESET] = DarkModePreset.LIGHT.name
      prefs[KEY_MIGRATED_WHITE_V1] = true
    }
  }

  suspend fun saveE2eeDefault(enabled: Boolean) {
    context.applicationContext.vesperDataStore.edit { prefs ->
      prefs[KEY_E2EE_DEFAULT] = enabled
    }
  }

  suspend fun savePendingPhoneNumber(phone: String) {
    context.applicationContext.vesperDataStore.edit { prefs ->
      prefs[KEY_PENDING_PHONE] = phone.trim()
    }
  }

  suspend fun getPendingPhoneNumber(): String {
    return context.applicationContext.vesperDataStore.data.first()[KEY_PENDING_PHONE].orEmpty()
  }

  suspend fun savePendingDisplayName(name: String) {
    context.applicationContext.vesperDataStore.edit { prefs ->
      prefs[KEY_PENDING_NAME] = name.trim()
    }
  }

  suspend fun getPendingDisplayName(): String {
    return context.applicationContext.vesperDataStore.data.first()[KEY_PENDING_NAME].orEmpty()
  }

  val localAffinityScores: Flow<Map<String, Int>> =
    context.applicationContext.vesperDataStore.data.map { prefs ->
      parseAffinityMap(prefs[KEY_LOCAL_AFFINITY].orEmpty())
    }

  suspend fun incrementLocalAffinity(authorUid: String, delta: Int = 1) {
    if (authorUid.isBlank()) return
    context.applicationContext.vesperDataStore.edit { prefs ->
      val current = parseAffinityMap(prefs[KEY_LOCAL_AFFINITY].orEmpty()).toMutableMap()
      val updated = ((current[authorUid] ?: 0) + delta).coerceIn(0, 10_000)
      current[authorUid] = updated
      prefs[KEY_LOCAL_AFFINITY] = current.entries
        .sortedByDescending { it.value }
        .take(50)
        .joinToString(",") { "${it.key}:${it.value}" }
    }
  }

  private fun parseAffinityMap(raw: String): Map<String, Int> {
    if (raw.isBlank()) return emptyMap()
    return raw.split(",").mapNotNull { entry ->
      val parts = entry.split(":", limit = 2)
      if (parts.size == 2) {
        val uid = parts[0].trim()
        val score = parts[1].trim().toIntOrNull()
        if (uid.isNotEmpty() && score != null) uid to score else null
      } else null
    }.toMap()
  }

  companion object {
    private val KEY_DARK_PRESET = stringPreferencesKey("dark_mode_preset")
    private val KEY_ACCENT_PRESET = stringPreferencesKey("accent_preset")
    private val KEY_E2EE_DEFAULT = booleanPreferencesKey("e2ee_default")
    private val KEY_PENDING_PHONE = stringPreferencesKey("pending_phone_number")
    private val KEY_PENDING_NAME = stringPreferencesKey("pending_display_name")
    private val KEY_MIGRATED_WHITE_V1 = booleanPreferencesKey("migrated_white_v1")
    private val KEY_LOCAL_AFFINITY = stringPreferencesKey("local_affinity_scores")
    private val KEY_WELLBEING_ENABLED = booleanPreferencesKey("wellbeing_enabled")
    private val KEY_WELLBEING_LIMIT_MIN = intPreferencesKey("wellbeing_limit_minutes")
    private val KEY_WELLBEING_USED_SEC = longPreferencesKey("wellbeing_used_seconds")
    private val KEY_WELLBEING_DATE = stringPreferencesKey("wellbeing_date_key")
    private val KEY_WELLBEING_EXTRA_MIN = intPreferencesKey("wellbeing_extra_minutes")
    private val KEY_WELLBEING_LOCK_UNTIL_MS = longPreferencesKey("wellbeing_lock_until_ms")
  }
}
