package com.example.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.BaseAdjustments
import com.example.core.EffectLayer
import com.example.core.MaskScope
import com.example.core.ProjectState
import com.example.core.RenderSnapshot
import com.example.core.formatTimecode
import com.example.coreui.EmptyMediaStateCard
import com.example.coreui.StatusPill
import com.example.coreui.StudioLabeledSlider
import com.example.coreui.StudioTopBar
import com.example.effectsengine.EffectsCatalog
import com.example.mediaengine.VideoPreviewSurface
import com.example.navigation.StudioDestination
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SecondaryLavender
import com.example.ui.theme.SoftLavenderTint
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBackgroundSecondary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardElevated
import java.util.concurrent.atomic.AtomicReference

@Composable
fun EditorScreen(
    project: ProjectState?,
    snapshotRef: AtomicReference<RenderSnapshot>,
    selectedLayerId: String?,
    playheadMs: Long,
    isPlaying: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onBack: () -> Unit,
    onImportMedia: () -> Unit,
    onTryDemoClip: () -> Unit,
    onPlayheadChanged: (Long) -> Unit,
    onIsPlayingChanged: (Boolean) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCompareChanged: (Boolean) -> Unit,
    onSelectLayer: (String) -> Unit,
    onToggleLayer: (String) -> Unit,
    onUpdateLayer: (String, (EffectLayer) -> EffectLayer) -> Unit,
    onMoveLayer: (String, Int) -> Unit,
    onDuplicateLayer: (String) -> Unit,
    onRemoveLayer: (String) -> Unit,
    onUpdateAdjustments: ((BaseAdjustments) -> BaseAdjustments) -> Unit,
    onUpdateTransform: (
        trimStartMs: Long?,
        trimEndMs: Long?,
        playbackSpeed: Float?,
        volume: Float?,
        muted: Boolean?,
        rotationDeg: Int?,
        flipHorizontal: Boolean?,
        flipVertical: Boolean?,
        cropZoom: Float?,
    ) -> Unit,
    onNavigate: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    if (project == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(StudioBackground),
        ) {
            StudioTopBar(title = "Video Editor", onBack = onBack)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyMediaStateCard(
                    title = "No Active Project",
                    subtitle = "Import a video or still image, or generate a 6-second demo clip to start editing with live GPU shaders.",
                    actionLabel = "Import Media",
                    onAction = onImportMedia,
                    secondaryLabel = "Try 6s Demo Clip",
                    onSecondaryAction = onTryDemoClip,
                )
            }
        }
        return
    }

    var seekRequestMs by remember { mutableStateOf<Long?>(null) }
    var playingRequested by remember { mutableStateOf(false) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Layers, 1=Adjust, 2=Edit, 3=Studios

    val compareInteraction = remember { MutableInteractionSource() }
    val isComparing by compareInteraction.collectIsPressedAsState()
    LaunchedEffect(isComparing) { onCompareChanged(isComparing) }

    val selectedLayer = project.effectLayers.firstOrNull { it.id == selectedLayerId }
        ?: project.effectLayers.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground),
    ) {
        StudioTopBar(
            title = project.title,
            subtitle = "${project.effectLayers.count { it.enabled }} active • ${project.width}x${project.height}",
            onBack = onBack,
        ) {
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.testTag("editor_undo"),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = stringResource(R.string.cd_undo),
                    tint = if (canUndo) Color.White else Color.Gray,
                )
            }
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.testTag("editor_redo"),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = stringResource(R.string.cd_redo),
                    tint = if (canRedo) Color.White else Color.Gray,
                )
            }
            IconButton(
                onClick = {},
                interactionSource = compareInteraction,
                modifier = Modifier.testTag("editor_compare"),
            ) {
                Icon(
                    Icons.Filled.Compare,
                    contentDescription = stringResource(R.string.cd_compare),
                    tint = if (isComparing) StatusWarning else SecondaryLavender,
                )
            }
            Button(
                onClick = { onNavigate(StudioDestination.EXPORT_STUDIO) },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                modifier = Modifier
                    .height(48.dp)
                    .padding(end = 4.dp)
                    .testTag("editor_export_button"),
            ) {
                Text("Export", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Real-time GPU Video Preview Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(Color.Black),
        ) {
            VideoPreviewSurface(
                videoUri = project.videoUri,
                snapshotRef = snapshotRef,
                sourceWidth = project.width,
                sourceHeight = project.height,
                outputAspectRatio = project.exportSettings.aspectRatio,
                imageFitMode = project.exportSettings.imageFitMode,
                playbackSpeed = project.playbackSpeed,
                volume = project.volume,
                muted = project.muted,
                seekRequestMs = seekRequestMs,
                isPlayingRequested = playingRequested,
                onPositionChanged = onPlayheadChanged,
                onIsPlayingChanged = onIsPlayingChanged,
                onSeekConsumed = { seekRequestMs = null },
                modifier = Modifier.fillMaxSize(),
            )
            if (isComparing) {
                StatusPill(
                    text = "Original",
                    color = StatusWarning,
                    backgroundColor = StudioBackground.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                )
            }
        }

        // Playback Controls + Timeline Scrubber
        Surface(
            color = StudioBackgroundSecondary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatTimecode(playheadMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryLavender,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { seekRequestMs = (playheadMs - 100L).coerceAtLeast(0L) },
                            modifier = Modifier.testTag("editor_step_back"),
                        ) {
                            Icon(Icons.Filled.SkipPrevious, stringResource(R.string.cd_step_back), tint = Color.White)
                        }
                        Surface(
                            shape = CircleShape,
                            color = PrimaryPurple,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { playingRequested = !isPlaying }
                                .testTag("editor_play_pause"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                                    tint = Color.White,
                                )
                            }
                        }
                        IconButton(
                            onClick = { seekRequestMs = (playheadMs + 100L).coerceAtMost(project.durationMs.coerceAtLeast(100L)) },
                            modifier = Modifier.testTag("editor_step_forward"),
                        ) {
                            Icon(Icons.Filled.SkipNext, stringResource(R.string.cd_step_forward), tint = Color.White)
                        }
                    }
                    Text(
                        text = formatTimecode(project.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Slider(
                    value = playheadMs.toFloat().coerceIn(0f, project.durationMs.coerceAtLeast(1L).toFloat()),
                    onValueChange = { seekRequestMs = it.toLong() },
                    valueRange = 0f..project.durationMs.coerceAtLeast(1L).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = PrimaryPurple,
                        inactiveTrackColor = StudioCardElevated,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Focused 4-tab Editor Dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioBackgroundSecondary)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("Layers", "Adjust", "Edit", "Studios").forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(label) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrimaryPurple,
                        selectedLabelColor = Color.White,
                    ),
                )
            }
        }

        // Dock Content
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeTab) {
                0 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Effect Stack (${project.effectLayers.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = SecondaryLavender,
                        )
                        OutlinedButton(
                            onClick = { onNavigate(StudioDestination.EFFECTS) },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, PrimaryPurple.copy(alpha = 0.6f)),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp), tint = SecondaryLavender)
                            Spacer(Modifier.width(4.dp))
                            Text("Add FX", color = SecondaryLavender)
                        }
                    }

                    if (project.effectLayers.isEmpty()) {
                        Text(
                            text = "No effect layers yet. Tap \"Add FX\" or ask the AI Assistant to build a look.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        project.effectLayers.forEachIndexed { index, layer ->
                            val active = layer.id == selectedLayer?.id
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { onSelectLayer(layer.id) },
                                color = if (active) StudioCardElevated else StudioCard,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, if (active) PrimaryPurple else StudioBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(onClick = { onToggleLayer(layer.id) }) {
                                        Icon(
                                            if (layer.enabled) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                            contentDescription = "Toggle layer visibility",
                                            tint = if (layer.enabled) SecondaryLavender else Color.Gray,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${index + 1}. ${layer.displayName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${(layer.intensity * 100).toInt()}% • ${layer.maskScope.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onMoveLayer(layer.id, -1) }) {
                                        Icon(Icons.Filled.ArrowUpward, "Move layer up", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onMoveLayer(layer.id, 1) }) {
                                        Icon(Icons.Filled.ArrowDownward, "Move layer down", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDuplicateLayer(layer.id) }) {
                                        Icon(Icons.Filled.ContentCopy, "Duplicate layer", tint = SecondaryLavender, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onRemoveLayer(layer.id) }) {
                                        Icon(Icons.Filled.Delete, "Remove layer", tint = StatusError, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        selectedLayer?.let { layer ->
                            val def = EffectsCatalog.byId[layer.effectId]
                            Surface(
                                color = StudioCard,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, StudioBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Inspect: ${layer.displayName}", style = MaterialTheme.typography.titleSmall, color = SecondaryLavender)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MaskScope.entries.forEach { sc ->
                                            FilterChip(
                                                selected = layer.maskScope == sc,
                                                onClick = { onUpdateLayer(layer.id) { it.copy(maskScope = sc) } },
                                                label = { Text(sc.label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = PrimaryPurple,
                                                    selectedLabelColor = Color.White,
                                                ),
                                            )
                                        }
                                    }
                                    StudioLabeledSlider(
                                        label = "Intensity",
                                        value = layer.intensity,
                                        valueText = "${(layer.intensity * 100).toInt()}%",
                                        onValueChange = { v -> onUpdateLayer(layer.id) { it.copy(intensity = v) } },
                                    )
                                    StudioLabeledSlider(
                                        label = def?.paramALabel ?: "Param A",
                                        value = layer.paramA,
                                        valueText = "${(layer.paramA * 100).toInt()}%",
                                        onValueChange = { v -> onUpdateLayer(layer.id) { it.copy(paramA = v) } },
                                    )
                                    StudioLabeledSlider(
                                        label = def?.paramBLabel ?: "Param B",
                                        value = layer.paramB,
                                        valueText = "${(layer.paramB * 100).toInt()}%",
                                        onValueChange = { v -> onUpdateLayer(layer.id) { it.copy(paramB = v) } },
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val adj = project.adjustments
                    StudioLabeledSlider("Brightness", adj.brightness, -1f..1f, "${(adj.brightness * 100).toInt()}") { v -> onUpdateAdjustments { it.copy(brightness = v) } }
                    StudioLabeledSlider("Exposure", adj.exposure, -1f..1f, "${(adj.exposure * 100).toInt()}") { v -> onUpdateAdjustments { it.copy(exposure = v) } }
                    StudioLabeledSlider("Contrast", adj.contrast, -1f..1f, "${(adj.contrast * 100).toInt()}") { v -> onUpdateAdjustments { it.copy(contrast = v) } }
                    StudioLabeledSlider("Saturation", adj.saturation, -1f..1f, "${(adj.saturation * 100).toInt()}") { v -> onUpdateAdjustments { it.copy(saturation = v) } }
                    StudioLabeledSlider("Temperature", adj.temperature, -1f..1f, "${(adj.temperature * 100).toInt()}") { v -> onUpdateAdjustments { it.copy(temperature = v) } }
                    StudioLabeledSlider("Vignette", adj.vignette, 0f..1f, "${(adj.vignette * 100).toInt()}%") { v -> onUpdateAdjustments { it.copy(vignette = v) } }
                }

                2 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onUpdateTransform(null, null, null, null, null, null, !project.flipHorizontal, null, null) },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Flip, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Flip H")
                        }
                        OutlinedButton(
                            onClick = { onUpdateTransform(null, null, null, null, null, (project.rotationDeg + 90) % 360, null, null, null) },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.RotateRight, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Rotate")
                        }
                        OutlinedButton(
                            onClick = { onUpdateTransform(null, null, null, null, !project.muted, null, null, null, null) },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(if (project.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (project.muted) "Muted" else "Audio")
                        }
                    }
                    StudioLabeledSlider(
                        label = "Crop / Zoom",
                        value = project.cropZoom,
                        valueRange = 1f..2.5f,
                        valueText = String.format("%.2fx", project.cropZoom),
                        onValueChange = { z -> onUpdateTransform(null, null, null, null, null, null, null, null, z) },
                    )
                    StudioLabeledSlider(
                        label = "Speed",
                        value = project.playbackSpeed,
                        valueRange = 0.5f..2.5f,
                        valueText = String.format("%.2fx", project.playbackSpeed),
                        onValueChange = { s -> onUpdateTransform(null, null, s, null, null, null, null, null, null) },
                    )
                    StudioLabeledSlider(
                        label = "Volume",
                        value = project.volume,
                        valueRange = 0f..1f,
                        valueText = "${(project.volume * 100).toInt()}%",
                        onValueChange = { v -> onUpdateTransform(null, null, null, v, false, null, null, null, null) },
                    )
                    if (project.durationMs > 500L) {
                        StudioLabeledSlider(
                            label = "Trim Start",
                            value = project.trimStartMs.toFloat(),
                            valueRange = 0f..(project.durationMs - 300L).toFloat(),
                            valueText = formatTimecode(project.trimStartMs),
                            onValueChange = { v ->
                                val nextStart = v.toLong().coerceAtMost(project.trimEndMs - 300L)
                                onUpdateTransform(nextStart.coerceAtLeast(0L), null, null, null, null, null, null, null, null)
                            },
                        )
                        StudioLabeledSlider(
                            label = "Trim End",
                            value = project.trimEndMs.toFloat(),
                            valueRange = 300f..project.durationMs.toFloat(),
                            valueText = formatTimecode(project.trimEndMs),
                            onValueChange = { v ->
                                val nextEnd = v.toLong().coerceAtLeast(project.trimStartMs + 300L)
                                onUpdateTransform(null, nextEnd.coerceAtMost(project.durationMs), null, null, null, null, null, null, null)
                            },
                        )
                    }
                }

                3 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        WorkspaceShortcutButton("Masking Studio", Icons.Filled.FilterBAndW, Modifier.weight(1f)) {
                            onNavigate(StudioDestination.MASKING_STUDIO)
                        }
                        WorkspaceShortcutButton("Motion Track", Icons.Filled.CenterFocusStrong, Modifier.weight(1f)) {
                            onNavigate(StudioDestination.MOTION_TRACKING)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        WorkspaceShortcutButton("BG Removal", Icons.Filled.AutoFixHigh, Modifier.weight(1f)) {
                            onNavigate(StudioDestination.BACKGROUND_REMOVAL)
                        }
                        WorkspaceShortcutButton("AI Assistant", Icons.Filled.AutoAwesome, Modifier.weight(1f)) {
                            onNavigate(StudioDestination.AI_ASSISTANT)
                        }
                    }
                    WorkspaceShortcutButton("Effects Library (54)", Icons.Filled.Layers, Modifier.fillMaxWidth()) {
                        onNavigate(StudioDestination.EFFECTS)
                    }
                    WorkspaceShortcutButton("Export Studio", Icons.Filled.Tune, Modifier.fillMaxWidth()) {
                        onNavigate(StudioDestination.EXPORT_STUDIO)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun WorkspaceShortcutButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .height(54.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        color = SoftLavenderTint,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, PrimaryPurple.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, tint = SecondaryLavender, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
        }
    }
}
