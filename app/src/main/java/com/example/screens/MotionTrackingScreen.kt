package com.example.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.KeyframeMath
import com.example.core.ProjectState
import com.example.core.RenderSnapshot
import com.example.core.TrackingMode
import com.example.coreui.EmptyMediaStateCard
import com.example.coreui.StatusPill
import com.example.coreui.StudioTopBar
import com.example.mediaengine.VideoPreviewSurface
import com.example.projectmanager.OfflineAiJobState
import com.example.projectmanager.TrackingJobUiState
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
fun MotionTrackingScreen(
    project: ProjectState?,
    snapshotRef: AtomicReference<RenderSnapshot>,
    selectedTrackId: String?,
    playheadMs: Long,
    trackingState: TrackingJobUiState,
    faceAiState: OfflineAiJobState,
    onBack: () -> Unit,
    onImportMedia: () -> Unit,
    onTryDemoClip: () -> Unit,
    onSelectMode: (TrackingMode) -> Unit,
    onUpdateTarget: (Float, Float) -> Unit,
    onStartTracking: () -> Unit,
    onStopTracking: () -> Unit,
    onRunFaceDetection: () -> Unit,
    onStopFaceDetection: () -> Unit,
    onClearTrack: () -> Unit,
    onToggleFollow: (followX: Boolean?, followY: Boolean?, visible: Boolean?) -> Unit,
    onAttachToLayerAndMask: () -> Unit,
    onPlayheadChanged: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    if (project == null) {
        Column(modifier = modifier.fillMaxSize().background(StudioBackground)) {
            StudioTopBar(title = "Motion Tracking", onBack = onBack)
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyMediaStateCard(
                    title = "Load a Video to Track",
                    subtitle = "Detect faces offline with ML Kit landmarks (eyes, nose, mouth, cheeks) or track any moving object across frames.",
                    actionLabel = "Import Media",
                    onAction = onImportMedia,
                    secondaryLabel = "Try 6s Demo Clip",
                    onSecondaryAction = onTryDemoClip,
                )
            }
        }
        return
    }

    val track = project.tracks.firstOrNull { it.id == selectedTrackId } ?: project.tracks.firstOrNull()
    val currentPoint = track?.let { KeyframeMath.interpolateTrack(it, playheadMs * 1000L) }
    val faceFrame = KeyframeMath.interpolateFace(project.faceFrames, playheadMs * 1000L)
    val avgConfidence = track?.let { KeyframeMath.averageConfidence(it) } ?: 0f

    Column(modifier = modifier.fillMaxSize().background(StudioBackground)) {
        StudioTopBar(
            title = "Motion Tracking",
            subtitle = "Offline Face AI (${project.faceFrames.size}) & template tracker",
            onBack = onBack,
        )

        // Interactive Preview with live face landmark overlay + tap-to-place reticle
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
                isPlayingRequested = false,
                onPositionChanged = onPlayheadChanged,
                modifier = Modifier.fillMaxSize(),
            )
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            onUpdateTarget(
                                (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                            )
                        }
                    },
            ) {
                // Draw detected ML Kit face landmark mesh points
                if (faceFrame != null && (track?.visible != false)) {
                    val fw = faceFrame.faceWidth * size.width
                    val fh = faceFrame.faceHeight * size.height
                    val fcX = faceFrame.centerX * size.width
                    val fcY = faceFrame.centerY * size.height
                    drawRect(
                        color = StatusSuccess.copy(alpha = 0.75f),
                        topLeft = Offset(fcX - fw / 2f, fcY - fh / 2f),
                        size = Size(fw, fh),
                        style = Stroke(width = 2.5f),
                    )
                    listOf(
                        faceFrame.leftEye,
                        faceFrame.rightEye,
                        faceFrame.nose,
                        faceFrame.mouth,
                        faceFrame.leftCheek,
                        faceFrame.rightCheek,
                    ).forEach { pt ->
                        val p = Offset(pt.x * size.width, pt.y * size.height)
                        drawCircle(color = StatusSuccess, radius = 6f, center = p)
                        drawCircle(color = Color.White, radius = 2.5f, center = p)
                    }
                }

                if (track != null && track.visible) {
                    if (track.keyframes.size > 1) {
                        val path = Path()
                        track.keyframes.forEachIndexed { idx, kf ->
                            val pt = Offset(kf.x * size.width, kf.y * size.height)
                            if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                        }
                        drawPath(path, color = SecondaryLavender.copy(alpha = 0.7f), style = Stroke(width = 3f))
                    }
                    val target = currentPoint ?: return@Canvas
                    val cx = target.x * size.width
                    val cy = target.y * size.height
                    drawCircle(color = PrimaryPurple, radius = 26f, center = Offset(cx, cy), style = Stroke(width = 3f))
                    drawCircle(color = Color.White, radius = 5f, center = Offset(cx, cy))
                }
            }
            StatusPill(
                text = if (faceFrame != null) "Face AI locked" else "Tap subject to set reticle",
                color = if (faceFrame != null) StatusSuccess else Color.White,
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
            Text("Tracking Mode", style = MaterialTheme.typography.titleSmall, color = SecondaryLavender)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TrackingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = track?.mode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryPurple,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }

            // Dedicated Offline Face AI Card (one-tap detection powering Big Mouth, Big Eyes, etc.)
            Surface(
                color = StudioCard,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Offline Face Recognition (ML Kit)", style = MaterialTheme.typography.titleSmall)
                        StatusPill(text = "No Internet", color = StatusSuccess)
                    }
                    Text(
                        text = "Detects eyes, nose, mouth, and cheeks across the clip so Funny Face deformations follow moving faces identically in preview and export.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (faceAiState.isRunning || faceAiState.statusText.isNotEmpty() || faceAiState.error != null) {
                        LinearProgressIndicator(
                            progress = { faceAiState.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = StatusSuccess,
                            trackColor = StudioCardElevated,
                        )
                        Text(
                            text = faceAiState.error ?: faceAiState.statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (faceAiState.error != null) StatusWarning else StatusSuccess,
                        )
                    }
                    Button(
                        onClick = if (faceAiState.isRunning) onStopFaceDetection else onRunFaceDetection,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("track_detect_faces_button"),
                    ) {
                        Icon(if (faceAiState.isRunning) Icons.Filled.Stop else Icons.Filled.Face, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (faceAiState.isRunning) "Stop Face Scan" else "Detect & Track Face (Offline AI)")
                    }
                }
            }

            if (trackingState.isTracking || trackingState.statusText.isNotEmpty() || trackingState.error != null) {
                Surface(
                    color = StudioCard,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { trackingState.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = PrimaryPurple,
                            trackColor = StudioCardElevated,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = trackingState.error ?: trackingState.statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (trackingState.error != null) StatusWarning else SecondaryLavender,
                            )
                            if (track != null && track.keyframes.isNotEmpty()) {
                                StatusPill(
                                    text = "${(avgConfidence * 100).toInt()}% conf",
                                    color = if (avgConfidence > 0.6f) StatusSuccess else StatusWarning,
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = if (trackingState.isTracking) onStopTracking else onStartTracking,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("track_start_stop"),
                ) {
                    Icon(if (trackingState.isTracking) Icons.Filled.Stop else Icons.Filled.CenterFocusStrong, null, tint = SecondaryLavender)
                    Spacer(Modifier.width(6.dp))
                    Text(if (trackingState.isTracking) "Stop Object" else "Track Object", color = SecondaryLavender)
                }
                OutlinedButton(
                    onClick = onClearTrack,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.height(48.dp).testTag("track_clear"),
                ) {
                    Icon(Icons.Filled.Delete, null, tint = SecondaryLavender)
                }
            }

            Button(
                onClick = onAttachToLayerAndMask,
                enabled = track != null && track.keyframes.isNotEmpty(),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("track_attach_button"),
            ) {
                Icon(Icons.Filled.Link, null)
                Spacer(Modifier.width(6.dp))
                Text("Attach Track to Mask & Effect Layer")
            }

            if (track != null) {
                Surface(
                    color = StudioCard,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrackToggle("Follow X Axis", track.followX) { onToggleFollow(it, null, null) }
                        TrackToggle("Follow Y Axis", track.followY) { onToggleFollow(null, it, null) }
                        TrackToggle("Show Reticle & Face Landmarks", track.visible) { onToggleFollow(null, null, it) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun TrackToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PrimaryPurple),
        )
    }
}
