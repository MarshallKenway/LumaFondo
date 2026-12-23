package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val treeUri: String,
    val isSafFolder: Boolean = true,
    val imageCount: Int = 0,
    val previewUri: String? = null,
    val lastScannedAt: Long = System.currentTimeMillis(),
    val sortOrder: String = "random"
)

@Entity(tableName = "folder_images")
data class FolderImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val folderId: Long,
    val imageUri: String,
    val displayName: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "location_zones")
data class LocationZoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 250f,
    val iconType: String = "home",
    val blockedFolderIdsCsv: String = "",
    val allowedFolderIdsCsv: String = "",
    val restrictToAllowed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wallpaper_rules")
data class WallpaperRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val folderIdsCsv: String, // comma-separated folder IDs; -100 represents built-in showcase collection
    val zoneId: Long? = null, // null means any location
    val startHour: Int = 0,
    val startMinute: Int = 0,
    val endHour: Int = 23,
    val endMinute: Int = 59,
    val daysOfWeekMask: Int = 0b1111111, // Mon=bit0 .. Sun=bit6
    val filterPresetId: String = "auto_smart",
    val targetId: String = "both",
    val enabled: Boolean = true,
    val priority: Int = 1,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wallpaper_history")
data class WallpaperHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val imageUri: String,
    val title: String,
    val filterPresetId: String,
    val targetId: String,
    val ruleName: String? = null,
    val zoneName: String? = null,
    val appliedAt: Long = System.currentTimeMillis()
)
