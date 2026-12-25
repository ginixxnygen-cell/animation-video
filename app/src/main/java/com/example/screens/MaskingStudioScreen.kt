package com.example.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ExportAspectRatio
import com.example.core.ImageFitMode
import com.example.core.KeyframeMath
import com.example.core.MaskDefinition
import com.example.core.MaskScope
import com.example.core.MaskShape
import com.example.core.ProjectState
import com.example.core.RenderSnapshot
import com.example.core.formatTimecode
import com.example.coreui.EmptyMediaStateCard
import com.example.coreui.StatusPill
import com.example.coreui.StudioLabeledSlider
import com.example.coreui.StudioTopBar
import com.example.mediaengine.VideoPreviewSurface
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SecondaryLavender
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.delay

@Composable
fun MaskingStudioScreen(
    project: ProjectState?,
    snapshotRef: AtomicReference<RenderSnapshot>,
    selectedMaskId: String?,
    playheadMs: Long,
    showMaskGuides: Boolean,
    onBack: () -> Unit,
    onImportMedia: () -> Unit,
    onTryDemoClip: () -> Unit,
    onToggleGuides: (Boolean) -> Unit,
    onAddMask: (MaskShape) -> Unit,
    onSelectMask: (String) -> Unit,
    onUpdateMask: ((MaskDefinition) -> MaskDefinition) -> Unit,
    onUpsertKeyframe: (centerX: Float?, centerY: Float?, scaleX: Float?, scaleY: Float?, rotationDeg: Float?) -> Unit,
    onAttachMaskToLayer: (String, MaskScope) -> Unit,
    onPlayheadChanged: (Long) -> Unit,
    onDeleteMask: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    if (project == null) {
        Column(modifier = modifier.fillMaxSize().background(StudioBackground)) {
            StudioTopBar(title = "Masking Studio", onBack = onBack)
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyMediaStateCard(
                    title = "Load a Video to Mask",
                    subtitle = "Create precision GPU masks, feather edges, keyframe frame-by-frame motion, and attach masks to individual effect layers.",
                    actionLabel = "Import Media",
                    onAction = onImportMedia,
                    secondaryLabel = "Try 6s Demo Clip",
                    onSecondaryAction = onTryDemoClip,
                )
            }
        }
        return
    }

    val mask = project.masks.firstOrNull { it.id == selectedMaskId } ?: project.masks.firstOrNull()
    val interp = mask?.let { KeyframeMath.interpolateMask(it, playheadMs * 1000L) }

    var seekRequestMs by remember { mutableStateOf<Long?>(null) }

    // A paused video keeps its old frame, so redraw it after a mask changes.
    LaunchedEffect(project.masks, showMaskGuides) {
        delay(40L)
        seekRequestMs = playheadMs
    }

    // The mask area must have the same shape as the picture, not the whole black box.
    val sourceRatio = project.width.coerceAtLeast(1).toFloat() / project.height.coerceAtLeast(1)
    val outputRatio = project.exportSettings.aspectRatio.ratio ?: sourceRatio
    val pictureRatio = if (
        project.exportSettings.aspectRatio == ExportAspectRatio.ORIGINAL ||
        project.exportSettings.imageFitMode != ImageFitMode.FIT
    ) null else sourceRatio

    Column(modifier = modifier.fillMaxSize().background(StudioBackground)) {
        StudioTopBar(
            title = "Masking Studio",
            subtitle = "Per-layer GPU SDF masks • ${mask?.keyframes?.size ?: 0} keyframes",
            onBack = onBack,
        ) {
            IconButton(onClick = { onToggleGuides(!showMaskGuides) }) {
                Icon(
                    if (showMaskGuides) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = "Toggle mask guides",
                    tint = SecondaryLavender,
                )
            }
        }

        // Direct-manipulation Mask Canvas overlaid over live Media3 preview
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
                seekRequestMs = seekRequestMs,
                onSeekConsumed = { seekRequestMs = null },
                isPlayingRequested = false,
                onPositionChanged = onPlayheadChanged,
                modifier = Modifier.fillMaxSize(),
            )
            if (mask != null && interp != null && showMaskGuides) {
                val latest by rememberUpdatedState(interp)
                val upsert by rememberUpdatedState(onUpsertKeyframe)
                Canvas(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .aspectRatio(outputRatio)
                        .then(
                            if (pictureRatio == null) Modifier
                            else Modifier.wrapContentSize(Alignment.Center).aspectRatio(pictureRatio),
                        )
                        .pointerInput(mask.id) {
                            var x = 0f
                            var y = 0f
                            detectDragGestures(
                                onDragStart = {
                                    x = latest.centerX
                                    y = latest.centerY
                                },
                            ) { change, dragAmount ->
                                change.consume()
                                x = (x + dragAmount.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                y = (y + dragAmount.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                upsert(x, y, null, null, null)
                            }
                        },
                ) {
                    val cx = interp.centerX * size.width
                    val cy = interp.centerY * size.height
                    val mw = interp.scaleX * size.width
                    val mh = interp.scaleY * size.height
                    val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    rotate(degrees = interp.rotationDeg, pivot = Offset(cx, cy)) {
                        when (mask.shape) {
                            MaskShape.RECTANGLE -> drawRoundRect(
                                color = SecondaryLavender,
                                topLeft = Offset(cx - mw / 2f, cy - mh / 2f),
                                size = Size(mw, mh),
                                cornerRadius = CornerRadius(interp.cornerRadius * minOf(mw, mh)),
                                style = Stroke(width = 3f, pathEffect = dash),
                            )
                            MaskShape.SPLIT -> drawLine(
                                color = SecondaryLavender,
                                start = Offset(cx, 0f),
                                end = Offset(cx, size.height),
                                strokeWidth = 3f,
                                pathEffect = dash,
                            )
                            else -> drawOval(
                                color = SecondaryLavender,
                                topLeft = Offset(cx - mw / 2f, cy - mh / 2f),
                                size = Size(mw, mh),
                                style = Stroke(width = 3f, pathEffect = dash),
                            )
                        }
                    }
                    // Center anchor handle
                    drawCircle(color = PrimaryPurple, radius = 12f, center = Offset(cx, cy))
                    drawCircle(color = Color.White, radius = 5f, center = Offset(cx, cy))
                }
            }
            StatusPill(
                text = "Drag to move • ${formatTimecode(playheadMs)}",
                color = Color.White,
                backgroundColor = StudioBackground.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Time slider: pick a time, then move the mask to make a keyframe there
            val endMs = project.durationMs.coerceAtLeast(100L)
            StudioLabeledSlider(
                "Time",
                playheadMs.coerceIn(0L, endMs).toFloat(),
                0f..endMs.toFloat(),
                formatTimecode(playheadMs),
            ) { v ->
                seekRequestMs = v.toLong()
            }

            // Mask selector row
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                project.masks.forEach { m ->
                    FilterChip(
                        selected = m.id == mask?.id,
                        onClick = { onSelectMask(m.id) },
                        label = { Text(m.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryPurple,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
                OutlinedButton(
                    onClick = { onAddMask(MaskShape.ELLIPSE) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.height(48.dp).testTag("mask_add_button"),
                ) {
                    Icon(Icons.Filled.Add, null, tint = SecondaryLavender)
                    Spacer(Modifier.width(4.dp))
                    Text("New Mask", color = SecondaryLavender)
                }
            }

            if (mask != null && interp != null) {
                // Shapes
                Text("Mask Shape", style = MaterialTheme.typography.titleSmall, color = SecondaryLavender)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MaskShape.entries.forEach { shape ->
                        FilterChip(
                            selected = mask.shape == shape,
                            onClick = { onUpdateMask { it.copy(shape = shape) } },
                            label = { Text(shape.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryPurple,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
                if (mask.shape !in listOf(MaskShape.ELLIPSE, MaskShape.RECTANGLE, MaskShape.SPLIT)) {
                    Text(
                        text = "${mask.shape.label} freehand/bezier path rasterization uses the SDF ellipse region in this build; analytical polygon & brush strokes arrive in Stage 6.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning,
                    )
                }

                // Controls Card
                Surface(
                    color = StudioCard,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioLabeledSlider("Feather", mask.feather, 0f..1f, "${(mask.feather * 100).toInt()}%") { v ->
                            onUpdateMask { it.copy(feather = v) }
                        }
                        StudioLabeledSlider("Opacity", mask.opacity, 0f..1f, "${(mask.opacity * 100).toInt()}%") { v ->
                            onUpdateMask { it.copy(opacity = v) }
                        }
                        StudioLabeledSlider("Expand / Contract", mask.expansion, -0.5f..0.5f, "${(mask.expansion * 100).toInt()}") { v ->
                            onUpdateMask { it.copy(expansion = v) }
                        }
                        StudioLabeledSlider("Width", interp.scaleX, 0.08f..1.2f, "${(interp.scaleX * 100).toInt()}%") { v ->
                            onUpsertKeyframe(null, null, v, null, null)
                        }
                        StudioLabeledSlider("Height", interp.scaleY, 0.08f..1.2f, "${(interp.scaleY * 100).toInt()}%") { v ->
                            onUpsertKeyframe(null, null, null, v, null)
                        }
                        StudioLabeledSlider("Rotation", interp.rotationDeg, -180f..180f, "${interp.rotationDeg.toInt()}°") { v ->
                            onUpsertKeyframe(null, null, null, null, v)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Invert Mask", style = MaterialTheme.typography.titleSmall)
                            Switch(
                                checked = mask.inverted,
                                onCheckedChange = { inv -> onUpdateMask { it.copy(inverted = inv) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PrimaryPurple),
                            )
                        }
                    }
                }

                // Actions
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onAttachMaskToLayer(mask.id, MaskScope.INSIDE) },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("mask_attach_layer"),
                    ) {
                        Icon(Icons.Filled.Link, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Attach to Layer")
                    }
                    OutlinedButton(
                        onClick = { onUpsertKeyframe(interp.centerX, interp.centerY, interp.scaleX, interp.scaleY, interp.rotationDeg) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("mask_add_keyframe"),
                    ) {
                        Text("Set Keyframe", color = SecondaryLavender)
                    }
                }
                OutlinedButton(
                    onClick = { onDeleteMask(mask.id) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mask_delete_button"),
                ) {
                    Icon(Icons.Filled.Delete, null, tint = StatusWarning)
                    Spacer(Modifier.width(6.dp))
                    Text("Delete Mask", color = StatusWarning)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
