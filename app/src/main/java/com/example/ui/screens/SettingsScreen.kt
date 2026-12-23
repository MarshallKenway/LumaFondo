package com.example.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.WallpaperHistoryEntity
import com.example.data.model.RotationInterval
import com.example.data.model.ThemeMode
import com.example.data.model.WallpaperFilterPreset
import com.example.data.model.WallpaperScaleMode
import com.example.data.model.WallpaperSizeMode
import com.example.data.model.WallpaperTarget
import com.example.ui.AppDataUiState
import com.example.ui.components.EmptyStudioCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatRelativeTimestamp
import com.example.widget.NextWallpaperWidgetProvider

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    appState: AppDataUiState,
    onSetAutoRotate: (Boolean) -> Unit,
    onSetRotationInterval: (Long) -> Unit,
    onSetOnlyWhileScreenOn: (Boolean) -> Unit,
    onSetPowerSaverDisableGps: (Boolean) -> Unit,
    onSetAvoidRepeat: (Boolean) -> Unit,
    onSetAutoTimeFilter: (Boolean) -> Unit,
    onSetNightDim: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetScaleMode: (WallpaperScaleMode) -> Unit,
    onSetSizeMode: (WallpaperSizeMode) -> Unit,
    onReapplyHistory: (WallpaperHistoryEntity) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = appState.settings
    val context = LocalContext.current
    var widgetHint by remember { mutableStateOf<String?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Even if notification permission is declined, the screen lock/unlock watcher still runs
    }

    val requestNotificationsIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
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
                        text = "Ajustes e historial",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Configura la rotación automática, los filtros inteligentes y el tema.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // New clean automatic rotation card
            item {
                val activeInterval = RotationInterval.fromSeconds(s.rotationIntervalSeconds)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (s.autoRotateEnabled) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Schedule,
                            title = "Rotación automática",
                            subtitle = when {
                                !s.autoRotateEnabled -> "Desactivada"
                                s.onlyWhileScreenOn -> "Cada ${activeInterval.label} · solo pantalla encendida"
                                else -> "Cada ${activeInterval.label} · siempre activa"
                            },
                            checked = s.autoRotateEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && s.onlyWhileScreenOn) {
                                    requestNotificationsIfNeeded()
                                }
                                onSetAutoRotate(enabled)
                            },
                            testTag = "auto_rotate_switch"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Tiempo entre cambios",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RotationInterval.entries.forEach { interval ->
                                    val selected = s.rotationIntervalSeconds == interval.seconds
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            if (s.autoRotateEnabled && s.onlyWhileScreenOn) {
                                                requestNotificationsIfNeeded()
                                            }
                                            onSetRotationInterval(interval.seconds)
                                        },
                                        label = { Text(interval.label, maxLines = 1) },
                                        modifier = Modifier.testTag("interval_chip_${interval.seconds}")
                                    )
                                }
                            }
                            if (!s.onlyWhileScreenOn && s.rotationIntervalSeconds < 900L) {
                                Text(
                                    text = "Con la pantalla apagada, Android usa un mínimo de 15 min en segundo plano. Activa «Solo con pantalla encendida» para usar ${activeInterval.label}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsToggleRow(
                            icon = Icons.Rounded.LightMode,
                            title = "Solo con pantalla encendida",
                            subtitle = if (s.onlyWhileScreenOn) {
                                "Se pausa al bloquear el teléfono para ahorrar energía"
                            } else {
                                "Continúa cambiando incluso con la pantalla bloqueada"
                            },
                            checked = s.onlyWhileScreenOn,
                            onCheckedChange = { enabled ->
                                if (enabled && s.autoRotateEnabled) {
                                    requestNotificationsIfNeeded()
                                }
                                onSetOnlyWhileScreenOn(enabled)
                            },
                            testTag = "only_while_screen_on_switch"
                        )
                    }
                }
            }

            // General preferences & battery saving card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SettingsToggleRow(
                            icon = Icons.Rounded.LocationOff,
                            title = "Ahorrar más energía (apagar GPS)",
                            subtitle = if (s.powerSaverDisableGps) {
                                "Funciones de GPS desactivadas en toda la app"
                            } else {
                                "Apaga el GPS y la detección automática por ubicación"
                            },
                            checked = s.powerSaverDisableGps,
                            onCheckedChange = onSetPowerSaverDisableGps,
                            testTag = "power_saver_disable_gps_switch"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsToggleRow(
                            icon = Icons.Rounded.Shuffle,
                            title = "Evitar repetir la última imagen",
                            subtitle = "Alterna fotos diferentes en cada rotación",
                            checked = s.avoidRepeatLast,
                            onCheckedChange = onSetAvoidRepeat,
                            testTag = "avoid_repeat_switch"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsToggleRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Filtro adaptado a la hora",
                            subtitle = "Calidez al atardecer y frescura por la mañana",
                            checked = s.autoTimeFilterEnabled,
                            onCheckedChange = onSetAutoTimeFilter,
                            testTag = "auto_time_filter_switch"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingsToggleRow(
                            icon = Icons.Rounded.DarkMode,
                            title = "Atenuar brillo de noche",
                            subtitle = "Suaviza los fondos después de las 21:00",
                            checked = s.nightDimEnabled,
                            onCheckedChange = onSetNightDim,
                            testTag = "night_dim_switch"
                        )
                    }
                }
            }

            // Home screen widget shortcut
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Widgets,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Widget «Siguiente imagen»",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Cambia el fondo en un toque desde la pantalla de inicio",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = {
                                    val manager = AppWidgetManager.getInstance(context)
                                    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                        manager.isRequestPinAppWidgetSupported
                                    if (supported) {
                                        val requested = manager.requestPinAppWidget(
                                            ComponentName(context, NextWallpaperWidgetProvider::class.java),
                                            null,
                                            null
                                        )
                                        widgetHint = if (requested) {
                                            "Confirma en tu pantalla de inicio para colocar el widget."
                                        } else {
                                            "Añade «LumaFondo · Siguiente» desde el menú de widgets."
                                        }
                                    } else {
                                        widgetHint = "Mantén pulsada la pantalla de inicio y añade «LumaFondo · Siguiente»."
                                    }
                                },
                                modifier = Modifier.testTag("pin_next_widget_button")
                            ) {
                                Text("Añadir", maxLines = 1)
                            }
                        }
                        widgetHint?.let { hint ->
                            Text(
                                text = hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Image scale format (Rellenar / Ajustar / Estirar)
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AspectRatio,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Formato de las imágenes",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = s.scaleMode.shortDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WallpaperScaleMode.entries.forEach { mode ->
                                val icon = when (mode) {
                                    WallpaperScaleMode.FILL -> Icons.Rounded.Crop
                                    WallpaperScaleMode.FIT -> Icons.Rounded.AspectRatio
                                    WallpaperScaleMode.STRETCH -> Icons.Rounded.OpenInFull
                                }
                                FilterChip(
                                    selected = s.scaleMode == mode,
                                    onClick = { onSetScaleMode(mode) },
                                    label = { Text(mode.label, maxLines = 1) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_scale_chip_${mode.id}")
                                )
                            }
                        }
                    }
                }
            }

            // Image output resolution / scrolling mode (Ajustar a inicio / Pantalla completa)
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoSizeSelectLarge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Tamaño de la imagen",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Las imágenes se ampliarán a este tamaño",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        WallpaperSizeMode.entries.forEachIndexed { index, mode ->
                            val dims = mode.computeDimensions(
                                appState.screenWidthPx,
                                appState.screenHeightPx
                            )
                            val selected = s.sizeMode == mode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetSizeMode(mode) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("size_mode_row_${mode.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { onSetSizeMode(mode) }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${mode.subtitlePrefix} · ${dims.formatLabel()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            if (index == 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }

            // Theme selector
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Apariencia de la app",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = s.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = {
                                        Text(
                                            text = when (mode) {
                                                ThemeMode.DARK -> "Oscuro"
                                                ThemeMode.LIGHT -> "Claro"
                                                ThemeMode.SYSTEM -> "Sistema"
                                            },
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_chip_${mode.id}")
                                )
                            }
                        }
                    }
                }
            }

            // History header
            item {
                SectionHeader(
                    title = "Historial reciente",
                    subtitle = "${appState.history.size} cambio${if (appState.history.size == 1) "" else "s"} guardado${if (appState.history.size == 1) "" else "s"}",
                    trailing = {
                        if (appState.history.isNotEmpty()) {
                            TextButton(
                                onClick = onClearHistory,
                                modifier = Modifier.testTag("clear_history_button")
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Limpiar")
                            }
                        }
                    }
                )
            }

            if (appState.history.isEmpty()) {
                item {
                    EmptyStudioCard(
                        icon = Icons.Rounded.History,
                        title = "Aún no hay cambios registrados",
                        message = "Cada vez que apliques un fondo desde el estudio o mediante una regla automática aparecerá aquí para volver a usarlo."
                    )
                }
            } else {
                items(appState.history, key = { it.id }) { entry ->
                    HistoryRowCard(
                        entry = entry,
                        onReapply = { onReapplyHistory(entry) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun HistoryRowCard(
    entry: WallpaperHistoryEntity,
    onReapply: () -> Unit
) {
    val preset = WallpaperFilterPreset.fromId(entry.filterPresetId)
    val target = WallpaperTarget.fromId(entry.targetId)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = entry.imageUri,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(preset.label)
                        append(" · ")
                        append(target.label)
                        if (!entry.ruleName.isNullOrBlank()) {
                            append(" · ")
                            append(entry.ruleName)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatRelativeTimestamp(entry.appliedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onReapply) {
                Icon(
                    imageVector = Icons.Rounded.Replay,
                    contentDescription = "Volver a aplicar ${entry.title}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
