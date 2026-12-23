package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.FolderEntity
import com.example.data.local.FolderImageEntity
import com.example.data.model.FolderSortOrder
import com.example.data.model.WallpaperFilterPreset
import com.example.data.model.WallpaperTarget
import com.example.engine.RuleEvaluator
import com.example.ui.AppDataUiState
import com.example.ui.components.EmptyStudioCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    appState: AppDataUiState,
    observeFolderImages: (Long) -> Flow<List<FolderImageEntity>>,
    onAddSafFolder: (Uri) -> Unit,
    onCreateCollection: (String, List<Uri>) -> Unit,
    onToggleActiveFolder: (FolderEntity) -> Unit,
    onSetSeparateHomeLock: (Boolean) -> Unit,
    onToggleHomeFolder: (FolderEntity) -> Unit,
    onToggleLockFolder: (FolderEntity) -> Unit,
    onSelectAllFolders: () -> Unit,
    onClearActiveFolders: () -> Unit,
    onSelectAllForTarget: (WallpaperTarget) -> Unit,
    onClearForTarget: (WallpaperTarget) -> Unit,
    onApplyRandomSelection: (WallpaperTarget?) -> Unit,
    onRescanFolder: (FolderEntity) -> Unit,
    onRenameFolder: (FolderEntity, String) -> Unit,
    onSetFolderSortOrder: (FolderEntity, FolderSortOrder) -> Unit,
    onDeleteFolder: (FolderEntity) -> Unit,
    onApplyRandomFromFolder: (Long, String) -> Unit,
    onOpenImageInStudio: (String, String, WallpaperFilterPreset?) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingCollectionUris by remember { mutableStateOf<List<Uri>?>(null) }
    var renameTarget by remember { mutableStateOf<FolderEntity?>(null) }
    var inspectedFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var activeEditTarget by remember { mutableStateOf(WallpaperTarget.HOME) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onAddSafFolder(uri)
        }
    }

    val multiPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingCollectionUris = uris
        }
    }

    val ruleCountByFolderId = remember(appState.rules) {
        val counts = mutableMapOf<Long, Int>()
        appState.rules.forEach { rule ->
            RuleEvaluator.parseFolderIds(rule.folderIdsCsv).forEach { id ->
                counts[id] = (counts[id] ?: 0) + 1
            }
        }
        counts
    }

    val activeZone = appState.activeEvaluation?.activeZone
    val zoneBlockedIds = remember(activeZone) {
        activeZone?.let { RuleEvaluator.parseFolderIds(it.blockedFolderIdsCsv).toSet() } ?: emptySet()
    }
    val zoneAllowedIds = remember(activeZone) {
        activeZone?.let { RuleEvaluator.parseFolderIds(it.allowedFolderIdsCsv).toSet() } ?: emptySet()
    }

    val isSeparate = appState.settings.separateHomeLockFolders
    val homeSelectedIds = appState.settings.homeFolderIds
    val lockSelectedIds = appState.settings.lockFolderIds
    val editingIds = remember(isSeparate, activeEditTarget, appState.settings.activeFolderIds, homeSelectedIds, lockSelectedIds) {
        if (!isSeparate) {
            appState.settings.activeFolderIds
        } else if (activeEditTarget == WallpaperTarget.HOME) {
            homeSelectedIds
        } else {
            lockSelectedIds
        }
    }
    val homeCount = remember(appState.folders, homeSelectedIds) {
        appState.folders.count { homeSelectedIds.contains(it.id) }
    }
    val lockCount = remember(appState.folders, lockSelectedIds) {
        appState.folders.count { lockSelectedIds.contains(it.id) }
    }
    val selectedFolders = remember(appState.folders, editingIds) {
        appState.folders.filter { editingIds.contains(it.id) }
    }
    val totalSelectedPhotos = remember(selectedFolders) {
        selectedFolders.sumOf { it.imageCount }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text(
                            text = "Carpetas de imágenes",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Marca una o varias carpetas para combinar sus fotos en la presentación aleatoria y en el estudio.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { folderPickerLauncher.launch(null) },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("add_saf_folder_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Añadir carpeta", maxLines = 1)
                        }

                        FilledTonalButton(
                            onClick = {
                                multiPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("create_collection_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Collections,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Crear colección", maxLines = 1)
                        }
                    }
                }
            }

            if (appState.folders.isNotEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSeparate) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Carpetas independientes",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Elige carpetas distintas para Inicio y Bloqueo",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Switch(
                                    checked = isSeparate,
                                    onCheckedChange = onSetSeparateHomeLock,
                                    modifier = Modifier.testTag("separate_home_lock_switch")
                                )
                            }

                            if (isSeparate) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = activeEditTarget == WallpaperTarget.HOME,
                                        onClick = { activeEditTarget = WallpaperTarget.HOME },
                                        label = { Text("Inicio ($homeCount)", maxLines = 1) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Home,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("folder_target_home")
                                    )
                                    FilterChip(
                                        selected = activeEditTarget == WallpaperTarget.LOCK,
                                        onClick = { activeEditTarget = WallpaperTarget.LOCK },
                                        label = { Text("Bloqueo ($lockCount)", maxLines = 1) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("folder_target_lock")
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    val allByName = selectedFolders.isNotEmpty() && selectedFolders.all {
                        FolderSortOrder.fromId(it.sortOrder) == FolderSortOrder.NAME
                    }
                    MultiSelectionSummaryBanner(
                        selectedCount = selectedFolders.size,
                        totalPhotos = totalSelectedPhotos,
                        allByName = allByName,
                        targetLabel = if (isSeparate) activeEditTarget.label else null,
                        activeZoneName = activeZone?.name,
                        previewUri = selectedFolders.firstOrNull { it.previewUri != null }?.previewUri,
                        onApplyRandom = {
                            onApplyRandomSelection(if (isSeparate) activeEditTarget else null)
                        }
                    )
                }
            }

            item {
                SectionHeader(
                    title = "Tus carpetas (${appState.folders.size})",
                    subtitle = when {
                        appState.folders.isEmpty() -> "Sin carpetas conectadas todavía"
                        isSeparate -> "Editando selección de ${activeEditTarget.label}"
                        else -> "Marca las que quieras usar para el fondo aleatorio"
                    },
                    trailing = if (appState.folders.size >= 2) {
                        {
                            Row {
                                val allSelected = selectedFolders.size == appState.folders.size
                                TextButton(
                                    onClick = {
                                        if (isSeparate) {
                                            if (allSelected) {
                                                onClearForTarget(activeEditTarget)
                                            } else {
                                                onSelectAllForTarget(activeEditTarget)
                                            }
                                        } else {
                                            if (allSelected) onClearActiveFolders() else onSelectAllFolders()
                                        }
                                    },
                                    modifier = Modifier.testTag("toggle_all_folders_button")
                                ) {
                                    Text(if (allSelected) "Ninguna" else "Todas")
                                }
                            }
                        }
                    } else null
                )
            }

            if (appState.folders.isEmpty()) {
                item {
                    EmptyStudioCard(
                        icon = Icons.Rounded.Folder,
                        title = "Aún no has seleccionado ninguna carpeta",
                        message = "Toca «Añadir carpeta» para elegir álbumes de tu galería o «Crear colección» para agrupar varias fotos. Luego podrás seleccionar varias a la vez.",
                        action = {
                            TextButton(
                                onClick = { folderPickerLauncher.launch(null) },
                                modifier = Modifier.testTag("empty_connect_folder_button")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Elegir carpeta ahora")
                            }
                        }
                    )
                }
            } else {
                items(appState.folders, key = { it.id }) { folder ->
                    val isBlockedInZone = activeZone != null && (
                        zoneBlockedIds.contains(folder.id) ||
                            (activeZone.restrictToAllowed && !zoneAllowedIds.contains(folder.id))
                        )
                    val inHome = homeSelectedIds.contains(folder.id)
                    val inLock = lockSelectedIds.contains(folder.id)
                    val isSelected = if (isSeparate) {
                        if (activeEditTarget == WallpaperTarget.HOME) inHome else inLock
                    } else {
                        appState.settings.activeFolderIds.contains(folder.id)
                    }
                    UserFolderCard(
                        folder = folder,
                        isSelected = isSelected,
                        isSeparateMode = isSeparate,
                        inHome = inHome,
                        inLock = inLock,
                        blockedInZoneName = if (isBlockedInZone) activeZone?.name else null,
                        rulesCount = ruleCountByFolderId[folder.id] ?: 0,
                        onToggleSelect = {
                            if (isSeparate) {
                                if (activeEditTarget == WallpaperTarget.HOME) {
                                    onToggleHomeFolder(folder)
                                } else {
                                    onToggleLockFolder(folder)
                                }
                            } else {
                                onToggleActiveFolder(folder)
                            }
                        },
                        onToggleHome = { onToggleHomeFolder(folder) },
                        onToggleLock = { onToggleLockFolder(folder) },
                        onInspect = { inspectedFolder = folder },
                        onApplyRandom = { onApplyRandomFromFolder(folder.id, folder.name) },
                        onRescan = { onRescanFolder(folder) },
                        onRename = { renameTarget = folder },
                        onSetSortOrder = { order -> onSetFolderSortOrder(folder, order) },
                        onDelete = { onDeleteFolder(folder) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    // Create collection name dialog
    pendingCollectionUris?.let { uris ->
        var name by remember { mutableStateOf("Favoritos") }
        AlertDialog(
            onDismissRequest = { pendingCollectionUris = null },
            title = { Text("Nueva colección (${uris.size} fotos)") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la colección") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("collection_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateCollection(name, uris)
                        pendingCollectionUris = null
                    },
                    modifier = Modifier.testTag("confirm_create_collection_button")
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCollectionUris = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Rename folder dialog
    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Renombrar carpeta") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nuevo nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameFolder(target, name)
                    renameTarget = null
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Inspect user folder images sheet
    inspectedFolder?.let { folder ->
        val imagesFlow = remember(folder.id) { observeFolderImages(folder.id) }
        val images by imagesFlow.collectAsState(initial = emptyList())

        ModalBottomSheet(
            onDismissRequest = { inspectedFolder = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${images.size} imágenes · Toca una para editar en el estudio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (folder.isSafFolder) {
                        IconButton(onClick = { onRescanFolder(folder) }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Re-escanear carpeta")
                        }
                    }
                }

                if (images.isEmpty()) {
                    EmptyStudioCard(
                        icon = Icons.Rounded.PhotoLibrary,
                        title = "No se encontraron imágenes",
                        message = "Asegúrate de que esta carpeta contenga archivos JPG, PNG o WEBP."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 104.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(images, key = { it.id }) { img ->
                            Box(
                                modifier = Modifier
                                    .aspectRatio(0.72f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onOpenImageInStudio(img.imageUri, img.displayName, null)
                                        inspectedFolder = null
                                    }
                            ) {
                                AsyncImage(
                                    model = img.imageUri,
                                    contentDescription = img.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiSelectionSummaryBanner(
    selectedCount: Int,
    totalPhotos: Int,
    allByName: Boolean,
    targetLabel: String?,
    activeZoneName: String?,
    previewUri: String?,
    onApplyRandom: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_folders_banner"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (selectedCount > 0) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = if (selectedCount > 0) 0.14f else 0.04f),
                            MaterialTheme.colorScheme.surfaceContainer
                        )
                    )
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (previewUri != null) {
                    AsyncImage(
                        model = previewUri,
                        contentDescription = "Vista previa de selección activa",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Wallpaper,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = if (selectedCount == 0) {
                            if (targetLabel != null) "Sin $targetLabel" else "Sin selección"
                        } else {
                            val suffix = if (targetLabel != null) " · $targetLabel" else ""
                            "$selectedCount activa${if (selectedCount == 1) "" else "s"}$suffix"
                        },
                        icon = Icons.Rounded.CheckCircle,
                        containerColor = if (selectedCount > 0) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (selectedCount > 0) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (!activeZoneName.isNullOrBlank()) {
                        StatusPill(
                            text = activeZoneName,
                            icon = Icons.Rounded.LocationOn,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (selectedCount > 0) {
                        val scope = targetLabel?.let { " para $it" } ?: ""
                        if (allByName) {
                            "$totalPhotos fotos por nombre$scope"
                        } else {
                            "$totalPhotos fotos aleatorias$scope"
                        }
                    } else {
                        if (targetLabel != null) {
                            "Selecciona carpetas para $targetLabel"
                        } else {
                            "Selecciona una o varias carpetas abajo"
                        }
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onApplyRandom,
                enabled = selectedCount > 0 && totalPhotos > 0,
                modifier = Modifier.testTag("apply_random_selection_button")
            ) {
                Icon(
                    imageVector = if (allByName) Icons.Rounded.SkipNext else Icons.Rounded.Shuffle,
                    contentDescription = if (allByName) {
                        "Aplicar siguiente imagen por nombre"
                    } else {
                        "Aplicar fondo aleatorio de las carpetas seleccionadas"
                    },
                    tint = if (selectedCount > 0 && totalPhotos > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    }
                )
            }
        }
    }
}

@Composable
private fun UserFolderCard(
    folder: FolderEntity,
    isSelected: Boolean,
    isSeparateMode: Boolean,
    inHome: Boolean,
    inLock: Boolean,
    blockedInZoneName: String?,
    rulesCount: Int,
    onToggleSelect: () -> Unit,
    onToggleHome: () -> Unit,
    onToggleLock: () -> Unit,
    onInspect: () -> Unit,
    onApplyRandom: () -> Unit,
    onRescan: () -> Unit,
    onRename: () -> Unit,
    onSetSortOrder: (FolderSortOrder) -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val sortOrder = FolderSortOrder.fromId(folder.sortOrder)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onInspect)
            .testTag("folder_card_${folder.id}"),
        shape = RoundedCornerShape(22.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                modifier = Modifier.testTag("select_active_folder_${folder.id}")
            )

            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (folder.previewUri != null) {
                    AsyncImage(
                        model = folder.previewUri,
                        contentDescription = folder.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (folder.isSafFolder) Icons.Rounded.Folder else Icons.Rounded.Collections,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${folder.imageCount} fotos · ${if (folder.isSafFolder) "Carpeta local" else "Colección"} · ${sortOrder.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (blockedInZoneName != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "No se usa en \"$blockedInZoneName\"",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (isSeparateMode) {
                    val badges = buildList {
                        if (inHome) add("Inicio")
                        if (inLock) add("Bloqueo")
                    }
                    Text(
                        text = when {
                            badges.isNotEmpty() && rulesCount > 0 ->
                                "${badges.joinToString(" · ")} · $rulesCount regla${if (rulesCount > 1) "s" else ""}"
                            badges.isNotEmpty() -> "Activa en: ${badges.joinToString(" y ")}"
                            rulesCount > 0 -> "Usada en $rulesCount regla${if (rulesCount > 1) "s" else ""}"
                            else -> "Sin asignar"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (badges.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (badges.isNotEmpty()) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = when {
                            isSelected && rulesCount > 0 -> "Activa · En $rulesCount regla${if (rulesCount > 1) "s" else ""}"
                            isSelected -> "Incluida en fondo aleatorio"
                            rulesCount > 0 -> "Usada en $rulesCount regla${if (rulesCount > 1) "s" else ""}"
                            else -> "Desmarcada"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }

            IconButton(
                onClick = onApplyRandom,
                modifier = Modifier.testTag("folder_next_button_${folder.id}")
            ) {
                Icon(
                    imageVector = if (sortOrder == FolderSortOrder.NAME) {
                        Icons.Rounded.SkipNext
                    } else {
                        Icons.Rounded.Shuffle
                    },
                    contentDescription = if (sortOrder == FolderSortOrder.NAME) {
                        "Aplicar siguiente imagen por nombre de ${folder.name}"
                    } else {
                        "Aplicar imagen aleatoria de ${folder.name}"
                    },
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("folder_options_button_${folder.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Opciones de carpeta",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (isSeparateMode) {
                        DropdownMenuItem(
                            text = { Text(if (inHome) "Quitar de Inicio" else "Incluir en Inicio") },
                            leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                            trailingIcon = if (inHome) {
                                { Icon(Icons.Rounded.Check, contentDescription = "Activa en Inicio", tint = MaterialTheme.colorScheme.primary) }
                            } else null,
                            onClick = {
                                menuExpanded = false
                                onToggleHome()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (inLock) "Quitar de Bloqueo" else "Incluir en Bloqueo") },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                            trailingIcon = if (inLock) {
                                { Icon(Icons.Rounded.Check, contentDescription = "Activa en Bloqueo", tint = MaterialTheme.colorScheme.primary) }
                            } else null,
                            onClick = {
                                menuExpanded = false
                                onToggleLock()
                            }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text(if (isSelected) "Quitar de selección" else "Incluir en selección") },
                            leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onToggleSelect()
                            }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        text = { Text("Presentación: Aleatorio") },
                        leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null) },
                        trailingIcon = if (sortOrder == FolderSortOrder.RANDOM) {
                            { Icon(Icons.Rounded.Check, contentDescription = "Seleccionado", tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            menuExpanded = false
                            onSetSortOrder(FolderSortOrder.RANDOM)
                        },
                        modifier = Modifier.testTag("folder_sort_random_${folder.id}")
                    )
                    DropdownMenuItem(
                        text = { Text("Presentación: Por nombre") },
                        leadingIcon = { Icon(Icons.Rounded.SortByAlpha, contentDescription = null) },
                        trailingIcon = if (sortOrder == FolderSortOrder.NAME) {
                            { Icon(Icons.Rounded.Check, contentDescription = "Seleccionado", tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            menuExpanded = false
                            onSetSortOrder(FolderSortOrder.NAME)
                        },
                        modifier = Modifier.testTag("folder_sort_name_${folder.id}")
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    if (folder.isSafFolder) {
                        DropdownMenuItem(
                            text = { Text("Re-escanear") },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onRescan()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Renombrar") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Quitar") },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}
