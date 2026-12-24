package com.example.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.aiassistant.OptionalModelSpec
import com.example.core.AppPreferences
import com.example.core.ExportFps
import com.example.core.ExportQuality
import com.example.core.ExportResolution
import com.example.core.PreviewQuality
import com.example.coreui.StatusPill
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SecondaryLavender
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import java.util.Locale

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    cacheSizeMb: Float,
    optionalModels: List<OptionalModelSpec>,
    onUpdatePreferences: ((AppPreferences) -> AppPreferences) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Dark-purple studio identity, defaults & local storage",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Appearance
        item {
            SettingsCard(title = "Appearance & Theme") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dark Violet Studio", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Default calibrated palette (#0D0D16 • #8B5CF6)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusPill(text = "Active", color = StatusSuccess)
                }
            }
        }

        // Preview & Performance
        item {
            SettingsCard(title = "Preview & Performance") {
                Text("Preview Quality", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PreviewQuality.entries.forEach { q ->
                        FilterChip(
                            selected = preferences.previewQuality == q,
                            onClick = { onUpdatePreferences { it.copy(previewQuality = q) } },
                            label = { Text(q.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryPurple,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
                SettingsToggleRow(
                    title = "Hardware Acceleration",
                    subtitle = "Prefer GPU MediaCodec & OpenGL ES rendering",
                    checked = preferences.hardwareAcceleration,
                    onCheckedChange = { checked -> onUpdatePreferences { it.copy(hardwareAcceleration = checked) } },
                )
                SettingsToggleRow(
                    title = "Auto-Save Projects",
                    subtitle = "Persist edits locally to Room as you work",
                    checked = preferences.autoSaveEnabled,
                    onCheckedChange = { checked -> onUpdatePreferences { it.copy(autoSaveEnabled = checked) } },
                )
                SettingsToggleRow(
                    title = "Show Mask Guides in Preview",
                    subtitle = "Guides are always excluded from exported MP4s",
                    checked = preferences.showMaskGuides,
                    onCheckedChange = { checked -> onUpdatePreferences { it.copy(showMaskGuides = checked) } },
                )
            }
        }

        // Default Export Settings
        item {
            SettingsCard(title = "Default Export Settings") {
                Text("Resolution", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExportResolution.entries.forEach { res ->
                        FilterChip(
                            selected = preferences.defaultExportResolution == res,
                            onClick = { onUpdatePreferences { it.copy(defaultExportResolution = res) } },
                            label = { Text(res.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryPurple,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
                Text("Frame Rate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExportFps.entries.forEach { fps ->
                        FilterChip(
                            selected = preferences.defaultExportFps == fps,
                            onClick = { onUpdatePreferences { it.copy(defaultExportFps = fps) } },
                            label = { Text(fps.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryPurple,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
                Text("Bitrate Quality", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExportQuality.entries.forEach { qual ->
                        FilterChip(
                            selected = preferences.defaultExportQuality == qual,
                            onClick = { onUpdatePreferences { it.copy(defaultExportQuality = qual) } },
                            label = { Text("${qual.label} (${qual.bitrateMbps}M)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryPurple,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
            }
        }

        // Optional Offline AI Models
        item {
            SettingsCard(title = "Optional Offline AI Models") {
                Text(
                    text = "Core effects, SDF masking, chroma key, template tracking, and local command parsing work offline without downloads. Optional neural weights (data files only) will plug into these slots in future releases.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                optionalModels.forEach { model ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(model.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${model.purpose} • ~${model.approxSizeMb} MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(
                            text = if (model.installed) "Installed" else "Future",
                            color = if (model.installed) StatusSuccess else StatusWarning,
                        )
                    }
                }
            }
        }

        // Storage & Cache
        item {
            SettingsCard(title = "Storage & Cache") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Temporary Cache & Renders", style = MaterialTheme.typography.titleSmall)
                        Text(
                            String.format(Locale.getDefault(), "%.2f MB used locally", cacheSizeMb),
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryLavender,
                        )
                    }
                    OutlinedButton(
                        onClick = onClearCache,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("clear_cache_button"),
                    ) {
                        Text("Clear Cache", color = SecondaryLavender)
                    }
                }
            }
        }

        // About
        item {
            SettingsCard(title = "About AnimationRenderer") {
                Text("Version 1.0 (Foundation + Shared GPU Engine)", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Built with Kotlin, Jetpack Compose, Material 3, Android Media3 1.11.1, OpenGL ES 2.0 shaders, Room, and DataStore. Zero broad storage permissions required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = StudioCard,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = SecondaryLavender,
            )
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PrimaryPurple,
            ),
        )
    }
}
