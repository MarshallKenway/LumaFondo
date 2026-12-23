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
import com.example.data.model.FilterParams
import com.example.data.model.FolderSortOrder
import com.example.data.model.ThemeMode
import com.example.data.model.WallpaperFilterPreset
import com.example.data.model.WallpaperScaleMode
import com.example.data.model.WallpaperSizeMode
import com.example.data.model.WallpaperTarget
import com.example.engine.ActiveRuleResult
import com.example.engine.LocationHelper
import com.example.engine.RotationScheduler
import com.example.engine.RuleEvaluator
import com.example.engine.SafFolderScanner
import com.example.engine.WallpaperApplier
import com.example.widget.NextWallpaperWidgetProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val LOCATION_REFRESH_COOLDOWN_MS = 30L * 60L * 1000L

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
    private val wallpaperApplyMutex = Mutex()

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
        val prefs = settingsStore.current()
        val updated = prefs.activeFolderIds + id
        settingsStore.setActiveFolderIds(updated)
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
        val prefs = settingsStore.current()
        val updated = prefs.activeFolderIds + id
        settingsStore.setActiveFolderIds(updated)
        folder.copy(id = id)
    }

    suspend fun renameFolder(folder: FolderEntity, newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            folderDao.update(folder.copy(name = clean))
        }
    }

    suspend fun setFolderSortOrder(folder: FolderEntity, sortOrder: FolderSortOrder) {
        folderDao.update(folder.copy(sortOrder = sortOrder.id))
    }

    suspend fun deleteFolder(folder: FolderEntity) {
        folderDao.deleteImagesForFolder(folder.id)
        folderDao.delete(folder)
        val prefs = settingsStore.current()
        val remainingActive = prefs.activeFolderIds - folder.id
        settingsStore.setActiveFolderIds(remainingActive)
        if (prefs.homeFolderIds.contains(folder.id)) {
            settingsStore.setHomeFolderIds(prefs.homeFolderIds - folder.id)
        }
        if (prefs.lockFolderIds.contains(folder.id)) {
            settingsStore.setLockFolderIds(prefs.lockFolderIds - folder.id)
        }
        // Remove folder ID from any rules referencing it
        val allRules = ruleDao.getAll()
        allRules.forEach { rule ->
            val oldIds = RuleEvaluator.parseFolderIds(rule.folderIdsCsv)
            val ids = oldIds.filter { it != folder.id && it >= 0L }
            if (ids.size != oldIds.size) {
                ruleDao.update(rule.copy(folderIdsCsv = RuleEvaluator.encodeFolderIds(ids)))
            }
        }
        // Clean folder ID from any location zone allow/block lists
        val allZones = zoneDao.getAll()
        allZones.forEach { zone ->
            val oldBlocked = RuleEvaluator.parseFolderIds(zone.blockedFolderIdsCsv)
            val oldAllowed = RuleEvaluator.parseFolderIds(zone.allowedFolderIdsCsv)
            val newBlocked = oldBlocked.filter { it != folder.id }
            val newAllowed = oldAllowed.filter { it != folder.id }
            if (newBlocked.size != oldBlocked.size || newAllowed.size != oldAllowed.size) {
                zoneDao.update(
                    zone.copy(
                        blockedFolderIdsCsv = RuleEvaluator.encodeFolderIds(newBlocked),
                        allowedFolderIdsCsv = RuleEvaluator.encodeFolderIds(newAllowed)
                    )
                )
            }
        }
    }

    suspend fun setActiveFolderIds(folderIds: Set<Long>) =
        settingsStore.setActiveFolderIds(folderIds)

    suspend fun toggleActiveFolder(folderId: Long) {
        val current = settingsStore.current().activeFolderIds
        val next = if (current.contains(folderId)) current - folderId else current + folderId
        settingsStore.setActiveFolderIds(next)
    }

    suspend fun setSeparateHomeLockFolders(enabled: Boolean) {
        val current = settingsStore.current()
        if (enabled && current.homeFolderIds.isEmpty() && current.lockFolderIds.isEmpty() && current.activeFolderIds.isNotEmpty()) {
            settingsStore.setHomeFolderIds(current.activeFolderIds)
            settingsStore.setLockFolderIds(current.activeFolderIds)
        }
        settingsStore.setSeparateHomeLockFolders(enabled)
    }

    suspend fun setHomeFolderIds(folderIds: Set<Long>) =
        settingsStore.setHomeFolderIds(folderIds)

    suspend fun setLockFolderIds(folderIds: Set<Long>) =
        settingsStore.setLockFolderIds(folderIds)

    suspend fun toggleHomeFolder(folderId: Long) {
        val current = settingsStore.current().homeFolderIds
        val next = if (current.contains(folderId)) current - folderId else current + folderId
        settingsStore.setHomeFolderIds(next)
    }

    suspend fun toggleLockFolder(folderId: Long) {
        val current = settingsStore.current().lockFolderIds
        val next = if (current.contains(folderId)) current - folderId else current + folderId
        settingsStore.setLockFolderIds(next)
    }

    fun observeImagesForFolders(folderIds: List<Long>): Flow<List<FolderImageEntity>> =
        if (folderIds.isEmpty()) {
            kotlinx.coroutines.flow.flowOf(emptyList())
        } else {
            folderDao.observeImagesForFolders(folderIds)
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
        if (settingsStore.current().powerSaverDisableGps) {
            throw IllegalStateException("GPS apagado en «Ahorrar más energía»")
        }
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
        val useGps = !prefs.powerSaverDisableGps
        return RuleEvaluator.evaluate(
            rules = allRules,
            zones = allZones,
            latitude = if (useGps) prefs.lastLatitude else null,
            longitude = if (useGps) prefs.lastLongitude else null,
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
    ): Result<Unit> = wallpaperApplyMutex.withLock {
        val prefs = settingsStore.current()
        val result = WallpaperApplier.applyWallpaper(
            context = context,
            uriString = uriString,
            filterParams = filterParams,
            target = target,
            scaleMode = prefs.scaleMode,
            sizeMode = prefs.sizeMode,
            autoTimeFilterEnabled = prefs.autoTimeFilterEnabled,
            nightDimEnabled = prefs.nightDimEnabled
        )
        if (result.isSuccess) {
            settingsStore.recordLastAppliedForTarget(target, uriString, title, filterParams.preset.id)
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
            NextWallpaperWidgetProvider.refreshAll(
                context = context,
                title = title,
                status = ruleName ?: "Actualizado"
            )
        }
        result
    }

    private suspend fun applyFromFolderSet(
        target: WallpaperTarget,
        baseFolderIds: List<Long>,
        foldersById: Map<Long, FolderEntity>,
        zone: LocationZoneEntity?,
        prefs: UserSettings,
        filterParams: FilterParams,
        ruleNameOverride: String?
    ): String {
        val targetFolderIds = if (zone != null) {
            val blocked = RuleEvaluator.parseFolderIds(zone.blockedFolderIdsCsv).toSet()
            val allowed = RuleEvaluator.parseFolderIds(zone.allowedFolderIdsCsv).toSet()
            baseFolderIds.filter { folderId ->
                val notBlocked = !blocked.contains(folderId)
                val isAllowed = !zone.restrictToAllowed || allowed.contains(folderId)
                notBlocked && isAllowed
            }
        } else {
            baseFolderIds
        }

        val rawImages = if (targetFolderIds.isNotEmpty()) {
            folderDao.getImagesForFolders(targetFolderIds)
        } else {
            emptyList()
        }
        val pool = rawImages.map { CandidateImage(it.imageUri, it.displayName) }

        if (pool.isEmpty()) {
            val screenLabel = when (target) {
                WallpaperTarget.HOME -> "Inicio"
                WallpaperTarget.LOCK -> "Bloqueo"
                WallpaperTarget.BOTH -> "Inicio y Bloqueo"
            }
            val msg = if (zone != null && baseFolderIds.isNotEmpty()) {
                "Las carpetas de $screenLabel están bloqueadas en \"${zone.name}\""
            } else {
                "Selecciona una o más carpetas con imágenes para $screenLabel"
            }
            throw IllegalStateException(msg)
        }

        val lastUri = when (target) {
            WallpaperTarget.HOME -> prefs.lastHomeUri ?: prefs.lastAppliedUri
            WallpaperTarget.LOCK -> prefs.lastLockUri ?: prefs.lastAppliedUri
            WallpaperTarget.BOTH -> prefs.lastAppliedUri
        }
        val effectiveOrder = resolveEffectiveSortOrder(
            targetFolderIds = targetFolderIds,
            foldersById = foldersById,
            images = rawImages,
            lastAppliedUri = lastUri
        )
        val chosen = pickNextImage(
            pool = pool,
            sortOrder = effectiveOrder,
            lastUri = lastUri,
            avoidRepeat = prefs.avoidRepeatLast
        )
        val screenPrefix = when (target) {
            WallpaperTarget.HOME -> "Inicio · "
            WallpaperTarget.LOCK -> "Bloqueo · "
            WallpaperTarget.BOTH -> ""
        }
        val label = ruleNameOverride ?: when {
            effectiveOrder == FolderSortOrder.NAME -> "${screenPrefix}Por nombre"
            targetFolderIds.size > 1 -> "${screenPrefix}Selección (${targetFolderIds.size} carpetas)"
            else -> "${screenPrefix}Carpetas activas"
        }

        applyManualWallpaper(
            uriString = chosen.uri,
            title = chosen.title,
            filterParams = filterParams,
            target = target,
            ruleName = label,
            zoneName = zone?.name
        ).getOrThrow()
        return chosen.title
    }

    suspend fun runAutomaticChange(refreshLocation: Boolean = false): Result<String> = runCatching {
        val initialPrefs = settingsStore.current()
        val isLocationStale = System.currentTimeMillis() - initialPrefs.lastLocationTimestamp >= LOCATION_REFRESH_COOLDOWN_MS
        if (refreshLocation && !initialPrefs.powerSaverDisableGps && isLocationStale && LocationHelper.hasLocationPermission(context)) {
            val coords = LocationHelper.getCurrentLocation(context)
            if (coords != null) {
                settingsStore.saveLastLocation(coords.latitude, coords.longitude)
            }
        }

        val prefs = settingsStore.current()
        val eval = evaluateCurrentRule()
        val rule = eval.matchingRule
        val zone = eval.activeZone
        val foldersById = folderDao.getAll().associateBy { it.id }

        val filterParams = if (rule != null) {
            FilterParams(preset = WallpaperFilterPreset.fromId(rule.filterPresetId))
        } else {
            prefs.customFilterParams
        }
        val target = if (rule != null) {
            WallpaperTarget.fromId(rule.targetId)
        } else {
            prefs.defaultTarget
        }

        if (rule == null && prefs.separateHomeLockFolders) {
            val validHome = prefs.homeFolderIds.filter { foldersById.containsKey(it) }
            val validLock = prefs.lockFolderIds.filter { foldersById.containsKey(it) }
            return@runCatching when (target) {
                WallpaperTarget.HOME -> applyFromFolderSet(
                    target = WallpaperTarget.HOME,
                    baseFolderIds = validHome,
                    foldersById = foldersById,
                    zone = zone,
                    prefs = prefs,
                    filterParams = filterParams,
                    ruleNameOverride = null
                )
                WallpaperTarget.LOCK -> applyFromFolderSet(
                    target = WallpaperTarget.LOCK,
                    baseFolderIds = validLock,
                    foldersById = foldersById,
                    zone = zone,
                    prefs = prefs,
                    filterParams = filterParams,
                    ruleNameOverride = null
                )
                WallpaperTarget.BOTH -> {
                    val titles = mutableListOf<String>()
                    var lastErr: Throwable? = null
                    if (validHome.isNotEmpty()) {
                        runCatching {
                            applyFromFolderSet(
                                target = WallpaperTarget.HOME,
                                baseFolderIds = validHome,
                                foldersById = foldersById,
                                zone = zone,
                                prefs = prefs,
                                filterParams = filterParams,
                                ruleNameOverride = null
                            )
                        }.onSuccess { titles.add("Inicio: $it") }.onFailure { lastErr = it }
                    }
                    if (validLock.isNotEmpty()) {
                        runCatching {
                            applyFromFolderSet(
                                target = WallpaperTarget.LOCK,
                                baseFolderIds = validLock,
                                foldersById = foldersById,
                                zone = zone,
                                prefs = prefs,
                                filterParams = filterParams,
                                ruleNameOverride = null
                            )
                        }.onSuccess { titles.add("Bloqueo: $it") }.onFailure { lastErr = it }
                    }
                    if (titles.isNotEmpty()) {
                        titles.joinToString(" · ")
                    } else {
                        throw (lastErr ?: IllegalStateException("Selecciona carpetas para Inicio y/o Bloqueo"))
                    }
                }
            }
        }

        val baseFolderIds: List<Long> = if (rule != null) {
            RuleEvaluator.parseFolderIds(rule.folderIdsCsv).filter { it >= 0L }
        } else if (prefs.activeFolderIds.isNotEmpty()) {
            prefs.activeFolderIds.toList()
        } else {
            foldersById.keys.toList()
        }

        applyFromFolderSet(
            target = target,
            baseFolderIds = baseFolderIds,
            foldersById = foldersById,
            zone = zone,
            prefs = prefs,
            filterParams = filterParams,
            ruleNameOverride = rule?.name
        )
    }

    suspend fun applyRandomFromActiveSelection(targetOverride: WallpaperTarget? = null): Result<String> = runCatching {
        val prefs = settingsStore.current()
        val eval = evaluateCurrentRule()
        val zone = eval.activeZone
        val foldersById = folderDao.getAll().associateBy { it.id }

        if (prefs.separateHomeLockFolders) {
            val effectiveTarget = targetOverride ?: prefs.defaultTarget
            val validHome = prefs.homeFolderIds.filter { foldersById.containsKey(it) }
            val validLock = prefs.lockFolderIds.filter { foldersById.containsKey(it) }
            return@runCatching when (effectiveTarget) {
                WallpaperTarget.HOME -> applyFromFolderSet(
                    target = WallpaperTarget.HOME,
                    baseFolderIds = validHome,
                    foldersById = foldersById,
                    zone = zone,
                    prefs = prefs,
                    filterParams = prefs.customFilterParams,
                    ruleNameOverride = null
                )
                WallpaperTarget.LOCK -> applyFromFolderSet(
                    target = WallpaperTarget.LOCK,
                    baseFolderIds = validLock,
                    foldersById = foldersById,
                    zone = zone,
                    prefs = prefs,
                    filterParams = prefs.customFilterParams,
                    ruleNameOverride = null
                )
                WallpaperTarget.BOTH -> {
                    val titles = mutableListOf<String>()
                    var lastErr: Throwable? = null
                    if (validHome.isNotEmpty()) {
                        runCatching {
                            applyFromFolderSet(
                                target = WallpaperTarget.HOME,
                                baseFolderIds = validHome,
                                foldersById = foldersById,
                                zone = zone,
                                prefs = prefs,
                                filterParams = prefs.customFilterParams,
                                ruleNameOverride = null
                            )
                        }.onSuccess { titles.add("Inicio: $it") }.onFailure { lastErr = it }
                    }
                    if (validLock.isNotEmpty()) {
                        runCatching {
                            applyFromFolderSet(
                                target = WallpaperTarget.LOCK,
                                baseFolderIds = validLock,
                                foldersById = foldersById,
                                zone = zone,
                                prefs = prefs,
                                filterParams = prefs.customFilterParams,
                                ruleNameOverride = null
                            )
                        }.onSuccess { titles.add("Bloqueo: $it") }.onFailure { lastErr = it }
                    }
                    if (titles.isNotEmpty()) {
                        titles.joinToString(" · ")
                    } else {
                        throw (lastErr ?: IllegalStateException("Selecciona al menos una carpeta para Inicio o Bloqueo"))
                    }
                }
            }
        }

        val baseIds = prefs.activeFolderIds.filter { foldersById.containsKey(it) }
        if (baseIds.isEmpty()) {
            throw IllegalStateException("Selecciona al menos una carpeta")
        }
        applyFromFolderSet(
            target = targetOverride ?: prefs.defaultTarget,
            baseFolderIds = baseIds,
            foldersById = foldersById,
            zone = zone,
            prefs = prefs,
            filterParams = prefs.customFilterParams,
            ruleNameOverride = null
        )
    }

    suspend fun applyRandomFromFolder(folderId: Long): Result<String> = runCatching {
        val folder = folderDao.getById(folderId)
        val sortOrder = FolderSortOrder.fromId(folder?.sortOrder ?: "random")
        val pool = folderDao.getImagesForFolders(listOf(folderId)).map {
            CandidateImage(it.imageUri, it.displayName)
        }
        if (pool.isEmpty()) throw IllegalStateException("Esta carpeta no tiene imágenes")
        val prefs = settingsStore.current()
        val chosen = pickNextImage(
            pool = pool,
            sortOrder = sortOrder,
            lastUri = prefs.lastAppliedUri,
            avoidRepeat = prefs.avoidRepeatLast
        )
        applyManualWallpaper(
            uriString = chosen.uri,
            title = chosen.title,
            filterParams = prefs.customFilterParams,
            target = prefs.defaultTarget,
            ruleName = if (sortOrder == FolderSortOrder.NAME) "Orden por nombre" else "Aleatorio de carpeta"
        ).getOrThrow()
        chosen.title
    }

    private fun resolveEffectiveSortOrder(
        targetFolderIds: List<Long>,
        foldersById: Map<Long, FolderEntity>,
        images: List<FolderImageEntity>,
        lastAppliedUri: String?
    ): FolderSortOrder {
        if (targetFolderIds.isEmpty()) return FolderSortOrder.RANDOM
        val targetFolders = targetFolderIds.mapNotNull { foldersById[it] }
        if (targetFolders.isEmpty()) return FolderSortOrder.RANDOM
        if (targetFolders.all { FolderSortOrder.fromId(it.sortOrder) == FolderSortOrder.NAME }) {
            return FolderSortOrder.NAME
        }
        if (lastAppliedUri != null) {
            val lastFolderId = images.firstOrNull { it.imageUri == lastAppliedUri }?.folderId
            val lastFolder = lastFolderId?.let { foldersById[it] }
            if (lastFolder != null && FolderSortOrder.fromId(lastFolder.sortOrder) == FolderSortOrder.NAME) {
                return FolderSortOrder.NAME
            }
        }
        return FolderSortOrder.RANDOM
    }

    private fun pickNextImage(
        pool: List<CandidateImage>,
        sortOrder: FolderSortOrder,
        lastUri: String?,
        avoidRepeat: Boolean
    ): CandidateImage {
        if (pool.size == 1) return pool.first()
        return when (sortOrder) {
            FolderSortOrder.NAME -> {
                val sorted = pool.sortedWith(
                    compareBy<CandidateImage, String>(String.CASE_INSENSITIVE_ORDER) { it.title }
                        .thenBy { it.uri }
                )
                val currentIdx = if (lastUri != null) {
                    sorted.indexOfFirst { it.uri == lastUri }
                } else {
                    -1
                }
                val nextIdx = if (currentIdx in sorted.indices) {
                    (currentIdx + 1) % sorted.size
                } else {
                    0
                }
                sorted[nextIdx]
            }
            FolderSortOrder.RANDOM -> {
                if (avoidRepeat && lastUri != null) {
                    pool.filter { it.uri != lastUri }.ifEmpty { pool }.random()
                } else {
                    pool.random()
                }
            }
        }
    }

    suspend fun getCurrentSettings(): UserSettings = settingsStore.current()

    suspend fun syncSchedulerIfNeeded() {
        val current = settingsStore.current()
        RotationScheduler.syncSchedule(
            context = context,
            enabled = current.autoRotateEnabled,
            intervalSeconds = current.rotationIntervalSeconds,
            onlyWhileScreenOn = current.onlyWhileScreenOn
        )
    }

    suspend fun setAutoRotate(enabled: Boolean) {
        settingsStore.setAutoRotate(enabled)
        val current = settingsStore.current()
        RotationScheduler.syncSchedule(
            context = context,
            enabled = enabled,
            intervalSeconds = current.rotationIntervalSeconds,
            onlyWhileScreenOn = current.onlyWhileScreenOn
        )
    }

    suspend fun setRotationIntervalSeconds(seconds: Long) {
        settingsStore.setRotationIntervalSeconds(seconds)
        val current = settingsStore.current()
        RotationScheduler.syncSchedule(
            context = context,
            enabled = current.autoRotateEnabled,
            intervalSeconds = seconds,
            onlyWhileScreenOn = current.onlyWhileScreenOn
        )
    }

    suspend fun setOnlyWhileScreenOn(enabled: Boolean) {
        settingsStore.setOnlyWhileScreenOn(enabled)
        val current = settingsStore.current()
        RotationScheduler.syncSchedule(
            context = context,
            enabled = current.autoRotateEnabled,
            intervalSeconds = current.rotationIntervalSeconds,
            onlyWhileScreenOn = enabled
        )
    }

    suspend fun setPowerSaverDisableGps(enabled: Boolean) {
        settingsStore.setPowerSaverDisableGps(enabled)
    }

    suspend fun setAvoidRepeat(enabled: Boolean) = settingsStore.setAvoidRepeat(enabled)
    suspend fun setAutoTimeFilter(enabled: Boolean) = settingsStore.setAutoTimeFilter(enabled)
    suspend fun setNightDim(enabled: Boolean) = settingsStore.setNightDim(enabled)
    suspend fun setThemeMode(mode: ThemeMode) = settingsStore.setThemeMode(mode)
    suspend fun setScaleMode(mode: WallpaperScaleMode) = settingsStore.setScaleMode(mode)
    suspend fun setSizeMode(mode: WallpaperSizeMode) = settingsStore.setSizeMode(mode)
    suspend fun setDefaultTarget(target: WallpaperTarget) = settingsStore.setDefaultTarget(target)
    suspend fun setCustomFilterParams(params: FilterParams) = settingsStore.setCustomFilterParams(params)
    suspend fun clearHistory() = historyDao.clearAll()
}
