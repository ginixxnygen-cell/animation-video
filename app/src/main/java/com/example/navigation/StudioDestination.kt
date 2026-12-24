package com.example.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class StudioDestination(
    val route: String,
    val label: String,
    val isBottomTab: Boolean = false,
) {
    HOME("home", "Home", true),
    EFFECTS("effects", "Effects", true),
    PROJECTS("projects", "Projects", true),
    SETTINGS("settings", "Settings", true),
    EDITOR("editor", "Video Editor", false),
    AI_ASSISTANT("ai_assistant", "AI Assistant", false),
    MASKING_STUDIO("masking_studio", "Masking Studio", false),
    MOTION_TRACKING("motion_tracking", "Motion Tracking", false),
    BACKGROUND_REMOVAL("background_removal", "Background Removal", false),
    EXPORT_STUDIO("export_studio", "Export Studio", false),
}

data class BottomTabItem(
    val destination: StudioDestination,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

val mainBottomTabs: List<BottomTabItem> = listOf(
    BottomTabItem(StudioDestination.HOME, Icons.Filled.Home, Icons.Outlined.Home),
    BottomTabItem(StudioDestination.EFFECTS, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    BottomTabItem(StudioDestination.PROJECTS, Icons.Filled.Folder, Icons.Outlined.Folder),
    BottomTabItem(StudioDestination.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings),
)
