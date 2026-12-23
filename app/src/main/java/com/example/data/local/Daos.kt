package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY lastScannedAt DESC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY lastScannedAt DESC")
    suspend fun getAll(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: FolderEntity): Long

    @Update
    suspend fun update(folder: FolderEntity)

    @Delete
    suspend fun delete(folder: FolderEntity)

    @Query("SELECT * FROM folder_images WHERE folderId = :folderId ORDER BY id ASC")
    fun observeImagesForFolder(folderId: Long): Flow<List<FolderImageEntity>>

    @Query("SELECT * FROM folder_images WHERE folderId IN (:folderIds) ORDER BY folderId ASC, id ASC")
    fun observeImagesForFolders(folderIds: List<Long>): Flow<List<FolderImageEntity>>

    @Query("SELECT * FROM folder_images WHERE folderId IN (:folderIds)")
    suspend fun getImagesForFolders(folderIds: List<Long>): List<FolderImageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImages(images: List<FolderImageEntity>)

    @Query("DELETE FROM folder_images WHERE folderId = :folderId")
    suspend fun deleteImagesForFolder(folderId: Long)

    @Query("DELETE FROM folder_images WHERE id = :imageId")
    suspend fun deleteImageById(imageId: Long)

    @Transaction
    suspend fun replaceImagesForFolder(folderId: Long, images: List<FolderImageEntity>) {
        deleteImagesForFolder(folderId)
        if (images.isNotEmpty()) {
            insertImages(images)
        }
    }
}

@Dao
interface LocationZoneDao {
    @Query("SELECT * FROM location_zones ORDER BY name ASC")
    fun observeAll(): Flow<List<LocationZoneEntity>>

    @Query("SELECT * FROM location_zones ORDER BY name ASC")
    suspend fun getAll(): List<LocationZoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(zone: LocationZoneEntity): Long

    @Update
    suspend fun update(zone: LocationZoneEntity)

    @Delete
    suspend fun delete(zone: LocationZoneEntity)
}

@Dao
interface WallpaperRuleDao {
    @Query("SELECT * FROM wallpaper_rules ORDER BY priority DESC, createdAt DESC")
    fun observeAll(): Flow<List<WallpaperRuleEntity>>

    @Query("SELECT * FROM wallpaper_rules WHERE enabled = 1 ORDER BY priority DESC, createdAt DESC")
    suspend fun getEnabled(): List<WallpaperRuleEntity>

    @Query("SELECT * FROM wallpaper_rules ORDER BY priority DESC, createdAt DESC")
    suspend fun getAll(): List<WallpaperRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: WallpaperRuleEntity): Long

    @Update
    suspend fun update(rule: WallpaperRuleEntity)

    @Delete
    suspend fun delete(rule: WallpaperRuleEntity)

    @Query("UPDATE wallpaper_rules SET enabled = :enabled WHERE id = :ruleId")
    suspend fun setEnabled(ruleId: Long, enabled: Boolean)

    @Query("UPDATE wallpaper_rules SET zoneId = NULL WHERE zoneId = :zoneId")
    suspend fun clearZoneReferences(zoneId: Long)
}

@Dao
interface WallpaperHistoryDao {
    @Query("SELECT * FROM wallpaper_history ORDER BY appliedAt DESC LIMIT 50")
    fun observeRecent(): Flow<List<WallpaperHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WallpaperHistoryEntity)

    @Query("DELETE FROM wallpaper_history")
    suspend fun clearAll()
}
