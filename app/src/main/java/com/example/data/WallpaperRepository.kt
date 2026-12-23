package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.local.FolderDao
import com.example.data.local.FolderEntity
import com.example.data.local.FolderImageEntity
import com.example.data.local.LocationZoneDao
import com.example.data.local.LocationZoneEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserSettings
import com.example.data.local.WallpaperHistoryDao
import com.example.data.local.WallpaperHistoryEntity
import com.example.data.local.WallpaperRuleDao
import com.example.data.local.WallpaperRuleEntity
import com.example.data.model.BuiltinGallery
import com.example.data.model.FilterParams
import com.example.data.model.ThemeMode
import com.example.data.model.WallpaperFilterPreset
import com.example.data.model.WallpaperTarget
import com.example.engine.ActiveRuleResult
import com.example.engine.LocationHelper
import com.example.engine.RotationScheduler
import com.example.engine.RuleEvaluator
import com.example.engine.SafFolderScanner
import com.example.engine.WallpaperApplier
import kotlinx.coroutines.flow.Flow

data class CandidateImage(
    val uri: String,
    val title: String
)

class WallpaperRepository(
    private val context: Context,
    private val folderDao: FolderDao,
    private val zoneDao: LocationZoneDao,
    private val ruleDao: WallpaperRuleDao,
    private val historyDao: WallpaperHistoryDao,
    private val settingsStore: SettingsDataStore
) {
    val folders: Flow<List<FolderEntity>> = folderDao.observeAll()
    val zones: Flow<List<LocationZoneEntity>> = zoneDao.observeAll()
    val rules: Flow<List<WallpaperRuleEntity>> = ruleDao.observeAll()
    val history: Flow<List<WallpaperHistoryEntity>> = historyDao.observeRecent()
    val settings: Flow<UserSettings> = settingsStore.settings

    fun observeFolderImages(folderId: Long): Flow<List<FolderImageEntity>> =
        folderDao.observeImagesForFolder(folderId)

    suspend fun addSafFolder(treeUri: Uri): Result<FolderEntity> = runCatching {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        try {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        } catch (_: SecurityException) {
            // Some document providers only grant temporary read access
        }
        val name = SafFolderScanner.extractFolderName(context, treeUri)
        val scanned = SafFolderScanner.scanImagesInTree(context, treeUri)
        val folder = FolderEntity(
            name = name,
            treeUri = treeUri.toString(),
            isSafFolder = true,
            imageCount = scanned.size,
            previewUri = scanned.firstOrNull()?.uri,
            lastScannedAt = System.currentTimeMillis()
        )
        val id = folderDao.insert(folder)
        val entities = scanned.map {
            FolderImageEntity(folderId = id, imageUri = it.uri, displayName = it.displayName)
        }
        folderDao.replaceImagesForFolder(id, entities)
        folder.copy(id = id)
    }

    suspend fun rescanFolder(folder: FolderEntity): Int {
        if (!folder.isSafFolder) return folder.imageCount
        val scanned = SafFolderScanner.scanImagesInTree(context, Uri.parse(folder.treeUri))
        val entities = scanned.map {
            FolderImageEntity(folderId = folder.id, imageUri = it.uri, displayName = it.displayName)
        }
        folderDao.replaceImagesForFolder(folder.id, entities)
        folderDao.update(
            folder.copy(
                imageCount = scanned.size,
                previewUri = scanned.firstOrNull()?.uri ?: folder.previewUri,
                lastScannedAt = System.currentTimeMillis()
            )
        )
        return scanned.size
    }

    suspend fun createCustomCollection(name: String, uris: List<Uri>): Result<FolderEntity> = runCatching {
        val cleanName = name.trim().ifBlank { "Colección" }
        val entries = uris.map { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            val display = SafFolderScanner.getDisplayNameForUri(context, uri)
            uri.toString() to display
        }
        val folder = FolderEntity(
            name = cleanName,
            treeUri = "collection://${System.currentTimeMillis()}",
            isSafFolder = false,
            imageCount = entries.size,
            previewUri = entries.firstOrNull()?.first,
            lastScannedAt = System.currentTimeMillis()
        )
        val id = folderDao.insert(folder)
        folderDao.replaceImagesForFolder(
            id,
            entries.map { (u, d) -> FolderImageEntity(folderId = id, imageUri = u, displayName = d) }
        )
        folder.copy(id = id)
    }

    suspend fun renameFolder(folder: FolderEntity, newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            folderDao.update(folder.copy(name = clean))
        }
    }

    suspend fun deleteFolder(folder: FolderEntity) {
        folderDao.deleteImagesForFolder(folder.id)
        folderDao.delete(folder)
        // Remove folder ID from any rules referencing it
        val allRules = ruleDao.getAll()
        allRules.forEach { rule ->
            val ids = RuleEvaluator.parseFolderIds(rule.folderIdsCsv).filter { it != folder.id }
            if (ids.size != RuleEvaluator.parseFolderIds(rule.folderIdsCsv).size) {
                ruleDao.update(rule.copy(folderIdsCsv = RuleEvaluator.encodeFolderIds(ids)))
            }
        }
    }

    suspend fun saveZone(zone: LocationZoneEntity): Long =
        if (zone.id == 0L) zoneDao.insert(zone) else { zoneDao.update(zone); zone.id }

    suspend fun deleteZone(zone: LocationZoneEntity) {
        ruleDao.clearZoneReferences(zone.id)
        val current = settingsStore.current()
        if (current.activeZoneOverrideId == zone.id) {
            settingsStore.setZoneOverride(null)
        }
        zoneDao.delete(zone)
    }

    suspend fun saveRule(rule: WallpaperRuleEntity): Long =
        if (rule.id == 0L) ruleDao.insert(rule) else { ruleDao.update(rule); rule.id }

    suspend fun toggleRule(ruleId: Long, enabled: Boolean) =
        ruleDao.setEnabled(ruleId, enabled)

    suspend fun deleteRule(rule: WallpaperRuleEntity) =
        ruleDao.delete(rule)

    suspend fun setZoneOverride(zoneId: Long?) =
        settingsStore.setZoneOverride(zoneId)

    suspend fun refreshLocation(): Result<Pair<Double, Double>> = runCatching {
        val coords = LocationHelper.getCurrentLocation(context)
            ?: throw IllegalStateException("No se pudo obtener la ubicación actual")
        settingsStore.saveLastLocation(coords.latitude, coords.longitude)
        settingsStore.setZoneOverride(null)
        coords.latitude to coords.longitude
    }

    suspend fun evaluateCurrentRule(): ActiveRuleResult {
        val allRules = ruleDao.getEnabled()
        val allZones = zoneDao.getAll()
        val prefs = settingsStore.current()
        return RuleEvaluator.evaluate(
            rules = allRules,
            zones = allZones,
            latitude = prefs.lastLatitude,
            longitude = prefs.lastLongitude,
            overrideZoneId = prefs.activeZoneOverrideId
        )
    }

    suspend fun applyManualWallpaper(
        uriString: String,
        title: String,
        filterParams: FilterParams,
        target: WallpaperTarget,
        ruleName: String? = null,
        zoneName: String? = null
    ): Result<Unit> {
        val prefs = settingsStore.current()
        val result = WallpaperApplier.applyWallpaper(
            context = context,
            uriString = uriString,
            filterParams = filterParams,
            target = target,
            autoTimeFilterEnabled = prefs.autoTimeFilterEnabled,
            nightDimEnabled = prefs.nightDimEnabled
        )
        if (result.isSuccess) {
            settingsStore.recordLastApplied(uriString, title, filterParams.preset.id)
            historyDao.insert(
                WallpaperHistoryEntity(
                    imageUri = uriString,
                    title = title,
                    filterPresetId = filterParams.preset.id,
                    targetId = target.id,
                    ruleName = ruleName,
                    zoneName = zoneName
                )
            )
        }
        return result
    }

    suspend fun runAutomaticChange(refreshLocation: Boolean = false): Result<String> = runCatching {
        if (refreshLocation && LocationHelper.hasLocationPermission(context)) {
            val coords = LocationHelper.getCurrentLocation(context)
            if (coords != null) {
                settingsStore.saveLastLocation(coords.latitude, coords.longitude)
            }
        }

        val prefs = settingsStore.current()
        val eval = evaluateCurrentRule()
        val rule = eval.matchingRule

        val candidatePool = mutableListOf<CandidateImage>()
        val targetFolderIds = if (rule != null) {
            RuleEvaluator.parseFolderIds(rule.folderIdsCsv)
        } else {
            // Fall back to all connected folders + builtin showcase if no rule is active
            folderDao.getAll().map { it.id } + BuiltinGallery.BUILTIN_FOLDER_ID
        }

        val realFolderIds = targetFolderIds.filter { it != BuiltinGallery.BUILTIN_FOLDER_ID }
        if (realFolderIds.isNotEmpty()) {
            folderDao.getImagesForFolders(realFolderIds).forEach {
                candidatePool.add(CandidateImage(it.imageUri, it.displayName))
            }
        }
        if (targetFolderIds.contains(BuiltinGallery.BUILTIN_FOLDER_ID)) {
            BuiltinGallery.items.forEach {
                candidatePool.add(
                    CandidateImage(
                        uri = BuiltinGallery.drawableUri(context.packageName, it.drawableRes),
                        title = it.title
                    )
                )
            }
        }

        if (candidatePool.isEmpty()) {
            throw IllegalStateException("No hay imágenes en las carpetas asignadas")
        }

        val filteredPool = if (prefs.avoidRepeatLast && candidatePool.size > 1 && prefs.lastAppliedUri != null) {
            candidatePool.filter { it.uri != prefs.lastAppliedUri }.ifEmpty { candidatePool }
        } else {
            candidatePool
        }
        val chosen = filteredPool.random()
        val preset = if (rule != null) {
            WallpaperFilterPreset.fromId(rule.filterPresetId)
        } else {
            WallpaperFilterPreset.AUTO_SMART
        }
        val target = if (rule != null) {
            WallpaperTarget.fromId(rule.targetId)
        } else {
            WallpaperTarget.BOTH
        }

        val applyResult = applyManualWallpaper(
            uriString = chosen.uri,
            title = chosen.title,
            filterParams = FilterParams(preset = preset),
            target = target,
            ruleName = rule?.name ?: "Cambio automático",
            zoneName = eval.activeZone?.name
        )
        applyResult.getOrThrow()
        chosen.title
    }

    suspend fun applyRandomFromFolder(folderId: Long): Result<String> = runCatching {
        val pool = if (folderId == BuiltinGallery.BUILTIN_FOLDER_ID) {
            BuiltinGallery.items.map {
                CandidateImage(
                    uri = BuiltinGallery.drawableUri(context.packageName, it.drawableRes),
                    title = it.title
                )
            }
        } else {
            folderDao.getImagesForFolders(listOf(folderId)).map {
                CandidateImage(it.imageUri, it.displayName)
            }
        }
        if (pool.isEmpty()) throw IllegalStateException("Esta carpeta no tiene imágenes")
        val prefs = settingsStore.current()
        val chosen = if (prefs.avoidRepeatLast && pool.size > 1 && prefs.lastAppliedUri != null) {
            pool.filter { it.uri != prefs.lastAppliedUri }.ifEmpty { pool }.random()
        } else {
            pool.random()
        }
        applyManualWallpaper(
            uriString = chosen.uri,
            title = chosen.title,
            filterParams = FilterParams(preset = WallpaperFilterPreset.AUTO_SMART),
            target = WallpaperTarget.BOTH,
            ruleName = "Aleatorio de carpeta"
        ).getOrThrow()
        chosen.title
    }

    suspend fun setAutoRotate(enabled: Boolean) {
        settingsStore.setAutoRotate(enabled)
        val interval = settingsStore.current().rotationIntervalMinutes
        RotationScheduler.syncSchedule(context, enabled, interval)
    }

    suspend fun setRotationInterval(minutes: Long) {
        settingsStore.setRotationInterval(minutes)
        val enabled = settingsStore.current().autoRotateEnabled
        RotationScheduler.syncSchedule(context, enabled, minutes)
    }

    suspend fun setAvoidRepeat(enabled: Boolean) = settingsStore.setAvoidRepeat(enabled)
    suspend fun setAutoTimeFilter(enabled: Boolean) = settingsStore.setAutoTimeFilter(enabled)
    suspend fun setNightDim(enabled: Boolean) = settingsStore.setNightDim(enabled)
    suspend fun setThemeMode(mode: ThemeMode) = settingsStore.setThemeMode(mode)
    suspend fun clearHistory() = historyDao.clearAll()
}
