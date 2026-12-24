package com.example.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ProjectState
import com.example.core.formatDurationShort
import com.example.coreui.AiAssistantArtwork
import com.example.coreui.BundledFeatureImage
import com.example.coreui.ExportStudioArtwork
import com.example.coreui.FeatureCardFrame
import com.example.coreui.StatusPill
import com.example.coreui.VideoEditorArtwork
import com.example.navigation.StudioDestination
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SecondaryLavender
import com.example.ui.theme.SoftLavenderTint
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBackgroundSecondary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardElevated
import java.io.File

@Composable
fun HomeScreen(
    projects: List<ProjectState>,
    isBusyImporting: Boolean,
    onImportMedia: () -> Unit,
    onTryDemoClip: () -> Unit,
    onOpenProject: (ProjectState) -> Unit,
    onNavigate: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioBorder),
                    color = StudioBackgroundSecondary,
                ) {
                    BundledFeatureImage(
                        drawableRes = R.drawable.ic_app_logo_fg,
                        contentDescription = "AnimationRenderer logo",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ANIMATIONRENDERER",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = "Transform ordinary videos into extraordinary visuals.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }
        }

        // Prominent media import hero card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_import_hero"),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, PrimaryPurple.copy(alpha = 0.45f)),
                color = StudioCard,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF23184A), StudioCard, Color(0xFF151426)),
                            ),
                        )
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        StatusPill(
                            text = "Shared Media3 GPU Pipeline",
                            color = SecondaryLavender,
                            backgroundColor = SoftLavenderTint,
                        )
                        Text(
                            text = "Start a New Transformation",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Import a video or still image privately using the Android Photo Picker. Still images become 6-second editable clips.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onImportMedia,
                                enabled = !isBusyImporting,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("import_video_button"),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                            ) {
                                if (isBusyImporting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.VideoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Import Media", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            OutlinedButton(
                                onClick = onTryDemoClip,
                                enabled = !isBusyImporting,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("try_demo_button"),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, StudioBorder),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = SecondaryLavender,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Demo", color = SecondaryLavender, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // Recent Projects Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Recent Projects",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (projects.isNotEmpty()) {
                        Text(
                            text = "See all",
                            style = MaterialTheme.typography.labelLarge,
                            color = SecondaryLavender,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigate(StudioDestination.PROJECTS) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("home_see_all_projects"),
                        )
                    }
                }

                if (projects.isEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(onClick = onTryDemoClip),
                        color = StudioCard,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, StudioBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(SoftLavenderTint, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = SecondaryLavender,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "No projects yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Import a video or still image, or tap Demo to generate a 6s studio test clip.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(projects.take(8), key = { it.id }) { project ->
                            RecentProjectCard(
                                project = project,
                                onClick = { onOpenProject(project) },
                            )
                        }
                    }
                }
            }
        }

        // Studio Workspaces Section Title
        item {
            Text(
                text = "Studio Workspaces",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        // Feature Cards 2-column rows
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FeatureCardFrame(
                    title = "Video Editor",
                    description = "Layers, timeline, color & live GPU preview",
                    badge = "GPU Live",
                    badgeColor = StatusSuccess,
                    onClick = { onNavigate(StudioDestination.EDITOR) },
                    testTag = "card_video_editor",
                    modifier = Modifier.weight(1f),
                ) { VideoEditorArtwork() }

                FeatureCardFrame(
                    title = "Creative Effects",
                    description = "54 effects across Anime, Comic & Warp",
                    badge = "6 Categories",
                    onClick = { onNavigate(StudioDestination.EFFECTS) },
                    testTag = "card_creative_effects",
                    modifier = Modifier.weight(1f),
                ) {
                    BundledFeatureImage(
                        drawableRes = R.drawable.img_feature_effects,
                        contentDescription = "Creative effects before and after",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FeatureCardFrame(
                    title = "Masking Studio",
                    description = "Per-layer SDF masks, feather & keyframes",
                    badge = "First-Class",
                    onClick = { onNavigate(StudioDestination.MASKING_STUDIO) },
                    testTag = "card_masking_studio",
                    modifier = Modifier.weight(1f),
                ) {
                    BundledFeatureImage(
                        drawableRes = R.drawable.img_feature_masking,
                        contentDescription = "Vector masking selection",
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                FeatureCardFrame(
                    title = "Motion Tracking",
                    description = "On-device point & object keyframe tracking",
                    badge = "Offline",
                    badgeColor = StatusSuccess,
                    onClick = { onNavigate(StudioDestination.MOTION_TRACKING) },
                    testTag = "card_motion_tracking",
                    modifier = Modifier.weight(1f),
                ) {
                    BundledFeatureImage(
                        drawableRes = R.drawable.img_feature_tracking,
                        contentDescription = "Motion tracking reticle",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FeatureCardFrame(
                    title = "Background Removal",
                    description = "Chroma key, spill control & replacements",
                    badge = "GPU Key",
                    onClick = { onNavigate(StudioDestination.BACKGROUND_REMOVAL) },
                    testTag = "card_background_removal",
                    modifier = Modifier.weight(1f),
                ) {
                    BundledFeatureImage(
                        drawableRes = R.drawable.img_feature_bgremove,
                        contentDescription = "Background removal subject cutout",
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                FeatureCardFrame(
                    title = "AI Assistant",
                    description = "Turn instructions into real edit layers",
                    badge = "Local Engine",
                    onClick = { onNavigate(StudioDestination.AI_ASSISTANT) },
                    testTag = "card_ai_assistant",
                    modifier = Modifier.weight(1f),
                ) { AiAssistantArtwork() }
            }
        }

        item {
            FeatureCardFrame(
                title = "Export Studio",
                description = "Hardware-accelerated Media3 MP4 export matching every previewed layer, mask, and tracking curve",
                badge = "480p–4K",
                badgeColor = StatusSuccess,
                onClick = { onNavigate(StudioDestination.EXPORT_STUDIO) },
                testTag = "card_export_studio",
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ExportStudioArtwork()
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = SecondaryLavender.copy(alpha = 0.7f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                            .size(20.dp),
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun RecentProjectCard(
    project: ProjectState,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .width(176.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("recent_project_${project.id}"),
        color = StudioCard,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(StudioCardElevated),
            ) {
                val thumbFile = project.thumbnailPath?.let { File(it) }
                if (thumbFile != null && thumbFile.exists()) {
                    AsyncImage(
                        model = thumbFile,
                        contentDescription = project.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    VideoEditorArtwork()
                }
                StatusPill(
                    text = formatDurationShort(project.durationMs),
                    color = Color.White,
                    backgroundColor = StudioBackground.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                )
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${project.effectLayers.size} layers • ${project.masks.size} masks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
