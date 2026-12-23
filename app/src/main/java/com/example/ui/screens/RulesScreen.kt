package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.LocationZoneEntity
import com.example.data.local.WallpaperRuleEntity
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WallpaperFilterPreset
import com.example.data.model.WallpaperTarget
import com.example.data.model.ZoneIconType
import com.example.engine.RuleEvaluator
import com.example.ui.AppDataUiState
import com.example.ui.components.EmptyStudioCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.phaseAccentColor
import com.example.ui.components.phaseIcon
import com.example.ui.components.zoneIconVector

@Composable
fun RulesScreen(
    appState: AppDataUiState,
    onRefreshLocation: (((Double, Double) -> Unit)?) -> Unit,
    onPermissionResult: () -> Unit,
    onSetZoneOverride: (Long?) -> Unit,
    onSaveZone: (LocationZoneEntity) -> Unit,
    onDeleteZone: (LocationZoneEntity) -> Unit,
    onSaveRule: (WallpaperRuleEntity) -> Unit,
    onToggleRule: (Long, Boolean) -> Unit,
    onDeleteRule: (WallpaperRuleEntity) -> Unit,
    onRunAutoChangeNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingRule by remember { mutableStateOf<WallpaperRuleEntity?>(null) }
    var showNewRuleSheet by remember { mutableStateOf(false) }
    var editingZone by remember { mutableStateOf<LocationZoneEntity?>(null) }
    var showNewZoneSheet by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        onPermissionResult()
        val granted = result[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (granted) {
            onRefreshLocation(null)
        }
    }

    val eval = appState.activeEvaluation
    val currentPhase = eval?.timePhase ?: TimeOfDayPhase.current()
    val folderNamesById = remember(appState.folders) {
        appState.folders.associate { it.id to it.name }
    }
    val zonesById = remember(appState.zones) {
        appState.zones.associateBy { it.id }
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Reglas automáticas",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Asigna carpetas de imágenes según tu ubicación y la hora del día.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live evaluation hero card
            item {
                LiveAutomationBanner(
                    appState = appState,
                    currentPhase = currentPhase,
                    onRefreshLocationClick = {
                        if (appState.settings.powerSaverDisableGps || appState.hasLocationPermission) {
                            onRefreshLocation(null)
                        } else {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                )
                            )
                        }
                    },
                    onRunNow = onRunAutoChangeNow
                )
            }

            // Location zones section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Zonas de ubicación",
                        subtitle = when {
                            appState.settings.powerSaverDisableGps ->
                                "GPS apagado por ahorro de energía · solo selección manual"
                            appState.settings.activeZoneOverrideId != null ->
                                "Zona fijada manualmente (toca de nuevo para modo auto)"
                            else ->
                                "Detección mientras usas la app o ejecutas cambios"
                        },
                        trailing = {
                            TextButton(
                                onClick = { showNewZoneSheet = true },
                                modifier = Modifier.testTag("add_zone_button")
                            ) {
                                Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Nueva")
                            }
                        }
                    )

                    if (appState.zones.isEmpty()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showNewZoneSheet = true }
                                .testTag("empty_zones_card"),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sin zonas guardadas",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Agrega Casa, Trabajo o Gimnasio con GPS para cambiar fondos por lugar.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(end = 6.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = appState.settings.activeZoneOverrideId == null,
                                    onClick = { onSetZoneOverride(null) },
                                    label = { Text("Auto GPS") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.MyLocation,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                            items(appState.zones, key = { it.id }) { zone ->
                                val isActive = eval?.activeZone?.id == zone.id
                                val isManual = appState.settings.activeZoneOverrideId == zone.id
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            onSetZoneOverride(if (isManual) null else zone.id)
                                        }
                                        .testTag("zone_chip_${zone.id}"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isActive) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        width = if (isActive) 1.5.dp else 1.dp,
                                        color = if (isActive) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = zoneIconVector(ZoneIconType.fromId(zone.iconType)),
                                            contentDescription = null,
                                            tint = if (isActive) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                text = zone.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isActive) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            val blockedCount = RuleEvaluator.parseFolderIds(zone.blockedFolderIdsCsv).size
                                            Text(
                                                text = if (blockedCount > 0) {
                                                    "${zone.radiusMeters.toInt()} m · $blockedCount bloq."
                                                } else {
                                                    "${zone.radiusMeters.toInt()} m"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (blockedCount > 0) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        IconButton(onClick = { editingZone = zone }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Editar zona ${zone.name}",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Rules list header
            item {
                SectionHeader(
                    title = "Horarios y condiciones",
                    subtitle = "${appState.rules.count { it.enabled }} activa${if (appState.rules.count { it.enabled } == 1) "" else "s"} de ${appState.rules.size}",
                    trailing = {
                        FilledTonalButton(
                            onClick = { showNewRuleSheet = true },
                            modifier = Modifier.testTag("add_rule_button"),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Regla")
                        }
                    }
                )
            }

            if (appState.rules.isEmpty()) {
                item {
                    EmptyStudioCard(
                        icon = Icons.Rounded.Schedule,
                        title = "Crea tu primera regla inteligente",
                        message = "Combina una o varias carpetas con una franja horaria y una ubicación. Ejemplo: fotos luminosas por la mañana y oscuras en Casa por la noche.",
                        action = {
                            Button(
                                onClick = { showNewRuleSheet = true },
                                modifier = Modifier.testTag("empty_create_rule_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Crear regla")
                            }
                        }
                    )
                }
            } else {
                items(appState.rules, key = { it.id }) { rule ->
                    val isWinning = eval?.matchingRule?.id == rule.id
                    RuleCard(
                        rule = rule,
                        isWinning = isWinning,
                        folderNames = RuleEvaluator.parseFolderIds(rule.folderIdsCsv)
                            .mapNotNull { folderNamesById[it] },
                        zoneName = rule.zoneId?.let { zonesById[it]?.name },
                        onToggle = { enabled -> onToggleRule(rule.id, enabled) },
                        onEdit = { editingRule = rule },
                        onDelete = { onDeleteRule(rule) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showNewZoneSheet || editingZone != null) {
        LocationZoneEditorSheet(
            initialZone = editingZone,
            folders = appState.folders,
            hasLocationPermission = appState.hasLocationPermission,
            isRefreshingLocation = appState.isRefreshingLocation,
            lastLat = appState.settings.lastLatitude,
            lastLng = appState.settings.lastLongitude,
            onRequestLocation = { onCaptured ->
                if (appState.settings.powerSaverDisableGps || appState.hasLocationPermission) {
                    onRefreshLocation(onCaptured)
                } else {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        )
                    )
                }
            },
            onSave = { zone ->
                onSaveZone(zone)
                showNewZoneSheet = false
                editingZone = null
            },
            onDelete = editingZone?.let { z ->
                {
                    onDeleteZone(z)
                    editingZone = null
                }
            },
            onDismiss = {
                showNewZoneSheet = false
                editingZone = null
            }
        )
    }

    if (showNewRuleSheet || editingRule != null) {
        RuleEditorSheet(
            initialRule = editingRule,
            folders = appState.folders,
            activeFolderId = appState.settings.activeFolderId,
            zones = appState.zones,
            onSave = { rule ->
                onSaveRule(rule)
                showNewRuleSheet = false
                editingRule = null
            },
            onDismiss = {
                showNewRuleSheet = false
                editingRule = null
            }
        )
    }
}

@Composable
private fun LiveAutomationBanner(
    appState: AppDataUiState,
    currentPhase: TimeOfDayPhase,
    onRefreshLocationClick: () -> Unit,
    onRunNow: () -> Unit
) {
    val eval = appState.activeEvaluation
    val accent = phaseAccentColor(currentPhase)
    val matchingRule = eval?.matchingRule
    val zoneLabel = eval?.activeZone?.name ?: "Cualquier lugar"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surfaceContainer
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = "${currentPhase.label} · ${eval?.formattedTime ?: "--:--"}",
                        icon = phaseIcon(currentPhase),
                        containerColor = accent.copy(alpha = 0.22f),
                        contentColor = accent
                    )
                    val gpsOff = appState.settings.powerSaverDisableGps
                    StatusPill(
                        text = if (gpsOff && eval?.activeZone == null) "GPS apagado" else zoneLabel,
                        icon = when {
                            gpsOff && eval?.activeZone == null -> Icons.Rounded.LocationOff
                            eval?.activeZone != null -> Icons.Rounded.LocationOn
                            else -> Icons.Rounded.Public
                        },
                        containerColor = if (gpsOff && eval?.activeZone == null) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                        },
                        contentColor = if (gpsOff && eval?.activeZone == null) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                }

                IconButton(
                    onClick = onRefreshLocationClick,
                    modifier = Modifier.testTag("refresh_location_button")
                ) {
                    if (appState.isRefreshingLocation) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (appState.settings.powerSaverDisableGps) {
                                Icons.Rounded.LocationOff
                            } else {
                                Icons.Rounded.MyLocation
                            },
                            contentDescription = if (appState.settings.powerSaverDisableGps) {
                                "GPS apagado por ahorro de energía"
                            } else {
                                "Actualizar ubicación actual"
                            },
                            tint = if (appState.settings.powerSaverDisableGps) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.secondary
                            }
                        )
                    }
                }
            }

            Column {
                Text(
                    text = if (matchingRule != null) {
                        "Regla activa: ${matchingRule.name}"
                    } else {
                        "Sin regla coincidente ahora"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (matchingRule != null) {
                        "Filtro ${WallpaperFilterPreset.fromId(matchingRule.filterPresetId).label} · ${RuleEvaluator.formatTimeRange(matchingRule)}"
                    } else {
                        "Al cambiar ahora se elegirá una foto al azar de tus fuentes con filtro Auto."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onRunNow,
                enabled = !appState.isRunningAutoChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("run_auto_change_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (appState.isRunningAutoChange) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (appState.isRunningAutoChange) "Aplicando regla..." else "Cambiar fondo ahora"
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleCard(
    rule: WallpaperRuleEntity,
    isWinning: Boolean,
    folderNames: List<String>,
    zoneName: String?,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val preset = WallpaperFilterPreset.fromId(rule.filterPresetId)
    val target = WallpaperTarget.fromId(rule.targetId)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onEdit)
            .testTag("rule_card_${rule.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isWinning) 1.5.dp else 1.dp,
            color = if (isWinning) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isWinning) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${RuleEvaluator.formatTimeRange(rule)} · ${RuleEvaluator.formatDaysMask(rule.daysOfWeekMask)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = rule.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("rule_switch_${rule.id}")
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = zoneName ?: "Cualquier lugar",
                    icon = if (zoneName != null) Icons.Rounded.LocationOn else Icons.Rounded.Public,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                StatusPill(
                    text = preset.label,
                    icon = Icons.Rounded.AutoAwesome,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                StatusPill(
                    text = target.label,
                    icon = Icons.Rounded.Smartphone,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                folderNames.forEach { folder ->
                    StatusPill(
                        text = folder,
                        icon = Icons.Rounded.Folder,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isWinning) "Coincide en este momento" else "Prioridad ${rule.priority}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isWinning) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isWinning) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Editar regla ${rule.name}",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar regla ${rule.name}",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
