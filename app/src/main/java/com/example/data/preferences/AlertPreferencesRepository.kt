package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.alertDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "altinova_ruzgar_prefs"
)

data class AlertPreferences(
  val stormThresholdKnots: Float = 15f,
  val notificationsEnabled: Boolean = true,
  val includeGustsInAlert: Boolean = true,
  val darkThemeEnabled: Boolean = true,
  val autoRefreshEnabled: Boolean = true,
  val autoRefreshMinutes: Int = 5,
  val customAriLat: Double? = null,
  val customAriLon: Double? = null,
  val alarmSoundEnabled: Boolean = true,
  val advanceAlertHours: Int = 1,
  val alarmSoundId: String = "bridge",
  val coatingAlertsEnabled: Boolean = true,
  val steelTempOffsetC: Double = 0.0,
  val coatingBrandId: String = "jotun",
  val coatingProfileId: String = "standard_epoxy",
  val coatingMethodId: String = "airless",
  val coatingClassId: String = "tl",
)

class AlertPreferencesRepository(private val context: Context) {
  private object Keys {
    val STORM_THRESHOLD = floatPreferencesKey("storm_threshold_knots")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    val INCLUDE_GUSTS = booleanPreferencesKey("include_gusts_alert")
    val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
    val AUTO_REFRESH_ENABLED = booleanPreferencesKey("auto_refresh_enabled")
    val AUTO_REFRESH_MIN = intPreferencesKey("auto_refresh_minutes")
    val CUSTOM_ARI_LAT = doublePreferencesKey("custom_ari_lat")
    val CUSTOM_ARI_LON = doublePreferencesKey("custom_ari_lon")
    val ALARM_SOUND_ENABLED = booleanPreferencesKey("alarm_sound_enabled")
    val ADVANCE_ALERT_HOURS = intPreferencesKey("advance_alert_hours")
    val ALARM_SOUND_ID = androidx.datastore.preferences.core.stringPreferencesKey("alarm_sound_id")
    val COATING_ALERTS_ENABLED = booleanPreferencesKey("coating_alerts_enabled")
    val STEEL_TEMP_OFFSET = doublePreferencesKey("steel_temp_offset_c")
    val COATING_BRAND_ID = androidx.datastore.preferences.core.stringPreferencesKey("coating_brand_id")
    val COATING_PROFILE_ID = androidx.datastore.preferences.core.stringPreferencesKey("coating_profile_id")
    val COATING_METHOD_ID = androidx.datastore.preferences.core.stringPreferencesKey("coating_method_id")
    val COATING_CLASS_ID = androidx.datastore.preferences.core.stringPreferencesKey("coating_class_id")
  }

  val preferencesFlow: Flow<AlertPreferences> = context.alertDataStore.data.map { prefs ->
    AlertPreferences(
      stormThresholdKnots = prefs[Keys.STORM_THRESHOLD] ?: 15f,
      notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
      includeGustsInAlert = prefs[Keys.INCLUDE_GUSTS] ?: true,
      darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
      autoRefreshEnabled = prefs[Keys.AUTO_REFRESH_ENABLED] ?: true,
      autoRefreshMinutes = prefs[Keys.AUTO_REFRESH_MIN] ?: 5,
      customAriLat = prefs[Keys.CUSTOM_ARI_LAT],
      customAriLon = prefs[Keys.CUSTOM_ARI_LON],
      alarmSoundEnabled = prefs[Keys.ALARM_SOUND_ENABLED] ?: true,
      advanceAlertHours = (prefs[Keys.ADVANCE_ALERT_HOURS] ?: 1).coerceIn(1, 3),
      alarmSoundId = prefs[Keys.ALARM_SOUND_ID] ?: "bridge",
      coatingAlertsEnabled = prefs[Keys.COATING_ALERTS_ENABLED] ?: true,
      steelTempOffsetC = (prefs[Keys.STEEL_TEMP_OFFSET] ?: 0.0).coerceIn(-4.0, 10.0),
      coatingBrandId = prefs[Keys.COATING_BRAND_ID] ?: "jotun",
      coatingProfileId = prefs[Keys.COATING_PROFILE_ID] ?: "standard_epoxy",
      coatingMethodId = prefs[Keys.COATING_METHOD_ID] ?: "airless",
      coatingClassId = prefs[Keys.COATING_CLASS_ID] ?: "tl",
    )
  }

  suspend fun setStormThreshold(knots: Float) {
    context.alertDataStore.edit { it[Keys.STORM_THRESHOLD] = knots.coerceIn(5f, 35f) }
  }

  suspend fun setNotificationsEnabled(enabled: Boolean) {
    context.alertDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
  }

  suspend fun setIncludeGustsInAlert(include: Boolean) {
    context.alertDataStore.edit { it[Keys.INCLUDE_GUSTS] = include }
  }

  suspend fun setDarkThemeEnabled(enabled: Boolean) {
    context.alertDataStore.edit { it[Keys.DARK_THEME] = enabled }
  }

  suspend fun setAutoRefreshEnabled(enabled: Boolean) {
    context.alertDataStore.edit { it[Keys.AUTO_REFRESH_ENABLED] = enabled }
  }

  suspend fun setAutoRefreshMinutes(minutes: Int) {
    context.alertDataStore.edit { it[Keys.AUTO_REFRESH_MIN] = minutes.coerceIn(1, 30) }
  }

  suspend fun setCustomAriLocation(lat: Double, lon: Double) {
    context.alertDataStore.edit {
      it[Keys.CUSTOM_ARI_LAT] = lat
      it[Keys.CUSTOM_ARI_LON] = lon
    }
  }

  suspend fun clearCustomAriLocation() {
    context.alertDataStore.edit {
      it.remove(Keys.CUSTOM_ARI_LAT)
      it.remove(Keys.CUSTOM_ARI_LON)
    }
  }

  suspend fun setAlarmSoundEnabled(enabled: Boolean) {
    context.alertDataStore.edit { it[Keys.ALARM_SOUND_ENABLED] = enabled }
  }

  suspend fun setAdvanceAlertHours(hours: Int) {
    context.alertDataStore.edit { it[Keys.ADVANCE_ALERT_HOURS] = hours.coerceIn(1, 3) }
  }

  suspend fun setAlarmSoundId(soundId: String) {
    context.alertDataStore.edit { it[Keys.ALARM_SOUND_ID] = soundId }
  }

  suspend fun setCoatingAlertsEnabled(enabled: Boolean) {
    context.alertDataStore.edit { it[Keys.COATING_ALERTS_ENABLED] = enabled }
  }

  suspend fun setSteelTempOffsetC(offsetC: Double) {
    context.alertDataStore.edit { it[Keys.STEEL_TEMP_OFFSET] = offsetC.coerceIn(-4.0, 10.0) }
  }

  suspend fun setCoatingBrandId(brandId: String) {
    context.alertDataStore.edit { it[Keys.COATING_BRAND_ID] = brandId }
  }

  suspend fun setCoatingProfileId(profileId: String) {
    context.alertDataStore.edit { it[Keys.COATING_PROFILE_ID] = profileId }
  }

  suspend fun setCoatingMethodId(methodId: String) {
    context.alertDataStore.edit { it[Keys.COATING_METHOD_ID] = methodId }
  }

  suspend fun setCoatingClassId(classId: String) {
    context.alertDataStore.edit { it[Keys.COATING_CLASS_ID] = classId }
  }
}
