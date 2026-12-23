package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.FilterParams
import com.example.data.model.ThemeMode
import com.example.data.model.WallpaperFilterPreset
import com.example.data.model.WallpaperScaleMode
import com.example.data.model.WallpaperSizeMode
import com.example.data.model.WallpaperTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lumafondo_prefs")

data class UserSettings(
    val autoRotateEnabled: Boolean = false,
    val rotationIntervalMinutes: Long = 30L,
    val rotationIntervalSeconds: Long = 1800L,
    val onlyWhileScreenOn: Boolean = true,
    val powerSaverDisableGps: Boolean = false,
    val avoidRepeatLast: Boolean = true,
    val autoTimeFilterEnabled: Boolean = true,
    val nightDimEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val scaleMode: WallpaperScaleMode = WallpaperScaleMode.FILL,
    val sizeMode: WallpaperSizeMode = WallpaperSizeMode.HOME_SCROLLABLE,
    val defaultTarget: WallpaperTarget = WallpaperTarget.BOTH,
    val customFilterParams: FilterParams = FilterParams(),
    val activeFolderId: Long? = null,
    val activeFolderIds: Set<Long> = emptySet(),
    val separateHomeLockFolders: Boolean = false,
    val homeFolderIds: Set<Long> = emptySet(),
    val lockFolderIds: Set<Long> = emptySet(),
    val lastHomeUri: String? = null,
    val lastLockUri: String? = null,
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
        val ROTATION_INTERVAL_SECONDS = longPreferencesKey("rotation_interval_seconds")
        val ONLY_WHILE_SCREEN_ON = booleanPreferencesKey("only_while_screen_on")
        val POWER_SAVER_DISABLE_GPS = booleanPreferencesKey("power_saver_disable_gps")
        val AVOID_REPEAT = booleanPreferencesKey("avoid_repeat_last")
        val AUTO_TIME_FILTER = booleanPreferencesKey("auto_time_filter_enabled")
        val NIGHT_DIM = booleanPreferencesKey("night_dim_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SCALE_MODE = stringPreferencesKey("scale_mode")
        val SIZE_MODE = stringPreferencesKey("size_mode")
        val DEFAULT_TARGET = stringPreferencesKey("default_wallpaper_target")
        val FILTER_PRESET = stringPreferencesKey("custom_filter_preset")
        val FILTER_INTENSITY = floatPreferencesKey("custom_filter_intensity")
        val FILTER_BRIGHTNESS = floatPreferencesKey("custom_filter_brightness")
        val FILTER_CONTRAST = floatPreferencesKey("custom_filter_contrast")
        val FILTER_SATURATION = floatPreferencesKey("custom_filter_saturation")
        val FILTER_WARMTH = floatPreferencesKey("custom_filter_warmth")
        val FILTER_BLUR = floatPreferencesKey("custom_filter_blur")
        val FILTER_VIGNETTE = floatPreferencesKey("custom_filter_vignette")
        val ACTIVE_FOLDER_ID = longPreferencesKey("active_folder_id")
        val ACTIVE_FOLDER_IDS_CSV = stringPreferencesKey("active_folder_ids_csv")
        val SEPARATE_HOME_LOCK_FOLDERS = booleanPreferencesKey("separate_home_lock_folders")
        val HOME_FOLDER_IDS_CSV = stringPreferencesKey("home_folder_ids_csv")
        val LOCK_FOLDER_IDS_CSV = stringPreferencesKey("lock_folder_ids_csv")
        val LAST_HOME_URI = stringPreferencesKey("last_home_uri")
        val LAST_LOCK_URI = stringPreferencesKey("last_lock_uri")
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
            rotationIntervalMinutes = prefs[Keys.ROTATION_INTERVAL] ?: 30L,
            rotationIntervalSeconds = prefs[Keys.ROTATION_INTERVAL_SECONDS]
                ?: ((prefs[Keys.ROTATION_INTERVAL] ?: 30L) * 60L),
            onlyWhileScreenOn = prefs[Keys.ONLY_WHILE_SCREEN_ON] ?: true,
            powerSaverDisableGps = prefs[Keys.POWER_SAVER_DISABLE_GPS] ?: false,
            avoidRepeatLast = prefs[Keys.AVOID_REPEAT] ?: true,
            autoTimeFilterEnabled = prefs[Keys.AUTO_TIME_FILTER] ?: true,
            nightDimEnabled = prefs[Keys.NIGHT_DIM] ?: true,
            themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.id),
            scaleMode = WallpaperScaleMode.fromId(prefs[Keys.SCALE_MODE] ?: WallpaperScaleMode.FILL.id),
            sizeMode = WallpaperSizeMode.fromId(prefs[Keys.SIZE_MODE] ?: WallpaperSizeMode.HOME_SCROLLABLE.id),
            defaultTarget = WallpaperTarget.fromId(prefs[Keys.DEFAULT_TARGET] ?: WallpaperTarget.BOTH.id),
            customFilterParams = FilterParams(
                preset = WallpaperFilterPreset.fromId(prefs[Keys.FILTER_PRESET] ?: WallpaperFilterPreset.AUTO_SMART.id),
                intensity = prefs[Keys.FILTER_INTENSITY] ?: 1f,
                brightness = prefs[Keys.FILTER_BRIGHTNESS] ?: 0f,
                contrast = prefs[Keys.FILTER_CONTRAST] ?: 0f,
                saturation = prefs[Keys.FILTER_SATURATION] ?: 0f,
                warmth = prefs[Keys.FILTER_WARMTH] ?: 0f,
                blur = prefs[Keys.FILTER_BLUR] ?: 0f,
                vignette = prefs[Keys.FILTER_VIGNETTE] ?: 0f
            ),
            activeFolderId = prefs[Keys.ACTIVE_FOLDER_ID],
            activeFolderIds = run {
                val csv = prefs[Keys.ACTIVE_FOLDER_IDS_CSV]
                if (csv != null) {
                    parseIdSet(csv)
                } else {
                    prefs[Keys.ACTIVE_FOLDER_ID]?.takeIf { it >= 0L }?.let { setOf(it) } ?: emptySet()
                }
            },
            separateHomeLockFolders = prefs[Keys.SEPARATE_HOME_LOCK_FOLDERS] ?: false,
            homeFolderIds = parseIdSet(prefs[Keys.HOME_FOLDER_IDS_CSV]),
            lockFolderIds = parseIdSet(prefs[Keys.LOCK_FOLDER_IDS_CSV]),
            lastHomeUri = prefs[Keys.LAST_HOME_URI],
            lastLockUri = prefs[Keys.LAST_LOCK_URI],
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

    private fun parseIdSet(csv: String?): Set<Long> {
        if (csv.isNullOrBlank()) return emptySet()
        return csv.split(",").mapNotNull { it.trim().toLongOrNull() }.filter { it >= 0L }.toSet()
    }

    suspend fun current(): UserSettings = settings.first()

    suspend fun setAutoRotate(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ROTATE] = enabled }
    }

    suspend fun setRotationInterval(minutes: Long) {
        context.dataStore.edit {
            it[Keys.ROTATION_INTERVAL] = minutes
            it[Keys.ROTATION_INTERVAL_SECONDS] = minutes * 60L
        }
    }

    suspend fun setRotationIntervalSeconds(seconds: Long) {
        context.dataStore.edit {
            it[Keys.ROTATION_INTERVAL_SECONDS] = seconds
            it[Keys.ROTATION_INTERVAL] = (seconds / 60L).coerceAtLeast(1L)
        }
    }

    suspend fun setOnlyWhileScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ONLY_WHILE_SCREEN_ON] = enabled }
    }

    suspend fun setPowerSaverDisableGps(enabled: Boolean) {
        context.dataStore.edit { it[Keys.POWER_SAVER_DISABLE_GPS] = enabled }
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

    suspend fun setScaleMode(mode: WallpaperScaleMode) {
        context.dataStore.edit { it[Keys.SCALE_MODE] = mode.id }
    }

    suspend fun setSizeMode(mode: WallpaperSizeMode) {
        context.dataStore.edit { it[Keys.SIZE_MODE] = mode.id }
    }

    suspend fun setDefaultTarget(target: WallpaperTarget) {
        context.dataStore.edit { it[Keys.DEFAULT_TARGET] = target.id }
    }

    suspend fun setCustomFilterParams(params: FilterParams) {
        context.dataStore.edit {
            it[Keys.FILTER_PRESET] = params.preset.id
            it[Keys.FILTER_INTENSITY] = params.intensity
            it[Keys.FILTER_BRIGHTNESS] = params.brightness
            it[Keys.FILTER_CONTRAST] = params.contrast
            it[Keys.FILTER_SATURATION] = params.saturation
            it[Keys.FILTER_WARMTH] = params.warmth
            it[Keys.FILTER_BLUR] = params.blur
            it[Keys.FILTER_VIGNETTE] = params.vignette
        }
    }

    suspend fun setActiveFolderId(folderId: Long?) {
        context.dataStore.edit {
            if (folderId == null) {
                it.remove(Keys.ACTIVE_FOLDER_ID)
                it[Keys.ACTIVE_FOLDER_IDS_CSV] = ""
            } else {
                it[Keys.ACTIVE_FOLDER_ID] = folderId
                it[Keys.ACTIVE_FOLDER_IDS_CSV] = folderId.toString()
            }
        }
    }

    suspend fun setActiveFolderIds(folderIds: Set<Long>) {
        context.dataStore.edit {
            val clean = folderIds.filter { id -> id >= 0L }.distinct()
            it[Keys.ACTIVE_FOLDER_IDS_CSV] = clean.joinToString(",")
            val first = clean.firstOrNull()
            if (first == null) {
                it.remove(Keys.ACTIVE_FOLDER_ID)
            } else {
                it[Keys.ACTIVE_FOLDER_ID] = first
            }
        }
    }

    suspend fun setSeparateHomeLockFolders(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SEPARATE_HOME_LOCK_FOLDERS] = enabled }
    }

    suspend fun setHomeFolderIds(folderIds: Set<Long>) {
        context.dataStore.edit {
            val clean = folderIds.filter { id -> id >= 0L }.distinct()
            it[Keys.HOME_FOLDER_IDS_CSV] = clean.joinToString(",")
        }
    }

    suspend fun setLockFolderIds(folderIds: Set<Long>) {
        context.dataStore.edit {
            val clean = folderIds.filter { id -> id >= 0L }.distinct()
            it[Keys.LOCK_FOLDER_IDS_CSV] = clean.joinToString(",")
        }
    }

    suspend fun recordLastApplied(uri: String, title: String, filterId: String) {
        context.dataStore.edit {
            it[Keys.LAST_URI] = uri
            it[Keys.LAST_TITLE] = title
            it[Keys.LAST_FILTER] = filterId
            it[Keys.LAST_APPLIED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun recordLastAppliedForTarget(
        target: WallpaperTarget,
        uri: String,
        title: String,
        filterId: String
    ) {
        context.dataStore.edit {
            if (target == WallpaperTarget.HOME || target == WallpaperTarget.BOTH) {
                it[Keys.LAST_HOME_URI] = uri
            }
            if (target == WallpaperTarget.LOCK || target == WallpaperTarget.BOTH) {
                it[Keys.LAST_LOCK_URI] = uri
            }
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
