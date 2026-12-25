package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.navigation.StudioDestination
import com.example.navigation.mainBottomTabs
import com.example.projectmanager.StudioViewModel
import com.example.screens.AiAssistantScreen
import com.example.screens.BackgroundRemovalScreen
import com.example.screens.EditorScreen
import com.example.screens.EffectsScreen
import com.example.screens.ExportStudioScreen
import com.example.screens.HomeScreen
import com.example.screens.MaskingStudioScreen
import com.example.screens.MotionTrackingScreen
import com.example.screens.ProjectsScreen
import com.example.screens.SettingsScreen
import com.example.ui.theme.AnimationRendererTheme
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SecondaryLavender
import com.example.ui.theme.SoftLavenderTint
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBackgroundSecondary
import com.example.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            AnimationRendererTheme {
                AnimationRendererRoot()
            }
        }
    }
}

@Composable
private fun AnimationRendererRoot(
    viewModel: StudioViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: StudioDestination.HOME.route

    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val customPresets by viewModel.customPresets.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val selectedLayerId by viewModel.selectedLayerId.collectAsStateWithLifecycle()
    val selectedMaskId by viewModel.selectedMaskId.collectAsStateWithLifecycle()
    val selectedTrackId by viewModel.selectedTrackId.collectAsStateWithLifecycle()
    val playheadMs by viewModel.playheadMs.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val showMaskGuides by viewModel.showMaskGuides.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val isBusyImporting by viewModel.isBusyImporting.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val trackingState by viewModel.trackingState.collectAsStateWithLifecycle()
    val faceAiState by viewModel.faceAiState.collectAsStateWithLifecycle()
    val segAiState by viewModel.segAiState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val cacheSizeMb by viewModel.cacheSizeMb.collectAsStateWithLifecycle()
    val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val navigateTo: (StudioDestination) -> Unit = { dest ->
        if (dest.isBottomTab) {
            navController.navigate(dest.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(dest.route) {
                launchSingleTop = true
            }
        }
    }

    // Zero-permission Android Photo Picker for videos and still images
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.importMediaUri(uri) {
                navigateTo(StudioDestination.EDITOR)
            }
        }
    }

    val launchMediaPicker: () -> Unit = {
        mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
    }

    val launchDemoClip: () -> Unit = {
        viewModel.loadDemoSampleProject {
            navigateTo(StudioDestination.EDITOR)
        }
    }

    val isMainTabRoute = mainBottomTabs.any { it.destination.route == currentRoute }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground),
    ) {
        val useNavRail = maxWidth >= 600.dp && isMainTabRoute

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = StudioBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isMainTabRoute && !useNavRail) {
                    NavigationBar(
                        containerColor = StudioBackgroundSecondary,
                        tonalElevation = 0.dp,
                    ) {
                        mainBottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.destination.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(tab.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.destination.label,
                                    )
                                },
                                label = { Text(tab.destination.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SecondaryLavender,
                                    selectedTextColor = Color.White,
                                    indicatorColor = SoftLavenderTint,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.destination.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = StudioBackgroundSecondary) {
                        mainBottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.destination.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(tab.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.destination.label,
                                    )
                                },
                                label = { Text(tab.destination.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SecondaryLavender,
                                    selectedTextColor = PrimaryPurple,
                                    indicatorColor = SoftLavenderTint,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = StudioDestination.HOME.route,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(StudioDestination.HOME.route) {
                        HomeScreen(
                            projects = projects,
                            isBusyImporting = isBusyImporting,
                            onImportMedia = launchMediaPicker,
                            onTryDemoClip = launchDemoClip,
                            onOpenProject = { project ->
                                viewModel.openProject(project)
                                navigateTo(StudioDestination.EDITOR)
                            },
                            onNavigate = navigateTo,
                        )
                    }

                    composable(StudioDestination.EFFECTS.route) {
                        EffectsScreen(
                            activeProject = activeProject,
                            customPresets = customPresets,
                            onAddEffect = viewModel::addEffectFromCatalog,
                            onApplyBuiltInPreset = viewModel::applyBuiltInPreset,
                            onApplyCustomPreset = viewModel::applyCustomPreset,
                            onSavePreset = viewModel::saveCurrentStackAsPreset,
                            onOpenEditor = { navigateTo(StudioDestination.EDITOR) },
                        )
                    }

                    composable(StudioDestination.PROJECTS.route) {
                        ProjectsScreen(
                            projects = projects,
                            onImportMedia = launchMediaPicker,
                            onTryDemoClip = launchDemoClip,
                            onOpenProject = { project ->
                                viewModel.openProject(project)
                                navigateTo(StudioDestination.EDITOR)
                            },
                            onRenameProject = viewModel::renameProject,
                            onDuplicateProject = viewModel::duplicateProject,
                            onDeleteProject = viewModel::deleteProject,
                        )
                    }

                    composable(StudioDestination.SETTINGS.route) {
                        SettingsScreen(
                            preferences = preferences,
                            cacheSizeMb = cacheSizeMb,
                            optionalModels = viewModel.assistantEngine.optionalModels,
                            onUpdatePreferences = viewModel::updatePreferences,
                            onClearCache = viewModel::clearCache,
                        )
                    }

                    composable(StudioDestination.EDITOR.route) {
                        EditorScreen(
                            project = activeProject,
                            snapshotRef = viewModel.renderSnapshotRef,
                            selectedLayerId = selectedLayerId,
                            playheadMs = playheadMs,
                            isPlaying = isPlaying,
                            canUndo = canUndo,
                            canRedo = canRedo,
                            onBack = { navController.popBackStack() },
                            onImportMedia = launchMediaPicker,
                            onTryDemoClip = launchDemoClip,
                            onPlayheadChanged = viewModel::updatePlayhead,
                            onIsPlayingChanged = viewModel::setPlaying,
                            onUndo = viewModel::undo,
                            onRedo = viewModel::redo,
                            onCompareChanged = viewModel::setCompareOriginal,
                            onSelectLayer = viewModel::selectLayer,
                            onToggleLayer = viewModel::toggleLayerEnabled,
                            onUpdateLayer = { id, transform -> viewModel.updateLayer(id, false, transform) },
                            onMoveLayer = viewModel::moveLayer,
                            onDuplicateLayer = viewModel::duplicateLayer,
                            onRemoveLayer = viewModel::removeLayer,
                            onUpdateAdjustments = viewModel::updateAdjustments,
                            onUpdateTransform = viewModel::updateTransform,
                            onNavigate = navigateTo,
                        )
                    }

                    composable(StudioDestination.MASKING_STUDIO.route) {
                        MaskingStudioScreen(
                            project = activeProject,
                            snapshotRef = viewModel.renderSnapshotRef,
                            selectedMaskId = selectedMaskId,
                            playheadMs = playheadMs,
                            showMaskGuides = showMaskGuides,
                            onBack = { navController.popBackStack() },
                            onImportMedia = launchMediaPicker,
                            onTryDemoClip = launchDemoClip,
                            onToggleGuides = viewModel::setShowMaskGuides,
                            onAddMask = viewModel::addMask,
                            onSelectMask = viewModel::selectMask,
                            onUpdateMask = { transform -> viewModel.updateSelectedMask(false, transform) },
                            onUpsertKeyframe = viewModel::upsertMaskKeyframeAtPlayhead,
                            onAttachMaskToLayer = viewModel::attachMaskToSelectedLayer,
                            onPlayheadChanged = viewModel::updatePlayhead,
                            onDeleteMask = viewModel::deleteMask,
                        )
                    }

                    composable(StudioDestination.MOTION_TRACKING.route) {
                        MotionTrackingScreen(
                            project = activeProject,
                            snapshotRef = viewModel.renderSnapshotRef,
                            selectedTrackId = selectedTrackId,
                            playheadMs = playheadMs,
                            trackingState = trackingState,
                            faceAiState = faceAiState,
                            onBack = { navController.popBackStack() },
                            onImportMedia = launchMediaPicker,
                            onTryDemoClip = launchDemoClip,
                            onSelectMode = viewModel::selectOrCreateTrack,
                            onUpdateTarget = viewModel::updateTrackTargetPoint,
                            onStartTracking = viewModel::startMotionTracking,
                            onStopTracking = viewModel::stopMotionTracking,
                            onRunFaceDetection = viewModel::runOfflineFaceDetection,
                            onStopFaceDetection = viewModel::stopOfflineFaceDetection,
                            onClearTrack = viewModel::clearActiveTrack,
                            onToggleFollow = viewModel::toggleTrackFollow,
                            onAttachToLayerAndMask = viewModel::attachTrackToActiveLayerAndMask,
                            onPlayheadChanged = viewModel::updatePlayhead,
                        )
                    }

                    composable(StudioDestination.BACKGROUND_REMOVAL.route) {
                        BackgroundRemovalScreen(
                            project = activeProject,
                            snapshotRef = viewModel.renderSnapshotRef,
                            segAiState = segAiState,
                            onBack = { navController.popBackStack() },
                            onImportMedia = launchMediaPicker,
                            onTryDemoClip = launchDemoClip,
                            onUpdateBackground = viewModel::updateBackground,
                            onRunOfflineSegmentation = viewModel::runOfflineBackgroundSegmentation,
                            onStopOfflineSegmentation = viewModel::stopOfflineBackgroundSegmentation,
                            onPlayheadChanged = viewModel::updatePlayhead,
                        )
                    }

                    composable(StudioDestination.AI_ASSISTANT.route) {
                        AiAssistantScreen(
                            messages = assistantMessages,
                            hasActiveProject = activeProject != null,
                            onBack = { navController.popBackStack() },
                            onSendPrompt = viewModel::sendAssistantPrompt,
                            onApplyRecipe = viewModel::applyAssistantRecipe,
                            onOpenEditor = { navigateTo(StudioDestination.EDITOR) },
                        )
                    }

                    composable(StudioDestination.EXPORT_STUDIO.route) {
                        ExportStudioScreen(
                            project = activeProject,
                            exportState = exportState,
                            onBack = { navController.popBackStack() },
                            onImportMedia = launchMediaPicker,
                            onTryDemoClip = launchDemoClip,
                            onUpdateSettings = viewModel::updateExportSettings,
                            onStartExport = viewModel::startExport,
                            onCancelExport = viewModel::cancelExport,
                            onResetExportState = viewModel::reset    
                            onResetExportState = viewModel::reset
