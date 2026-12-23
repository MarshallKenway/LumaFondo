package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lumafondo_prefs")

data class UserSettings(
    val autoRotateEnabled: Boolean = false,
    val rotationIntervalMinutes: Long = 60L,
    val avoidRepeatLast: Boolean = true,
    val autoTimeFilterEnabled: Boolean = true,
    val nightDimEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val lastAppliedUri: String? = null,
    val lastAppliedTitle: String? = null,
    val lastAppliedFilterId: String? = null,
    val lastAppliedAt: Long = 0L,
    val activeZoneOverrideId: Long? = null,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val lastLocationTimestamp: Long = 0L
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val AUTO_ROTATE = booleanPreferencesKey("auto_rotate_enabled")
        val ROTATION_INTERVAL = longPreferencesKey("rotation_interval_minutes")
        val AVOID_REPEAT = booleanPreferencesKey("avoid_repeat_last")
        val AUTO_TIME_FILTER = booleanPreferencesKey("auto_time_filter_enabled")
        val NIGHT_DIM = booleanPreferencesKey("night_dim_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_URI = stringPreferencesKey("last_applied_uri")
        val LAST_TITLE = stringPreferencesKey("last_applied_title")
        val LAST_FILTER = stringPreferencesKey("last_applied_filter")
        val LAST_APPLIED_AT = longPreferencesKey("last_applied_at")
        val ZONE_OVERRIDE_ID = longPreferencesKey("active_zone_override_id")
        val LAST_LAT = doublePreferencesKey("last_latitude")
        val LAST_LNG = doublePreferencesKey("last_longitude")
        val LAST_LOC_TS = longPreferencesKey("last_location_timestamp")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            autoRotateEnabled = prefs[Keys.AUTO_ROTATE] ?: false,
            rotationIntervalMinutes = prefs[Keys.ROTATION_INTERVAL] ?: 60L,
            avoidRepeatLast = prefs[Keys.AVOID_REPEAT] ?: true,
            autoTimeFilterEnabled = prefs[Keys.AUTO_TIME_FILTER] ?: true,
            nightDimEnabled = prefs[Keys.NIGHT_DIM] ?: true,
            themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.id),
            lastAppliedUri = prefs[Keys.LAST_URI],
            lastAppliedTitle = prefs[Keys.LAST_TITLE],
            lastAppliedFilterId = prefs[Keys.LAST_FILTER],
            lastAppliedAt = prefs[Keys.LAST_APPLIED_AT] ?: 0L,
            activeZoneOverrideId = prefs[Keys.ZONE_OVERRIDE_ID],
            lastLatitude = prefs[Keys.LAST_LAT],
            lastLongitude = prefs[Keys.LAST_LNG],
            lastLocationTimestamp = prefs[Keys.LAST_LOC_TS] ?: 0L
        )
    }

    suspend fun current(): UserSettings = settings.first()

    suspend fun setAutoRotate(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ROTATE] = enabled }
    }

    suspend fun setRotationInterval(minutes: Long) {
        context.dataStore.edit { it[Keys.ROTATION_INTERVAL] = minutes }
    }

    suspend fun setAvoidRepeat(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AVOID_REPEAT] = enabled }
    }

    suspend fun setAutoTimeFilter(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_TIME_FILTER] = enabled }
    }

    suspend fun setNightDim(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NIGHT_DIM] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun recordLastApplied(uri: String, title: String, filterId: String) {
        context.dataStore.edit {
            it[Keys.LAST_URI] = uri
            it[Keys.LAST_TITLE] = title
            it[Keys.LAST_FILTER] = filterId
            it[Keys.LAST_APPLIED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setZoneOverride(zoneId: Long?) {
        context.dataStore.edit {
            if (zoneId == null) {
                it.remove(Keys.ZONE_OVERRIDE_ID)
            } else {
                it[Keys.ZONE_OVERRIDE_ID] = zoneId
            }
        }
    }

    suspend fun saveLastLocation(latitude: Double, longitude: Double) {
        context.dataStore.edit {
            it[Keys.LAST_LAT] = latitude
            it[Keys.LAST_LNG] = longitude
            it[Keys.LAST_LOC_TS] = System.currentTimeMillis()
        }
    }
}
