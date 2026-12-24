package com.example.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.BackgroundConfig
import com.example.core.BackgroundMethod
import com.example.core.BackgroundReplacementType
import com.example.core.ProjectState
import com.example.core.RenderSnapshot
import com.example.coreui.EmptyMediaStateCard
import com.example.coreui.StatusPill
import com.example.coreui.StudioLabeledSlider
import com.example.coreui.StudioTopBar
import com.example.mediaengine.VideoPreviewSurface
import com.example.projectmanager.OfflineAiJobState
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SecondaryLavender
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardElevated
import java.util.concurrent.atomic.AtomicReference

@Composable
fun BackgroundRemovalScreen(
    project: ProjectState?,
    snapshotRef: AtomicReference<RenderSnapshot>,
    segAiState: OfflineAiJobState,
    onBack: () -> Unit,
    onImportMedia: () -> Unit,
    onTryDemoClip: () -> Unit,
    onUpdateBackground: ((BackgroundConfig) -> BackgroundConfig) -> Unit,
    onRunOfflineSegmentation: () -> Unit,
    onStopOfflineSegmentation: () -> Unit,
    onPlayheadChanged: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    if (project == null) {
        Column(modifier = modifier.fillMaxSize().background(StudioBackground)) {
            StudioTopBar(title = "Background Removal", onBack = onBack)
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyMediaStateCard(
                    title = "Load a Video to Isolate",
                    subtitle = "Remove backgrounds automatically using bundled offline AI selfie segmentation or real-time GPU chroma key.",
                    actionLabel = "Import Media",
                    onAction = onImportMedia,
                    secondaryLabel = "Try 6s Demo Clip",
                    onSecondaryAction = onTryDemoClip,
                )
            }
        }
        return
    }

    val bg = project.background
    val keyColorPresets = listOf("#16B853" to "Green", "#1D4ED8" to "Blue", "#8B5CF6" to "Violet", "#111118" to "Dark")

    Column(modifier = modifier.fillMaxSize().background(StudioBackground)) {
        StudioTopBar(
            title = "Background Removal",
            subtitle = "Offline AI cutout & GPU chroma key",
            onBack = onBack,
        )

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
                isPlayingRequested = true,
                onPositionChanged = onPlayheadChanged,
                modifier = Modifier.fillMaxSize(),
            )
            if (bg.method == BackgroundMethod.AI_SEGMENTATION && bg.segMasks.isNotEmpty()) {
                StatusPill(
                    text = "Offline AI • ${bg.segMasks.size} masks",
                    color = StatusSuccess,
                    backgroundColor = StudioBackground.copy(alpha = 0.85f),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Isolation Method", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BackgroundMethod.entries.forEach { m ->
                    FilterChip(
                        selected = bg.method == m,
                        onClick = { onUpdateBackground { it.copy(method = m) } },
                        label = { Text(m.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryPurple,
                            selectedLabelColor = Color.White,
                        ),
                        modifier = Modifier.testTag("bg_method_${m.name.lowercase()}"),
                    )
                }
            }

            if (bg.method == BackgroundMethod.AI_SEGMENTATION) {
                Surface(
                    color = StudioCard,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, PrimaryPurple.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("ML Kit Offline Selfie Segmenter", style = MaterialTheme.typography.titleSmall)
                            StatusPill(text = "No Internet", color = StatusSuccess)
                        }
                        Text(
                            text = "Isolates people from complex backgrounds directly on your device and caches alpha masks so preview and exported MP4 match pixel-for-pixel.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (segAiState.isRunning || segAiState.statusText.isNotEmpty() || segAiState.error != null) {
                            LinearProgressIndicator(
                                progress = { segAiState.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = PrimaryPurple,
                                trackColor = StudioCardElevated,
                            )
                            Text(
                                text = segAiState.error ?: segAiState.statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (segAiState.error != null) StatusWarning else SecondaryLavender,
                            )
                        }
                        Button(
                            onClick = if (segAiState.isRunning) onStopOfflineSegmentation else onRunOfflineSegmentation,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bg_run_offline_ai"),
                        ) {
                            Icon(if (segAiState.isRunning) Icons.Filled.Stop else Icons.Filled.AutoFixHigh, null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (segAiState.isRunning) "Stop Segmentation"
                                else if (bg.segMasks.isNotEmpty()) "Re-Run Offline AI Cutout"
                                else "Run Offline AI Background Removal",
                            )
                        }
                        StudioLabeledSlider("Cutout Threshold", bg.aiThreshold, 0.1f..0.9f, "${(bg.aiThreshold * 100).toInt()}%") { v ->
                            onUpdateBackground { it.copy(aiThreshold = v) }
                        }
                        StudioLabeledSlider("Edge Feather", bg.aiFeather, 0.02f..0.6f, "${(bg.aiFeather * 100).toInt()}%") { v ->
                            onUpdateBackground { it.copy(aiFeather = v) }
                        }
                    }
                }
            }

            if (bg.method == BackgroundMethod.CHROMA_KEY) {
                Surface(
                    color = StudioCard,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Key Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            keyColorPresets.forEach { (hex, label) ->
                                val selected = bg.keyColorHex.equals(hex, ignoreCase = true)
                                val color = Color(android.graphics.Color.parseColor(hex))
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Surface(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { onUpdateBackground { it.copy(keyColorHex = hex) } },
                                        color = color,
                                        shape = CircleShape,
                                        border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) Color.White else StudioBorder),
                                    ) {}
                                    Text(label, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        StudioLabeledSlider("Tolerance", bg.tolerance, 0.05f..0.75f, "${(bg.tolerance * 100).toInt()}%") { v ->
                            onUpdateBackground { it.copy(tolerance = v) }
                        }
                        StudioLabeledSlider("Edge Smoothness", bg.smoothness, 0.02f..0.45f, "${(bg.smoothness * 100).toInt()}%") { v ->
                            onUpdateBackground { it.copy(smoothness = v) }
                        }
                        StudioLabeledSlider("Spill Suppression", bg.spillSuppression, 0f..1f, "${(bg.spillSuppression * 100).toInt()}%") { v ->
                            onUpdateBackground { it.copy(spillSuppression = v) }
                        }
                    }
                }
            }

            Text("Replacement Backdrop", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    BackgroundReplacementType.TRANSPARENT,
                    BackgroundReplacementType.SOLID,
                    BackgroundReplacementType.GRADIENT,
                ).forEach { rt ->
                    FilterChip(
                        selected = bg.replacementType == rt,
                        onClick = { onUpdateBackground { it.copy(replacementType = rt) } },
                        label = { Text(rt.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryPurple,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
