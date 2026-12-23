package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FolderEntity
import com.example.data.local.LocationZoneEntity
import com.example.data.local.WallpaperRuleEntity
import com.example.data.model.BuiltinGallery
import com.example.data.model.TimeSlotPreset
import com.example.data.model.WallpaperFilterPreset
import com.example.data.model.WallpaperTarget
import com.example.data.model.ZoneIconType
import com.example.engine.RuleEvaluator
import com.example.ui.components.zoneIconVector
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LocationZoneEditorSheet(
    initialZone: LocationZoneEntity?,
    hasLocationPermission: Boolean,
    isRefreshingLocation: Boolean,
    lastLat: Double?,
    lastLng: Double?,
    onRequestLocation: (((Double, Double) -> Unit)?) -> Unit,
    onSave: (LocationZoneEntity) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialZone?.name ?: "Casa") }
    var iconType by remember { mutableStateOf(ZoneIconType.fromId(initialZone?.iconType ?: "home")) }
    var latText by remember {
        mutableStateOf(
            (initialZone?.latitude ?: lastLat)?.let { String.format(Locale.US, "%.5f", it) }.orEmpty()
        )
    }
    var lngText by remember {
        mutableStateOf(
            (initialZone?.longitude ?: lastLng)?.let { String.format(Locale.US, "%.5f", it) }.orEmpty()
        )
    }
    var radius by remember { mutableFloatStateOf(initialZone?.radiusMeters ?: 250f) }

    androidx.compose.runtime.LaunchedEffect(lastLat, lastLng) {
        if (latText.isBlank() && lastLat != null) {
            latText = String.format(Locale.US, "%.5f", lastLat)
        }
        if (lngText.isBlank() && lastLng != null) {
            lngText = String.format(Locale.US, "%.5f", lastLng)
        }
    }

    val parsedLat = latText.replace(',', '.').toDoubleOrNull()
    val parsedLng = lngText.replace(',', '.').toDoubleOrNull()
    val canSave = name.isNotBlank() && parsedLat != null && parsedLng != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initialZone == null) "Nueva zona de ubicación" else "Editar zona",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre (ej. Casa, Trabajo)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("zone_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Icono", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ZoneIconType.entries.forEach { type ->
                        FilterChip(
                            selected = iconType == type,
                            onClick = {
                                iconType = type
                                if (initialZone == null && name.isBlank()) name = type.label
                            },
                            label = { Text(type.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = zoneIconVector(type),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            FilledTonalButton(
                onClick = {
                    onRequestLocation { lat, lng ->
                        latText = String.format(Locale.US, "%.5f", lat)
                        lngText = String.format(Locale.US, "%.5f", lng)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("capture_gps_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isRefreshingLocation) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (hasLocationPermission) "Usar mi ubicación actual" else "Permitir y capturar GPS"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it },
                    label = { Text("Latitud") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = lngText,
                    onValueChange = { lngText = it },
                    label = { Text("Longitud") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Radio de detección", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "${radius.toInt()} m",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = radius,
                    onValueChange = { radius = it },
                    valueRange = 100f..5000f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        onSave(
                            LocationZoneEntity(
                                id = initialZone?.id ?: 0L,
                                name = name.trim(),
                                latitude = parsedLat ?: 0.0,
                                longitude = parsedLng ?: 0.0,
                                radiusMeters = radius,
                                iconType = iconType.id
                            )
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier.testTag("save_zone_button")
                ) {
                    Text("Guardar")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RuleEditorSheet(
    initialRule: WallpaperRuleEntity?,
    folders: List<FolderEntity>,
    zones: List<LocationZoneEntity>,
    onSave: (WallpaperRuleEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialRule?.name ?: "") }
    var selectedFolderIds by remember {
        mutableStateOf(
            if (initialRule != null) {
                RuleEvaluator.parseFolderIds(initialRule.folderIdsCsv).toSet()
            } else {
                setOf(BuiltinGallery.BUILTIN_FOLDER_ID)
            }
        )
    }
    var selectedZoneId by remember { mutableStateOf(initialRule?.zoneId) }
    var startHour by remember { mutableIntStateOf(initialRule?.startHour ?: 6) }
    var startMinute by remember { mutableIntStateOf(initialRule?.startMinute ?: 0) }
    var endHour by remember { mutableIntStateOf(initialRule?.endHour ?: 12) }
    var endMinute by remember { mutableIntStateOf(initialRule?.endMinute ?: 0) }
    var daysMask by remember { mutableIntStateOf(initialRule?.daysOfWeekMask ?: 0b1111111) }
    var filterPreset by remember {
        mutableStateOf(WallpaperFilterPreset.fromId(initialRule?.filterPresetId ?: "auto_smart"))
    }
    var target by remember {
        mutableStateOf(WallpaperTarget.fromId(initialRule?.targetId ?: "both"))
    }
    var priority by remember { mutableIntStateOf(initialRule?.priority ?: 2) }

    val dayLabels = listOf("L", "M", "X", "J", "V", "S", "D")
    val canSave = name.isNotBlank() && selectedFolderIds.isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (initialRule == null) "Nueva regla automática" else "Editar regla",
                style = MaterialTheme.typography.titleLarge
            )

            // Quick templates when creating a new rule
            if (initialRule == null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Plantillas rápidas",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                name = "Mañana luminosa"
                                startHour = 6; startMinute = 0; endHour = 12; endMinute = 0
                                filterPreset = WallpaperFilterPreset.AUTO_SMART
                            },
                            label = { Text("Mañana") },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                name = "Atardecer cálido"
                                startHour = 18; startMinute = 0; endHour = 21; endMinute = 0
                                filterPreset = WallpaperFilterPreset.GOLDEN_HOUR
                            },
                            label = { Text("Atardecer") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                name = "Noche AMOLED"
                                startHour = 21; startMinute = 0; endHour = 6; endMinute = 0
                                filterPreset = WallpaperFilterPreset.AMOLED_NIGHT
                            },
                            label = { Text("Noche") }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre de la regla") },
                placeholder = { Text("Ej. Casa por la noche") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_name_input")
            )

            // Folders multi-select
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Carpetas fuente (${selectedFolderIds.size})",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val builtinSelected = selectedFolderIds.contains(BuiltinGallery.BUILTIN_FOLDER_ID)
                    FilterChip(
                        selected = builtinSelected,
                        onClick = {
                            selectedFolderIds = if (builtinSelected) {
                                selectedFolderIds - BuiltinGallery.BUILTIN_FOLDER_ID
                            } else {
                                selectedFolderIds + BuiltinGallery.BUILTIN_FOLDER_ID
                            }
                        },
                        label = { Text("Galería integrada") },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    folders.forEach { folder ->
                        val isSel = selectedFolderIds.contains(folder.id)
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                selectedFolderIds = if (isSel) {
                                    selectedFolderIds - folder.id
                                } else {
                                    selectedFolderIds + folder.id
                                }
                            },
                            label = { Text("${folder.name} (${folder.imageCount})") },
                            leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }

            // Location zone selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ubicación", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedZoneId == null,
                        onClick = { selectedZoneId = null },
                        label = { Text("Cualquier lugar") },
                        leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    zones.forEach { zone ->
                        FilterChip(
                            selected = selectedZoneId == zone.id,
                            onClick = { selectedZoneId = zone.id },
                            label = { Text(zone.name) },
                            leadingIcon = {
                                Icon(
                                    imageVector = zoneIconVector(ZoneIconType.fromId(zone.iconType)),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            // Time slot presets + exact sliders
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Horario del día", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimeSlotPreset.entries.filter { it != TimeSlotPreset.CUSTOM }.forEach { slot ->
                        val isMatch = startHour == slot.startHour && endHour == slot.endHour
                        FilterChip(
                            selected = isMatch,
                            onClick = {
                                startHour = slot.startHour
                                startMinute = slot.startMinute
                                endHour = slot.endHour
                                endMinute = slot.endMinute
                            },
                            label = { Text(slot.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = String.format("Desde: %02d:%02d", startHour, startMinute),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = String.format("Hasta: %02d:%02d", endHour, endMinute),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Slider(
                        value = startHour.toFloat(),
                        onValueChange = { startHour = it.toInt(); startMinute = 0 },
                        valueRange = 0f..23f,
                        steps = 22,
                        modifier = Modifier.weight(1f)
                    )
                    Slider(
                        value = endHour.toFloat(),
                        onValueChange = { endHour = it.toInt(); endMinute = 0 },
                        valueRange = 0f..23f,
                        steps = 22,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Days of week
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Días activos", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { idx, label ->
                        val bit = 1 shl idx
                        val active = daysMask and bit != 0
                        FilterChip(
                            selected = active,
                            onClick = {
                                val next = daysMask xor bit
                                if (next != 0) daysMask = next
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Filter preset
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Filtro automático", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WallpaperFilterPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = filterPreset == preset,
                            onClick = { filterPreset = preset },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }

            // Target screen
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Aplicar en", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WallpaperTarget.entries.forEach { t ->
                        FilterChip(
                            selected = target == t,
                            onClick = { target = t },
                            label = { Text(t.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Priority slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Prioridad", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "Nivel $priority",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = priority.toFloat(),
                    onValueChange = { priority = it.toInt() },
                    valueRange = 1f..5f,
                    steps = 3
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) { Text("Cancelar") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            WallpaperRuleEntity(
                                id = initialRule?.id ?: 0L,
                                name = name.trim(),
                                folderIdsCsv = RuleEvaluator.encodeFolderIds(selectedFolderIds),
                                zoneId = selectedZoneId,
                                startHour = startHour,
                                startMinute = startMinute,
                                endHour = endHour,
                                endMinute = endMinute,
                                daysOfWeekMask = daysMask,
                                filterPresetId = filterPreset.id,
                                targetId = target.id,
                                enabled = initialRule?.enabled ?: true,
                                priority = priority
                            )
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier.testTag("save_rule_button")
                ) {
                    Text("Guardar regla")
                }
            }
        }
    }
}
