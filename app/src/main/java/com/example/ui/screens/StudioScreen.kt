package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BuiltinGallery
import com.example.data.model.FilterParams
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WallpaperFilterPreset
import com.example.data.model.WallpaperTarget
import com.example.ui.AppDataUiState
import com.example.ui.StudioUiState
import com.example.ui.components.LumaBrandMark
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.phaseAccentColor
import com.example.ui.components.phaseIcon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StudioScreen(
    studioState: StudioUiState,
    appState: AppDataUiState,
    onGalleryImagePicked: (android.net.Uri) -> Unit,
    onSelectBuiltin: (String, String, WallpaperFilterPreset) -> Unit,
    onSelectPreset: (WallpaperFilterPreset) -> Unit,
    onUpdateParams: ((FilterParams) -> FilterParams) -> Unit,
    onResetAdjustments: () -> Unit,
    onSetTarget: (WallpaperTarget) -> Unit,
    onSetLockPreview: (Boolean) -> Unit,
    onSetCompareOriginal: (Boolean) -> Unit,
    onApplyWallpaper: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showFineAdjustments by remember { mutableStateOf(false) }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onGalleryImagePicked(uri)
        }
    }

    val currentPhase = appState.activeEvaluation?.timePhase ?: TimeOfDayPhase.current()
    val phaseAccent = phaseAccentColor(currentPhase)
    val nowTimeText = remember(appState.activeEvaluation?.formattedTime) {
        appState.activeEvaluation?.formattedTime
            ?: SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val dateText = remember {
        SimpleDateFormat("EEE, d MMM", Locale.forLanguageTag("es-ES"))
            .format(Date())
            .replaceFirstChar { it.uppercase() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LumaBrandMark()
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "LumaFondo",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = studioState.selectedTitle.ifBlank { "Estudio de filtros" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        appState.activeEvaluation?.activeZone?.let { zone ->
                            StatusPill(
                                text = zone.name,
                                icon = Icons.Rounded.LocationOn,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        StatusPill(
                            text = currentPhase.label,
                            icon = phaseIcon(currentPhase),
                            containerColor = phaseAccent.copy(alpha = 0.18f),
                            contentColor = phaseAccent
                        )
                    }
                }
            }

            // Live phone mockup preview
            item {
                PhoneWallpaperPreviewCard(
                    studioState = studioState,
                    timeText = nowTimeText,
                    dateText = dateText,
                    onToggleLockPreview = { onSetLockPreview(!studioState.showLockPreview) },
                    onToggleCompare = { onSetCompareOriginal(!studioState.compareOriginal) }
                )
            }

            // Target selector & primary actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WallpaperTarget.entries.forEach { target ->
                            val selected = studioState.target == target
                            val icon = when (target) {
                                WallpaperTarget.HOME -> Icons.Rounded.Home
                                WallpaperTarget.LOCK -> Icons.Rounded.Lock
                                WallpaperTarget.BOTH -> Icons.Rounded.Smartphone
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { onSetTarget(target) },
                                label = {
                                    Text(
                                        text = target.label,
                                        maxLines = 1
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("target_chip_${target.id}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                pickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("pick_gallery_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Galería", maxLines = 1)
                        }

                        Button(
                            onClick = onApplyWallpaper,
                            enabled = !studioState.isApplying && !studioState.isDecoding && studioState.selectedUri.isNotBlank(),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(52.dp)
                                .testTag("apply_wallpaper_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            if (studioState.isApplying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Wallpaper,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (studioState.isApplying) "Aplicando..." else "Aplicar fondo",
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Automatic Filters carousel
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Filtros automáticos",
                        subtitle = studioState.filterParams.preset.shortDesc,
                        trailing = {
                            if (studioState.filterParams.preset == WallpaperFilterPreset.AUTO_SMART) {
                                StatusPill(
                                    text = "Luz ${Math.round(studioState.avgLuminance * 100)}%",
                                    icon = Icons.Rounded.AutoAwesome,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        items(WallpaperFilterPreset.entries, key = { it.id }) { preset ->
                            FilterPresetCard(
                                preset = preset,
                                selected = studioState.filterParams.preset == preset,
                                onClick = { onSelectPreset(preset) }
                            )
                        }
                    }
                }
            }

            // Fine adjustments expandable panel
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showFineAdjustments = !showFineAdjustments }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("toggle_adjustments_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Ajustes finos del filtro",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = if (showFineAdjustments) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showFineAdjustments) "Ocultar ajustes" else "Mostrar ajustes",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = showFineAdjustments) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterSliderRow(
                                    label = "Intensidad",
                                    value = studioState.filterParams.intensity,
                                    range = 0f..1f,
                                    displayValue = "${(studioState.filterParams.intensity * 100).toInt()}%",
                                    onChange = { v -> onUpdateParams { it.copy(intensity = v) } }
                                )
                                FilterSliderRow(
                                    label = "Brillo",
                                    value = studioState.filterParams.brightness,
                                    range = -0.4f..0.4f,
                                    displayValue = String.format("%+d", (studioState.filterParams.brightness * 100).toInt()),
                                    onChange = { v -> onUpdateParams { it.copy(brightness = v) } }
                                )
                                FilterSliderRow(
                                    label = "Contraste",
                                    value = studioState.filterParams.contrast,
                                    range = -0.4f..0.4f,
                                    displayValue = String.format("%+d", (studioState.filterParams.contrast * 100).toInt()),
                                    onChange = { v -> onUpdateParams { it.copy(contrast = v) } }
                                )
                                FilterSliderRow(
                                    label = "Saturación",
                                    value = studioState.filterParams.saturation,
                                    range = -0.8f..0.8f,
                                    displayValue = String.format("%+d", (studioState.filterParams.saturation * 100).toInt()),
                                    onChange = { v -> onUpdateParams { it.copy(saturation = v) } }
                                )
                                FilterSliderRow(
                                    label = "Calidez",
                                    value = studioState.filterParams.warmth,
                                    range = -0.4f..0.4f,
                                    displayValue = String.format("%+d", (studioState.filterParams.warmth * 100).toInt()),
                                    onChange = { v -> onUpdateParams { it.copy(warmth = v) } }
                                )
                                FilterSliderRow(
                                    label = "Desenfoque",
                                    value = studioState.filterParams.blur,
                                    range = 0f..1f,
                                    displayValue = "${(studioState.filterParams.blur * 100).toInt()}%",
                                    onChange = { v -> onUpdateParams { it.copy(blur = v) } }
                                )
                                FilterSliderRow(
                                    label = "Viñeta",
                                    value = studioState.filterParams.vignette,
                                    range = 0f..1f,
                                    displayValue = "${(studioState.filterParams.vignette * 100).toInt()}%",
                                    onChange = { v -> onUpdateParams { it.copy(vignette = v) } }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = onResetAdjustments,
                                        modifier = Modifier.testTag("reset_adjustments_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Restablecer")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Built-in showcase wallpapers carousel
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Galería integrada",
                        subtitle = "Fondos listos para probar filtros y reglas"
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        items(BuiltinGallery.items, key = { it.id }) { item ->
                            val itemUri = BuiltinGallery.drawableUri(context.packageName, item.drawableRes)
                            val isSelected = studioState.selectedUri == itemUri
                            Surface(
                                modifier = Modifier
                                    .width(116.dp)
                                    .aspectRatio(0.62f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .clickable {
                                        onSelectBuiltin(itemUri, item.title, item.suggestedFilter)
                                    }
                                    .testTag("showcase_item_${item.id}"),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Image(
                                        painter = painterResource(id = item.drawableRes),
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                                )
                                            )
                                            .padding(8.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.suggestedPhase.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.75f),
                                                fontSize = 10.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneWallpaperPreviewCard(
    studioState: StudioUiState,
    timeText: String,
    dateText: String,
    onToggleLockPreview: () -> Unit,
    onToggleCompare: () -> Unit
) {
    val shownBitmap = if (studioState.compareOriginal) {
        studioState.rawPreviewBitmap
    } else {
        studioState.filteredPreviewBitmap ?: studioState.rawPreviewBitmap
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            // Subtle glow halo behind phone frame
            Box(
                modifier = Modifier
                    .width(236.dp)
                    .aspectRatio(0.56f)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        ),
                        shape = RoundedCornerShape(36.dp)
                    )
            )

            // Phone mockup frame
            Box(
                modifier = Modifier
                    .width(214.dp)
                    .aspectRatio(0.50f)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color(0xFF06080D))
                    .border(
                        width = 3.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.25f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = RoundedCornerShape(30.dp)
                    )
                    .padding(4.dp)
                    .clip(RoundedCornerShape(26.dp))
            ) {
                if (shownBitmap != null) {
                    Image(
                        bitmap = shownBitmap.asImageBitmap(),
                        contentDescription = "Vista previa del fondo de pantalla",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Subtle top scrim so clock stays legible
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.36f), Color.Transparent)
                            )
                        )
                )

                // Camera punch hole
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.85f))
                        .align(Alignment.TopCenter)
                )

                if (studioState.showLockPreview) {
                    // Lockscreen mockup overlay
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 42.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 48.sp,
                                lineHeight = 52.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                        )
                    }
                } else {
                    // Homescreen mockup overlay with app icon silhouettes
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 34.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White.copy(alpha = 0.95f)
                            )
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(2) { rowIdx ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    repeat(4) { colIdx ->
                                        val tint = if ((rowIdx + colIdx) % 3 == 0) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                                        } else {
                                            Color.White.copy(alpha = 0.28f)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(tint)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            // Dock bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black.copy(alpha = 0.32f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                repeat(4) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.38f))
                                    )
                                }
                            }
                        }
                    }
                }

                // Compare pill indicator inside frame when viewing original
                if (studioState.compareOriginal) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 12.dp, end = 10.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "Original",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (studioState.isDecoding) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Right-edge floating preview controls (48dp touch targets)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 2.dp
                ) {
                    IconButton(
                        onClick = onToggleLockPreview,
                        modifier = Modifier.testTag("toggle_lock_preview_button")
                    ) {
                        Icon(
                            imageVector = if (studioState.showLockPreview) Icons.Rounded.Home else Icons.Rounded.Lock,
                            contentDescription = if (studioState.showLockPreview) "Ver pantalla de inicio" else "Ver pantalla de bloqueo",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (studioState.compareOriginal) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    tonalElevation = 2.dp
                ) {
                    IconButton(
                        onClick = onToggleCompare,
                        modifier = Modifier.testTag("compare_original_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Compare,
                            contentDescription = "Comparar con la imagen original",
                            tint = if (studioState.compareOriginal) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPresetCard(
    preset: WallpaperFilterPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        label = "preset_bg"
    )
    val content by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        label = "preset_content"
    )
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    val swatchGradient = when (preset) {
        WallpaperFilterPreset.AUTO_SMART -> listOf(Color(0xFFF4B860), Color(0xFF7FB5FF), Color(0xFFC8A8FF))
        WallpaperFilterPreset.ORIGINAL -> listOf(Color(0xFF8C94A6), Color(0xFF565E70))
        WallpaperFilterPreset.CINEMATIC -> listOf(Color(0xFF2B6F82), Color(0xFFE09F5A))
        WallpaperFilterPreset.VIVID_HDR -> listOf(Color(0xFFFF6B6B), Color(0xFFFFC857), Color(0xFF4ECDC4))
        WallpaperFilterPreset.GOLDEN_HOUR -> listOf(Color(0xFFFFB74D), Color(0xFFE67E22))
        WallpaperFilterPreset.AMOLED_NIGHT -> listOf(Color(0xFF0A0D18), Color(0xFF3E4E88))
        WallpaperFilterPreset.MONOCHROME -> listOf(Color(0xFFE8E8E8), Color(0xFF242424))
        WallpaperFilterPreset.SOFT_BLUR -> listOf(Color(0xFF9AC5F4), Color(0xFFB5B2E6))
        WallpaperFilterPreset.VINTAGE -> listOf(Color(0xFFD7B899), Color(0xFF7B6352))
    }

    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag("filter_preset_${preset.id}"),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(swatchGradient))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = preset.label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FilterSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = displayValue,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        )
    }
}
