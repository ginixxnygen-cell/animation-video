package com.example.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ExportFps
import com.example.core.ExportQuality
import com.example.core.ExportResolution
import com.example.core.ExportAspectRatio
import com.example.core.ImageFitMode
import com.example.core.ExportSettings
import com.example.core.ProjectState
import com.example.coreui.EmptyMediaStateCard
import com.example.coreui.StatusPill
import com.example.coreui.StudioTopBar
import com.example.exportengine.ExportJobState
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SecondaryLavender
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardElevated
import java.util.Locale

@Composable
fun ExportStudioScreen(
    project: ProjectState?,
    exportState: ExportJobState,
    onBack: () -> Unit,
    onImportMedia: () -> Unit,
    onTryDemoClip: () -> Unit,
    onUpdateSettings: ((ExportSettings) -> ExportSettings) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onResetExportState: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    if (project == null) {
        Column(modifier = modifier.fillMaxSize().background(StudioBackground)) {
            StudioTopBar(title = "Export Studio", onBack = onBack)
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyMediaStateCard(
                    title = "No Project to Export",
                    subtitle = "Import a video or still image, or load the 6-second demo clip to render an MP4 through the shared Media3 GPU pipeline.",
                    actionLabel = "Import Media",
                    onAction = onImportMedia,
                    secondaryLabel = "Try 6s Demo Clip",
                    onSecondaryAction = onTryDemoClip,
                )
            }
        }
        return
    }

    val settings = project.exportSettings
    val activeLayersCount = project.effectLayers.count { it.enabled }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground),
    ) {
        StudioTopBar(
            title = "Export Studio",
            subtitle = "Media3 Transformer • H.264 MP4",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Summary Card
            Surface(
                color = StudioCard,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, PrimaryPurple.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(project.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "$activeLayersCount active GPU layers • ${project.masks.size} masks • ${project.tracks.count { it.keyframes.isNotEmpty() }} tracked curves",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryLavender,
                    )
                    Text(
                        text = "Destination: Movies/AnimationRenderer (MP4)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Progress / Result Card
            when (exportState) {
                is ExportJobState.Exporting -> {
                    Surface(
                        color = StudioCard,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, PrimaryPurple),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(exportState.statusText, style = MaterialTheme.typography.titleSmall)
                                Text("${exportState.progressPercent}%", style = MaterialTheme.typography.labelSmall, color = SecondaryLavender)
                            }
                            LinearProgressIndicator(
                                progress = { exportState.progressPercent / 100f },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = PrimaryPurple,
                                trackColor = StudioCardElevated,
                            )
                            exportState.etaSeconds?.let { eta ->
                                Text("Estimated remaining: ~${eta}s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(
                                onClick = onCancelExport,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_cancel_button"),
                            ) {
                                Text("Cancel Export", color = StatusError)
                            }
                        }
                    }
                }
                is ExportJobState.Completed -> {
                    Surface(
                        color = StudioCard,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, StatusSuccess),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.CheckCircle, null, tint = StatusSuccess)
                                Text("Export Completed", style = MaterialTheme.typography.titleMedium, color = StatusSuccess)
                            }
                            Text(
                                String.format(Locale.getDefault(), "MP4 saved • %.2f MB%s", exportState.fileSizeMb, if (exportState.galleryUri != null) " • Added to Gallery" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(exportState.shareUri, "video/mp4")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        runCatching { context.startActivity(intent) }
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Filled.PlayArrow, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "video/mp4"
                                            putExtra(Intent.EXTRA_STREAM, exportState.shareUri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        runCatching { context.startActivity(Intent.createChooser(share, "Share Rendered Video")) }
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Filled.Share, null, tint = SecondaryLavender)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share", color = SecondaryLavender)
                                }
                            }
                            OutlinedButton(
                                onClick = onResetExportState,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Text("Export Another Version")
                            }
                        }
                    }
                }
                is ExportJobState.Failed -> {
                    Surface(
                        color = StudioCard,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, StatusError),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(text = "Export Failed", color = StatusError)
                            Text(exportState.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                else -> {}
            }

            // Output Config Controls
            Surface(
                color = StudioCard,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = settings.fileName,
                        onValueChange = { v -> onUpdateSettings { it.copy(fileName = v) } },
                        label = { Text("Output File Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Resolution", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportResolution.entries.forEach { res ->
                            FilterChip(
                                selected = settings.resolution == res,
                                onClick = { onUpdateSettings { it.copy(resolution = res) } },
                                label = { Text(res.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryPurple,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                    Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportAspectRatio.entries.forEach { aspect ->
                            FilterChip(
                                selected = settings.aspectRatio == aspect,
                                onClick = { onUpdateSettings { it.copy(aspectRatio = aspect) } },
                                label = { Text(aspect.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryPurple,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                    Text("Image Fit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImageFitMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.imageFitMode == mode,
                                onClick = { onUpdateSettings { it.copy(imageFitMode = mode) } },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryPurple,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                    Text("Frame Rate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFps.entries.forEach { fps ->
                            FilterChip(
                                selected = settings.fps == fps,
                                onClick = { onUpdateSettings { it.copy(fps = fps) } },
                                label = { Text(fps.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryPurple,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                    Text("Quality & Bitrate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportQuality.entries.forEach { q ->
                            FilterChip(
                                selected = settings.quality == q,
                                onClick = { onUpdateSettings { it.copy(quality = q) } },
                                label = { Text("${q.label} (${q.bitrateMbps} Mbps)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryPurple,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Preserve Original Audio", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = settings.preserveAudio,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(preserveAudio = checked) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PrimaryPurple),
                        )
                    }
                }
            }

            if (exportState !is ExportJobState.Exporting) {
                Button(
                    onClick = onStartExport,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("export_start_button"),
                ) {
                    Text("Export MP4 (${settings.resolution.label})", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
