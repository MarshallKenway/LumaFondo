package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LumaFondoApp
import com.example.data.local.FolderEntity
import com.example.data.local.FolderImageEntity
import com.example.data.local.LocationZoneEntity
import com.example.data.local.UserSettings
import com.example.data.local.WallpaperHistoryEntity
import com.example.data.local.WallpaperRuleEntity
import com.example.data.model.FilterParams
import com.example.data.model.FolderSortOrder
import com.example.data.model.RotationInterval
import com.example.data.model.ThemeMode
import com.example.data.model.WallpaperFilterPreset
import com.example.data.model.WallpaperScaleMode
import com.example.data.model.WallpaperSizeMode
import com.example.data.model.WallpaperTarget
import com.example.engine.ActiveRuleResult
import com.example.engine.ImageFilterEngine
import com.example.engine.LocationHelper
import com.example.engine.RuleEvaluator
import com.example.engine.SafFolderScanner
import com.example.engine.WallpaperApplier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StudioUiState(
    val selectedUri: String = "",
    val selectedTitle: String = "",
    val rawPreviewBitmap: Bitmap? = null,
    val filteredPreviewBitmap: Bitmap? = null,
    val isDecoding: Boolean = false,
    val isApplying: Boolean = false,
    val showLockPreview: Boolean = false,
    val filterParams: FilterParams = FilterParams(),
    val target: WallpaperTarget = WallpaperTarget.BOTH,
    val compareOriginal: Boolean = false,
    val avgLuminance: Float = 0.5f
)

data class AppDataUiState(
    val folders: List<FolderEntity> = emptyList(),
    val zones: List<LocationZoneEntity> = emptyList(),
    val rules: List<WallpaperRuleEntity> = emptyList(),
    val history: List<WallpaperHistoryEntity> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val activeEvaluation: ActiveRuleResult? = null,
    val hasLocationPermission: Boolean = false,
    val isRefreshingLocation: Boolean = false,
    val isRunningAutoChange: Boolean = false,
    val screenWidthPx: Int = 1080,
    val screenHeightPx: Int = 2400
)

class LumaFondoViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LumaFondoApp
    private val repository = app.repository

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _locationPermissionGranted = MutableStateFlow(LocationHelper.hasLocationPermission(app))
    private val _isRefreshingLocation = MutableStateFlow(false)
    private val _isRunningAutoChange = MutableStateFlow(false)

    private var previewRenderJob: Job? = null
    private var filterSaveJob: Job? = null

    private val combinedCore = combine(
        repository.folders,
        repository.zones,
        repository.rules,
        repository.history,
        repository.settings
    ) { folders, zones, rules, history, settings ->
        CoreBundle(folders, zones, rules, history, settings)
    }

    val appState: StateFlow<AppDataUiState> = combine(
        combinedCore,
        _locationPermissionGranted,
        _isRefreshingLocation,
        _isRunningAutoChange
    ) { core, hasLoc, refreshingLoc, runningAuto ->
        val useGps = !core.settings.powerSaverDisableGps
        val evaluation = RuleEvaluator.evaluate(
            rules = core.rules,
            zones = core.zones,
            latitude = if (useGps) core.settings.lastLatitude else null,
            longitude = if (useGps) core.settings.lastLongitude else null,
            overrideZoneId = core.settings.activeZoneOverrideId
        )
        val (screenW, screenH) = WallpaperApplier.getRealScreenResolution(app)
        AppDataUiState(
            folders = core.folders,
            zones = core.zones,
            rules = core.rules,
            history = core.history,
            settings = core.settings,
            activeEvaluation = evaluation,
            hasLocationPermission = hasLoc,
            isRefreshingLocation = refreshingLoc,
            isRunningAutoChange = runningAuto,
            screenWidthPx = screenW,
            screenHeightPx = screenH
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppDataUiState()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeFolderImages: StateFlow<List<FolderImageEntity>> = appState
        .map { state ->
            val validIds = state.folders.map { it.id }.toSet()
            val rawSelected = if (state.settings.separateHomeLockFolders) {
                state.settings.homeFolderIds + state.settings.lockFolderIds
            } else {
                state.settings.activeFolderIds
            }
            val selected = rawSelected.filter { validIds.contains(it) }
            val zone = state.activeEvaluation?.activeZone
            if (zone != null) {
                val blocked = RuleEvaluator.parseFolderIds(zone.blockedFolderIdsCsv).toSet()
                val allowed = RuleEvaluator.parseFolderIds(zone.allowedFolderIdsCsv).toSet()
                selected.filter { id ->
                    !blocked.contains(id) && (!zone.restrictToAllowed || allowed.contains(id))
                }.sorted()
            } else {
                selected.sorted()
            }
        }
        .distinctUntilChanged()
        .flatMapLatest { folderIds ->
            repository.observeImagesForFolders(folderIds)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            val saved = repository.getCurrentSettings()
            _studioState.update { state ->
                state.copy(
                    target = saved.defaultTarget,
                    filterParams = saved.customFilterParams
                )
            }
            renderFilteredPreview()
            repository.syncSchedulerIfNeeded()
        }
        viewModelScope.launch {
            activeFolderImages.collect { images ->
                if (_studioState.value.selectedUri.isBlank() && images.isNotEmpty()) {
                    val first = images.first()
                    selectImage(first.imageUri, first.displayName, suggestedPreset = null)
                }
            }
        }
    }

    fun toggleActiveFolder(folder: FolderEntity) {
        viewModelScope.launch {
            repository.toggleActiveFolder(folder.id)
        }
    }

    fun selectAllActiveFolders() {
        viewModelScope.launch {
            val allIds = appState.value.folders.map { it.id }.toSet()
            repository.setActiveFolderIds(allIds)
            if (allIds.isNotEmpty()) {
                _messages.tryEmit("Todas las carpetas seleccionadas (${allIds.size})")
            }
        }
    }

    fun clearActiveFolders() {
        viewModelScope.launch {
            repository.setActiveFolderIds(emptySet())
            _messages.tryEmit("Selección de carpetas limpiada")
        }
    }

    fun setSeparateHomeLockFolders(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSeparateHomeLockFolders(enabled)
            _messages.tryEmit(
                if (enabled) {
                    "Carpetas independientes activadas para Inicio y Bloqueo"
                } else {
                    "Inicio y Bloqueo volverán a compartir carpetas"
                }
            )
        }
    }

    fun toggleHomeFolder(folder: FolderEntity) {
        viewModelScope.launch { repository.toggleHomeFolder(folder.id) }
    }

    fun toggleLockFolder(folder: FolderEntity) {
        viewModelScope.launch { repository.toggleLockFolder(folder.id) }
    }

    fun selectAllForTarget(target: WallpaperTarget) {
        viewModelScope.launch {
            val allIds = appState.value.folders.map { it.id }.toSet()
            when (target) {
                WallpaperTarget.HOME -> repository.setHomeFolderIds(allIds)
                WallpaperTarget.LOCK -> repository.setLockFolderIds(allIds)
                WallpaperTarget.BOTH -> repository.setActiveFolderIds(allIds)
            }
            if (allIds.isNotEmpty()) {
                val label = when (target) {
                    WallpaperTarget.HOME -> "Inicio"
                    WallpaperTarget.LOCK -> "Bloqueo"
                    WallpaperTarget.BOTH -> "ambas pantallas"
                }
                _messages.tryEmit("Todas las carpetas seleccionadas para $label (${allIds.size})")
            }
        }
    }

    fun clearForTarget(target: WallpaperTarget) {
        viewModelScope.launch {
            when (target) {
                WallpaperTarget.HOME -> repository.setHomeFolderIds(emptySet())
                WallpaperTarget.LOCK -> repository.setLockFolderIds(emptySet())
                WallpaperTarget.BOTH -> repository.setActiveFolderIds(emptySet())
            }
            val label = when (target) {
                WallpaperTarget.HOME -> "Inicio"
                WallpaperTarget.LOCK -> "Bloqueo"
                WallpaperTarget.BOTH -> "ambas pantallas"
            }
            _messages.tryEmit("Selección de $label limpiada")
        }
    }

    fun applyRandomFromActiveSelection(targetOverride: WallpaperTarget? = null) {
        viewModelScope.launch {
            val result = repository.applyRandomFromActiveSelection(targetOverride)
            result.onSuccess { title ->
                _messages.tryEmit("Siguiente fondo aplicado: \"$title\"")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "No hay imágenes disponibles en tu selección")
            }
        }
    }

    fun observeFolderImages(folderId: Long): Flow<List<FolderImageEntity>> =
        repository.observeFolderImages(folderId)

    fun refreshLocationPermissionState() {
        _locationPermissionGranted.value = LocationHelper.hasLocationPermission(app)
    }

    fun selectGalleryUri(uri: Uri) {
        viewModelScope.launch {
            val title = withContext(Dispatchers.IO) {
                SafFolderScanner.getDisplayNameForUri(app, uri)
            }
            selectImage(uri.toString(), title, suggestedPreset = null)
        }
    }

    fun selectImage(
        uri: String,
        title: String,
        suggestedPreset: WallpaperFilterPreset? = null
    ) {
        _studioState.update { state ->
            state.copy(
                selectedUri = uri,
                selectedTitle = title,
                isDecoding = true,
                compareOriginal = false,
                filterParams = if (suggestedPreset != null) {
                    FilterParams(preset = suggestedPreset)
                } else {
                    state.filterParams
                }
            )
        }
        viewModelScope.launch {
            val bitmap = WallpaperApplier.decodeBitmapFromUri(app, uri, maxDimension = 900)
            if (bitmap == null) {
                _studioState.update { it.copy(isDecoding = false) }
                _messages.tryEmit("No se pudo cargar la imagen seleccionada")
                return@launch
            }
            val luma = withContext(Dispatchers.Default) {
                ImageFilterEngine.estimateAverageLuminance(bitmap)
            }
            _studioState.update {
                it.copy(
                    rawPreviewBitmap = bitmap,
                    avgLuminance = luma,
                    isDecoding = false
                )
            }
            renderFilteredPreview()
        }
    }

    fun selectPreset(preset: WallpaperFilterPreset) {
        val updated = FilterParams(preset = preset, intensity = 1f)
        _studioState.update {
            it.copy(
                filterParams = updated,
                compareOriginal = false
            )
        }
        persistFilterParams(updated, debounce = false)
        renderFilteredPreview()
    }

    fun updateFilterParams(transform: (FilterParams) -> FilterParams) {
        val updated = transform(_studioState.value.filterParams)
        _studioState.update {
            it.copy(filterParams = updated, compareOriginal = false)
        }
        persistFilterParams(updated, debounce = true)
        renderFilteredPreview()
    }

    fun resetAdjustments() {
        val updated = FilterParams(preset = _studioState.value.filterParams.preset, intensity = 1f)
        _studioState.update {
            it.copy(filterParams = updated)
        }
        persistFilterParams(updated, debounce = false)
        renderFilteredPreview()
    }

    fun setTarget(target: WallpaperTarget) {
        _studioState.update { it.copy(target = target) }
        viewModelScope.launch {
            repository.setDefaultTarget(target)
        }
    }

    private fun persistFilterParams(params: FilterParams, debounce: Boolean) {
        filterSaveJob?.cancel()
        filterSaveJob = viewModelScope.launch {
            if (debounce) delay(180L)
            repository.setCustomFilterParams(params)
        }
    }

    fun setShowLockPreview(lock: Boolean) {
        _studioState.update { it.copy(showLockPreview = lock) }
    }

    fun setCompareOriginal(compare: Boolean) {
        _studioState.update { it.copy(compareOriginal = compare) }
    }

    private fun renderFilteredPreview() {
        previewRenderJob?.cancel()
        previewRenderJob = viewModelScope.launch {
            val current = _studioState.value
            val raw = current.rawPreviewBitmap ?: return@launch
            val settings = appState.value.settings
            val filtered = withContext(Dispatchers.Default) {
                ImageFilterEngine.applyFilter(
                    source = raw,
                    params = current.filterParams,
                    autoTimeFilterEnabled = settings.autoTimeFilterEnabled,
                    nightDimEnabled = settings.nightDimEnabled
                )
            }
            _studioState.update { it.copy(filteredPreviewBitmap = filtered) }
        }
    }

    fun applyCurrentWallpaper() {
        val state = _studioState.value
        if (state.selectedUri.isBlank() || state.isApplying) return
        viewModelScope.launch {
            filterSaveJob?.cancel()
            repository.setDefaultTarget(state.target)
            repository.setCustomFilterParams(state.filterParams)
            _studioState.update { it.copy(isApplying = true) }
            val result = repository.applyManualWallpaper(
                uriString = state.selectedUri,
                title = state.selectedTitle.ifBlank { "Fondo personalizado" },
                filterParams = state.filterParams,
                target = state.target,
                ruleName = "Estudio manual"
            )
            _studioState.update { it.copy(isApplying = false) }
            if (result.isSuccess) {
                _messages.tryEmit("Fondo aplicado en ${state.target.label.lowercase()}")
            } else {
                _messages.tryEmit("No se pudo aplicar el fondo: ${result.exceptionOrNull()?.localizedMessage ?: "error"}")
            }
        }
    }

    fun addSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            val result = repository.addSafFolder(treeUri)
            result.onSuccess { folder ->
                _messages.tryEmit("Carpeta \"${folder.name}\" añadida (${folder.imageCount} fotos)")
            }.onFailure {
                _messages.tryEmit("No se pudo acceder a la carpeta seleccionada")
            }
        }
    }

    fun createCollection(name: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val result = repository.createCustomCollection(name, uris)
            result.onSuccess { folder ->
                _messages.tryEmit("Colección \"${folder.name}\" creada (${folder.imageCount} fotos)")
            }.onFailure {
                _messages.tryEmit("Error al crear la colección")
            }
        }
    }

    fun rescanFolder(folder: FolderEntity) {
        viewModelScope.launch {
            val count = repository.rescanFolder(folder)
            _messages.tryEmit("\"${folder.name}\" actualizada: $count fotos")
        }
    }

    fun renameFolder(folder: FolderEntity, newName: String) {
        viewModelScope.launch {
            repository.renameFolder(folder, newName)
            _messages.tryEmit("Nombre actualizado")
        }
    }

    fun setFolderSortOrder(folder: FolderEntity, sortOrder: FolderSortOrder) {
        viewModelScope.launch {
            repository.setFolderSortOrder(folder, sortOrder)
            _messages.tryEmit("\"${folder.name}\": presentación ${sortOrder.label.lowercase()}")
        }
    }

    fun deleteFolder(folder: FolderEntity) {
        viewModelScope.launch {
            repository.deleteFolder(folder)
            _messages.tryEmit("Carpeta eliminada de LumaFondo")
        }
    }

    fun applyRandomFromFolder(folderId: Long, folderName: String) {
        viewModelScope.launch {
            val result = repository.applyRandomFromFolder(folderId)
            result.onSuccess { title ->
                _messages.tryEmit("Fondo aplicado: \"$title\" de $folderName")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "No hay imágenes en $folderName")
            }
        }
    }

    fun saveZone(zone: LocationZoneEntity) {
        viewModelScope.launch {
            repository.saveZone(zone)
            _messages.tryEmit("Zona \"${zone.name}\" guardada")
        }
    }

    fun deleteZone(zone: LocationZoneEntity) {
        viewModelScope.launch {
            repository.deleteZone(zone)
            _messages.tryEmit("Zona eliminada")
        }
    }

    fun setZoneOverride(zoneId: Long?) {
        viewModelScope.launch {
            repository.setZoneOverride(zoneId)
            val label = if (zoneId == null) {
                "Detección automática de zona activada"
            } else {
                val name = appState.value.zones.firstOrNull { it.id == zoneId }?.name ?: "Zona"
                "Zona fijada: $name"
            }
            _messages.tryEmit(label)
        }
    }

    fun refreshCurrentLocation(onCoordsCaptured: ((Double, Double) -> Unit)? = null) {
        if (appState.value.settings.powerSaverDisableGps) {
            _messages.tryEmit("GPS apagado en «Ahorrar más energía». Desactívalo en Ajustes para usar ubicación.")
            return
        }
        refreshLocationPermissionState()
        viewModelScope.launch {
            _isRefreshingLocation.value = true
            val result = repository.refreshLocation()
            _isRefreshingLocation.value = false
            result.onSuccess { (lat, lng) ->
                onCoordsCaptured?.invoke(lat, lng)
                _messages.tryEmit(
                    String.format("Ubicación actualizada (%.4f, %.4f)", lat, lng)
                )
            }.onFailure {
                _messages.tryEmit("Activa el GPS o concede permiso de ubicación")
            }
        }
    }

    fun saveRule(rule: WallpaperRuleEntity) {
        viewModelScope.launch {
            repository.saveRule(rule)
            _messages.tryEmit("Regla \"${rule.name}\" guardada")
        }
    }

    fun toggleRule(ruleId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleRule(ruleId, enabled)
        }
    }

    fun deleteRule(rule: WallpaperRuleEntity) {
        viewModelScope.launch {
            repository.deleteRule(rule)
            _messages.tryEmit("Regla eliminada")
        }
    }

    fun runAutomaticChangeNow() {
        if (_isRunningAutoChange.value) return
        viewModelScope.launch {
            _isRunningAutoChange.value = true
            val useGps = !appState.value.settings.powerSaverDisableGps &&
                LocationHelper.hasLocationPermission(app)
            val result = repository.runAutomaticChange(refreshLocation = useGps)
            _isRunningAutoChange.value = false
            result.onSuccess { title ->
                _messages.tryEmit("Fondo cambiado automáticamente: \"$title\"")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "No se pudo cambiar el fondo automáticamente")
            }
        }
    }

    fun reapplyFromHistory(entry: WallpaperHistoryEntity) {
        viewModelScope.launch {
            val preset = WallpaperFilterPreset.fromId(entry.filterPresetId)
            val target = WallpaperTarget.fromId(entry.targetId)
            val res = repository.applyManualWallpaper(
                uriString = entry.imageUri,
                title = entry.title,
                filterParams = FilterParams(preset = preset),
                target = target,
                ruleName = "Desde historial"
            )
            if (res.isSuccess) {
                _messages.tryEmit("Reaplicado \"${entry.title}\"")
            } else {
                _messages.tryEmit("Esta imagen ya no está disponible")
            }
        }
    }

    fun setAutoRotate(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoRotate(enabled)
            val s = appState.value.settings
            val intervalLabel = RotationInterval.fromSeconds(s.rotationIntervalSeconds).label
            val message = if (!enabled) {
                "Rotación automática desactivada"
            } else if (s.onlyWhileScreenOn) {
                "Rotación activa cada $intervalLabel (solo con pantalla encendida)"
            } else {
                "Rotación activa cada $intervalLabel"
            }
            _messages.tryEmit(message)
        }
    }

    fun setRotationIntervalSeconds(seconds: Long) {
        viewModelScope.launch {
            repository.setRotationIntervalSeconds(seconds)
            val label = RotationInterval.fromSeconds(seconds).label
            _messages.tryEmit("Intervalo actualizado: cada $label")
        }
    }

    fun setOnlyWhileScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            repository.setOnlyWhileScreenOn(enabled)
            _messages.tryEmit(
                if (enabled) {
                    "Solo cambiará con la pantalla encendida"
                } else {
                    "Seguirá cambiando aunque la pantalla esté bloqueada"
                }
            )
        }
    }

    fun setPowerSaverDisableGps(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPowerSaverDisableGps(enabled)
            _messages.tryEmit(
                if (enabled) {
                    "Ahorro máximo activo: funciones de GPS apagadas"
                } else {
                    "Funciones de GPS reactivadas"
                }
            )
        }
    }

    fun setAvoidRepeat(enabled: Boolean) {
        viewModelScope.launch { repository.setAvoidRepeat(enabled) }
    }

    fun setAutoTimeFilter(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoTimeFilter(enabled)
            renderFilteredPreview()
        }
    }

    fun setNightDim(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNightDim(enabled)
            renderFilteredPreview()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setScaleMode(mode: WallpaperScaleMode) {
        viewModelScope.launch {
            repository.setScaleMode(mode)
            _messages.tryEmit("Formato de imagen: ${mode.label}")
        }
    }

    fun setSizeMode(mode: WallpaperSizeMode) {
        viewModelScope.launch {
            repository.setSizeMode(mode)
            _messages.tryEmit("Tamaño: ${mode.title}")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _messages.tryEmit("Historial borrado")
        }
    }

    private data class CoreBundle(
        val folders: List<FolderEntity>,
        val zones: List<LocationZoneEntity>,
        val rules: List<WallpaperRuleEntity>,
        val history: List<WallpaperHistoryEntity>,
        val settings: UserSettings
    )
}
