package com.example.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CustomPreset
import com.example.core.EffectCategory
import com.example.core.EngineSupportStatus
import com.example.core.MaskScope
import com.example.core.ProjectState
import com.example.coreui.StatusPill
import com.example.effectsengine.EffectDefinition
import com.example.effectsengine.EffectsCatalog
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SecondaryLavender
import com.example.ui.theme.SoftLavenderTint
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCardElevated

@Composable
fun EffectsScreen(
    activeProject: ProjectState?,
    customPresets: List<CustomPreset>,
    onAddEffect: (EffectDefinition, MaskScope) -> Unit,
    onApplyBuiltInPreset: (String) -> Unit,
    onApplyCustomPreset: (CustomPreset) -> Unit,
    onSavePreset: (String) -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCategory by remember { mutableStateOf<EffectCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedEffect by remember { mutableStateOf<EffectDefinition?>(null) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }

    val filtered = remember(selectedCategory, searchQuery) {
        EffectsCatalog.allEffects.filter { def ->
            val catOk = selectedCategory == null || def.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val queryOk = q.isEmpty() || def.name.lowercase().contains(q) || def.shortDescription.lowercase().contains(q)
            catOk && queryOk
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground),
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Effects Library",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${EffectsCatalog.allEffects.size} GPU effects • tap to select intentionally",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { showSavePresetDialog = true },
                    modifier = Modifier.testTag("save_preset_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.BookmarkAdd,
                        contentDescription = "Save current layer stack as preset",
                        tint = SecondaryLavender,
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search Anime, Swirl, Neon, Big Mouth...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = StudioCard,
                    unfocusedContainerColor = StudioCard,
                    focusedBorderColor = PrimaryPurple,
                    unfocusedBorderColor = StudioBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("effects_search_input"),
            )

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${EffectsCatalog.allEffects.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrimaryPurple,
                        selectedLabelColor = Color.White,
                    ),
                )
                EffectCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryPurple,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }
        }

        // Catalog list
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (selectedCategory == null && searchQuery.isBlank()) {
                item {
                    Text(
                        text = "Curated Stacked Presets",
                        style = MaterialTheme.typography.titleSmall,
                        color = SecondaryLavender,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EffectsCatalog.builtInPresets.forEach { preset ->
                            Surface(
                                modifier = Modifier
                                    .width(164.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable {
                                        onApplyBuiltInPreset(preset.id)
                                        if (activeProject != null) onOpenEditor()
                                    }
                                    .testTag("preset_${preset.id}"),
                                color = StudioCard,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, StudioBorder),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = SecondaryLavender,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                        customPresets.forEach { cp ->
                            Surface(
                                modifier = Modifier
                                    .width(164.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable {
                                        onApplyCustomPreset(cp)
                                        if (activeProject != null) onOpenEditor()
                                    },
                                color = SoftLavenderTint,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, PrimaryPurple.copy(alpha = 0.45f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    StatusPill(text = "Saved", color = SecondaryLavender)
                                    Text(cp.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    Text(cp.description, style = MaterialTheme.typography.bodySmall, color = SecondaryLavender)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            items(filtered, key = { it.id }) { effect ->
                val isSelected = selectedEffect?.id == effect.id
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { selectedEffect = if (isSelected) null else effect }
                        .testTag("effect_row_${effect.id}"),
                    color = if (isSelected) StudioCardElevated else StudioCard,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, if (isSelected) PrimaryPurple else StudioBorder),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(Color(effect.accentHex), Color(0xFF1F163D)),
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = effect.name.take(2).uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = effect.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = effect.shortDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            StatusPill(
                                text = if (effect.supportStatus == EngineSupportStatus.GPU_REALTIME) effect.category.label.split(" ").first() else "Face AI",
                                color = StatusSuccess,
                                backgroundColor = StudioBackground,
                            )
                        }

                        if (isSelected) {
                            if (effect.supportStatus == EngineSupportStatus.FACE_MODEL_OPTIONAL) {
                                Text(
                                    text = "Powered by bundled offline ML Kit Face AI. Run \"Detect & Track Face\" in Motion Tracking so eyes, mouth, nose, and cheeks anchor precisely in preview and export.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusSuccess,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        onAddEffect(effect, MaskScope.GLOBAL)
                                        selectedEffect = null
                                        if (activeProject != null) onOpenEditor()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("apply_effect_global_${effect.id}"),
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Layer")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onAddEffect(effect, MaskScope.INSIDE)
                                        selectedEffect = null
                                        if (activeProject != null) onOpenEditor()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("apply_effect_masked_${effect.id}"),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, PrimaryPurple.copy(alpha = 0.6f)),
                                ) {
                                    Text("Add Masked", color = SecondaryLavender)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = StudioCardElevated,
            title = { Text("Save Current Look as Preset") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSavePreset(presetName)
                        presetName = ""
                        showSavePresetDialog = false
                    },
                ) { Text("Save", color = SecondaryLavender) }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            },
        )
    }
}
