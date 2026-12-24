package com.example.projectmanager

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistant.AssistantMessage
import com.example.aiassistant.EditRecipe
import com.example.aiassistant.LocalCommandAssistantEngine
import com.example.core.AppPreferences
import com.example.core.BackgroundConfig
import com.example.core.BaseAdjustments
import com.example.core.CustomPreset
import com.example.core.EffectLayer
import com.example.core.ExportSettings
import com.example.core.KeyframeMath
import com.example.core.MaskDefinition
import com.example.core.MaskKeyframe
import com.example.core.MaskScope
import com.example.core.MaskShape
import com.example.core.Point2D
import com.example.core.ProjectState
import com.example.core.RenderSnapshot
import com.example.core.TrackKeyframe
import com.example.core.TrackingMode
import com.example.core.TrackingTrack
import com.example.datastorage.ProjectRepository
import com.example.datastorage.SettingsStore
import com.example.datastorage.StudioDatabase
import com.example.effectsengine.EffectDefinition
import com.example.effectsengine.EffectsCatalog
import com.example.exportengine.ExportJobState
import com.example.exportengine.ExportManager
import com.example.mediaengine.SampleVideoGenerator
import com.example.offlineai.OfflineFaceDetectorEngine
import com.example.offlineai.OfflineSegmentationEngine
import com.example.trackingengine.MotionTrackerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

data class TrackingJobUiState(
    val isTracking: Boolean = false,
    val progress: Float = 0f,
    val statusText: String = "",
    val error: String? = null,
)

data class OfflineAiJobState(
    val isRunning: Boolean = false,
    val progress: Float = 0f,
    val statusText: String = "",
    val error: String? = null,
)

class AppContainer(context: Context) {
    private val db = StudioDatabase.getInstance(context)
    val repository = ProjectRepository(db.projectDao(), db.presetDao())
    val settingsStore = SettingsStore(context)
    val trackerEngine = MotionTrackerEngine()
    val exportManager = ExportManager(context)
    val assistantEngine = LocalCommandAssistantEngine()
    val faceDetectorEngine = OfflineFaceDetectorEngine()
    val segmentationEngine = OfflineSegmentationEngine()
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val container = AppContainer(appContext)
    private val repository = container.repository
    private val settingsStore = container.settingsStore
    private val trackerEngine = container.trackerEngine
    private val exportManager = container.exportManager
    val assistantEngine = container.assistantEngine

    val projects: StateFlow<List<ProjectState>> = repository.projectsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val customPresets: StateFlow<List<CustomPreset>> = repository.presetsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val preferences: StateFlow<AppPreferences> = settingsStore.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppPreferences(),
    )

    private val _activeProject = MutableStateFlow<ProjectState?>(null)
    val activeProject: StateFlow<ProjectState?> = _activeProject.asStateFlow()

    private val _selectedLayerId = MutableStateFlow<String?>(null)
    val selectedLayerId: StateFlow<String?> = _selectedLayerId.asStateFlow()

    private val _selectedMaskId = MutableStateFlow<String?>(null)
    val selectedMaskId: StateFlow<String?> = _selectedMaskId.asStateFlow()

    private val _selectedTrackId = MutableStateFlow<String?>(null)
    val selectedTrackId: StateFlow<String?> = _selectedTrackId.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _compareOriginal = MutableStateFlow(false)
    val compareOriginal: StateFlow<Boolean> = _compareOriginal.asStateFlow()

    private val _showMaskGuides = MutableStateFlow(true)
    val showMaskGuides: StateFlow<Boolean> = _showMaskGuides.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _isBusyImporting = MutableStateFlow(false)
    val isBusyImporting: StateFlow<Boolean> = _isBusyImporting.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _trackingState = MutableStateFlow(TrackingJobUiState())
    val trackingState: StateFlow<TrackingJobUiState> = _trackingState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportJobState>(ExportJobState.Idle)
    val exportState: StateFlow<ExportJobState> = _exportState.asStateFlow()

    private val _faceAiState = MutableStateFlow(OfflineAiJobState())
    val faceAiState: StateFlow<OfflineAiJobState> = _faceAiState.asStateFlow()

    private val _segAiState = MutableStateFlow(OfflineAiJobState())
    val segAiState: StateFlow<OfflineAiJobState> = _segAiState.asStateFlow()

    private val _cacheSizeMb = MutableStateFlow(0f)
    val cacheSizeMb: StateFlow<Float> = _cacheSizeMb.asStateFlow()

    private val _assistantMessages = MutableStateFlow(
        listOf(
            AssistantMessage(
                isUser = false,
                text = "Welcome to the offline Local Command Engine. Describe the transformation you want and I'll generate real GPU layers, masks, and adjustments you can apply straight to your active project.",
            ),
        ),
    )
    val assistantMessages: StateFlow<List<AssistantMessage>> = _assistantMessages.asStateFlow()

    /**
     * Thread-safe snapshot reference read by the OpenGL ES shader on every rendered frame.
     */
    val renderSnapshotRef: AtomicReference<RenderSnapshot> = AtomicReference(RenderSnapshot())

    private val undoStack = ArrayDeque<ProjectState>()
    private val redoStack = ArrayDeque<ProjectState>()
    private var trackingJob: Job? = null
    private var faceAiJob: Job? = null
    private var segAiJob: Job? = null

    init {
        refreshStorageStats()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun updatePlayhead(ms: Long) {
        _playheadMs.value = ms.coerceAtLeast(0L)
    }

    fun setPlaying(playing: Boolean) {
        _isPlaying.value = playing
    }

    fun setCompareOriginal(compare: Boolean) {
        _compareOriginal.value = compare
        syncRenderSnapshot()
    }

    fun setShowMaskGuides(show: Boolean) {
        _showMaskGuides.value = show
        syncRenderSnapshot()
    }

    fun importVideoUri(uri: Uri, onReady: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusyImporting.value = true
            try {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                val meta = withContext(Dispatchers.IO) { extractMetadataAndThumbnail(uri) }
                val prefs = preferences.value
                val project = ProjectState(
                    title = "Edit ${projects.value.size + 1}",
                    videoUri = uri.toString(),
                    thumbnailPath = meta.thumbnailPath,
                    width = meta.width,
                    height = meta.height,
                    durationMs = meta.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = meta.durationMs,
                    masks = listOf(MaskDefinition(name = "Main Mask", shape = MaskShape.ELLIPSE)),
                    exportSettings = ExportSettings(
                        resolution = prefs.defaultExportResolution,
                        fps = prefs.defaultExportFps,
                        quality = prefs.defaultExportQuality,
                    ),
                )
                repository.saveProject(project)
                setActiveProjectInternal(project, resetHistory = true)
                _statusMessage.value = "Video imported (${meta.width}x${meta.height})"
                onReady()
            } catch (error: Exception) {
                _statusMessage.value = "Import failed: ${error.localizedMessage ?: "Unknown error"}"
            } finally {
                _isBusyImporting.value = false
            }
        }
    }

    fun loadDemoSampleProject(onReady: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusyImporting.value = true
            val result = SampleVideoGenerator.generateDemoClip(appContext)
            val meta = withContext(Dispatchers.IO) { extractMetadataAndThumbnail(Uri.parse(result.uri)) }
            val prefs = preferences.value
            val demoMask = MaskDefinition(
                name = "Hero Orb Mask",
                shape = MaskShape.ELLIPSE,
                feather = 0.2f,
                keyframes = listOf(MaskKeyframe(timeUs = 0L, centerX = 0.5f, centerY = 0.5f, scaleX = 0.28f, scaleY = 0.34f)),
            )
            val project = ProjectState(
                title = "Studio Demo Clip",
                videoUri = result.uri,
                thumbnailPath = meta.thumbnailPath,
                width = result.width,
                height = result.height,
                durationMs = result.durationMs,
                trimStartMs = 0L,
                trimEndMs = result.durationMs,
                masks = listOf(demoMask),
                effectLayers = listOf(
                    EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("cl_cinematic"), MaskScope.GLOBAL)
                        .copy(intensity = 0.55f),
                ),
                exportSettings = ExportSettings(
                    resolution = prefs.defaultExportResolution,
                    fps = prefs.defaultExportFps,
                    quality = prefs.defaultExportQuality,
                    fileName = "AnimationRenderer_Demo",
                ),
            )
            repository.saveProject(project)
            setActiveProjectInternal(project, resetHistory = true)
            _isBusyImporting.value = false
            _statusMessage.value = "Loaded 6s 720p studio demo clip"
            onReady()
        }
    }

    fun openProject(project: ProjectState) {
        setActiveProjectInternal(project, resetHistory = true)
    }

    fun renameProject(projectId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val target = projects.value.firstOrNull { it.id == projectId } ?: repository.getProject(projectId) ?: return@launch
            val updated = target.copy(title = clean)
            repository.saveProject(updated)
            if (_activeProject.value?.id == projectId) {
                _activeProject.value = updated
            }
        }
    }

    fun duplicateProject(project: ProjectState) {
        viewModelScope.launch {
            val copy = project.copy(
                id = UUID.randomUUID().toString(),
                title = "${project.title} Copy",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            )
            repository.saveProject(copy)
            _statusMessage.value = "Duplicated \"${project.title}\""
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val projectToDelete = projects.value.firstOrNull { it.id == projectId }
                ?: repository.getProject(projectId)
            repository.deleteProject(projectId)
            withContext(Dispatchers.IO) {
                File(appContext.filesDir, "seg_masks/$projectId").deleteRecursively()
                // Thumbnail paths are generated by this app. Delete only files contained
                // inside the app's private files directory to avoid arbitrary file deletion.
                projectToDelete?.thumbnailPath?.let { path ->
                    val thumbnail = File(path).canonicalFile
                    val privateFiles = appContext.filesDir.canonicalFile
                    val privateRoot = privateFiles.path + File.separator
                    if (thumbnail.path.startsWith(privateRoot)) {
                        thumbnail.delete()
                    }
                }
            }
            if (_activeProject.value?.id == projectId) {
                _activeProject.value = null
                renderSnapshotRef.set(RenderSnapshot())
            }
            _statusMessage.value = "Project deleted"
        }
    }

    fun saveActiveProjectNow() {
        val current = _activeProject.value ?: return
        viewModelScope.launch {
            repository.saveProject(current)
            _statusMessage.value = "Project saved locally"
        }
    }

    fun undo() {
        val current = _activeProject.value ?: return
        if (undoStack.isEmpty()) return
        redoStack.addLast(current)
        val previous = undoStack.removeLast()
        _activeProject.value = previous
        updateHistoryFlags()
        syncRenderSnapshot()
        persistIfAutoSave(previous)
    }

    fun redo() {
        val current = _activeProject.value ?: return
        if (redoStack.isEmpty()) return
        undoStack.addLast(current)
        val next = redoStack.removeLast()
        _activeProject.value = next
        updateHistoryFlags()
        syncRenderSnapshot()
        persistIfAutoSave(next)
    }

    private fun mutateProject(recordUndo: Boolean = true, transform: (ProjectState) -> ProjectState) {
        val current = _activeProject.value ?: return
        val next = transform(current).copy(updatedAt = System.currentTimeMillis())
        if (next == current) return
        if (recordUndo) {
            undoStack.addLast(current)
            if (undoStack.size > 30) undoStack.removeFirst()
            redoStack.clear()
            updateHistoryFlags()
        }
        _activeProject.value = next
        syncRenderSnapshot()
        persistIfAutoSave(next)
    }

    private fun persistIfAutoSave(project: ProjectState) {
        if (!preferences.value.autoSaveEnabled) return
        viewModelScope.launch { repository.saveProject(project) }
    }

    private fun setActiveProjectInternal(project: ProjectState, resetHistory: Boolean) {
        _activeProject.value = project
        _selectedLayerId.value = project.effectLayers.firstOrNull()?.id
        _selectedMaskId.value = project.masks.firstOrNull()?.id
        _selectedTrackId.value = project.tracks.firstOrNull()?.id
        _playheadMs.value = project.trimStartMs
        _compareOriginal.value = false
        if (resetHistory) {
            undoStack.clear()
            redoStack.clear()
            updateHistoryFlags()
        }
        syncRenderSnapshot()
    }

    private fun updateHistoryFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    private fun syncRenderSnapshot() {
        val project = _activeProject.value
        if (project == null) {
            renderSnapshotRef.set(RenderSnapshot())
            return
        }
        renderSnapshotRef.set(
            RenderSnapshot.fromProject(
                project = project,
                bypassAll = _compareOriginal.value,
                showMaskOverlayInPreview = _showMaskGuides.value,
            ),
        )
    }

    // --- Effects & Layers ---

    fun addEffectFromCatalog(definition: EffectDefinition, scope: MaskScope = MaskScope.GLOBAL) {
        val active = _activeProject.value
        if (active == null) {
            _statusMessage.value = "Import a video or try the demo clip first to apply ${definition.name}."
            return
        }
        val maskId = if (scope != MaskScope.GLOBAL) active.masks.firstOrNull()?.id else null
        val newLayer = EffectsCatalog.createLayer(definition, scope).copy(maskId = maskId)
        mutateProject { it.copy(effectLayers = it.effectLayers + newLayer) }
        _selectedLayerId.value = newLayer.id
        _statusMessage.value = "Added \"${definition.name}\" layer"
    }

    fun applyBuiltInPreset(presetId: String) {
        val preset = EffectsCatalog.builtInPresets.firstOrNull { it.id == presetId } ?: return
        val newLayers = preset.layers()
        mutateProject { it.copy(effectLayers = it.effectLayers + newLayers) }
        _selectedLayerId.value = newLayers.lastOrNull()?.id
        _statusMessage.value = "Applied preset \"${preset.name}\""
    }

    fun applyCustomPreset(preset: CustomPreset) {
        val cloned = preset.layers.map { it.copy(id = UUID.randomUUID().toString()) }
        mutateProject { it.copy(effectLayers = it.effectLayers + cloned) }
        _selectedLayerId.value = cloned.lastOrNull()?.id
        _statusMessage.value = "Applied saved preset \"${preset.name}\""
    }

    fun saveCurrentStackAsPreset(name: String) {
        val project = _activeProject.value ?: return
        if (project.effectLayers.isEmpty()) {
            _statusMessage.value = "Add at least one effect layer before saving a preset."
            return
        }
        val preset = CustomPreset(
            name = name.trim().ifBlank { "My Look" },
            description = "${project.effectLayers.size} stacked layers",
            layers = project.effectLayers,
        )
        viewModelScope.launch {
            repository.savePreset(preset)
            _statusMessage.value = "Saved preset \"${preset.name}\""
        }
    }

    fun selectLayer(layerId: String) {
        _selectedLayerId.value = layerId
    }

    fun toggleLayerEnabled(layerId: String) {
        mutateProject { project ->
            project.copy(
                effectLayers = project.effectLayers.map {
                    if (it.id == layerId) it.copy(enabled = !it.enabled) else it
                },
            )
        }
    }

    fun updateLayer(layerId: String, recordUndo: Boolean = false, transform: (EffectLayer) -> EffectLayer) {
        mutateProject(recordUndo = recordUndo) { project ->
            project.copy(
                effectLayers = project.effectLayers.map {
                    if (it.id == layerId) transform(it) else it
                },
            )
        }
    }

    fun moveLayer(layerId: String, delta: Int) {
        mutateProject { project ->
            val list = project.effectLayers.toMutableList()
            val idx = list.indexOfFirst { it.id == layerId }
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (idx < 0 || idx == target) return@mutateProject project
            val item = list.removeAt(idx)
            list.add(target, item)
            project.copy(effectLayers = list)
        }
    }

    fun duplicateLayer(layerId: String) {
        mutateProject { project ->
            val idx = project.effectLayers.indexOfFirst { it.id == layerId }
            if (idx < 0) return@mutateProject project
            val copy = project.effectLayers[idx].copy(
                id = UUID.randomUUID().toString(),
                displayName = "${project.effectLayers[idx].displayName} Copy",
            )
            val list = project.effectLayers.toMutableList()
            list.add(idx + 1, copy)
            _selectedLayerId.value = copy.id
            project.copy(effectLayers = list)
        }
    }

    fun removeLayer(layerId: String) {
        mutateProject { project ->
            val remaining = project.effectLayers.filterNot { it.id == layerId }
            if (_selectedLayerId.value == layerId) {
                _selectedLayerId.value = remaining.firstOrNull()?.id
            }
            project.copy(effectLayers = remaining)
        }
    }

    // --- Basic Editor Adjustments & Transform ---

    fun updateAdjustments(transform: (BaseAdjustments) -> BaseAdjustments) {
        mutateProject(recordUndo = false) { it.copy(adjustments = transform(it.adjustments)) }
    }

    fun updateTransform(
        trimStartMs: Long? = null,
        trimEndMs: Long? = null,
        playbackSpeed: Float? = null,
        volume: Float? = null,
        muted: Boolean? = null,
        rotationDeg: Int? = null,
        flipHorizontal: Boolean? = null,
        flipVertical: Boolean? = null,
        cropZoom: Float? = null,
    ) {
        mutateProject(recordUndo = true) { p ->
            p.copy(
                trimStartMs = trimStartMs ?: p.trimStartMs,
                trimEndMs = trimEndMs ?: p.trimEndMs,
                playbackSpeed = playbackSpeed ?: p.playbackSpeed,
                volume = volume ?: p.volume,
                muted = muted ?: p.muted,
                rotationDeg = rotationDeg ?: p.rotationDeg,
                flipHorizontal = flipHorizontal ?: p.flipHorizontal,
                flipVertical = flipVertical ?: p.flipVertical,
                cropZoom = cropZoom ?: p.cropZoom,
            )
        }
    }

    // --- Masking Studio ---

    fun addMask(shape: MaskShape = MaskShape.ELLIPSE) {
        val count = (_activeProject.value?.masks?.size ?: 0) + 1
        val mask = MaskDefinition(name = "Mask $count (${shape.label})", shape = shape)
        mutateProject { it.copy(masks = it.masks + mask) }
        _selectedMaskId.value = mask.id
    }

    fun selectMask(maskId: String) {
        _selectedMaskId.value = maskId
    }

    fun updateSelectedMask(recordUndo: Boolean = false, transform: (MaskDefinition) -> MaskDefinition) {
        val maskId = _selectedMaskId.value ?: _activeProject.value?.masks?.firstOrNull()?.id ?: return
        mutateProject(recordUndo = recordUndo) { project ->
            project.copy(
                masks = project.masks.map { if (it.id == maskId) transform(it) else it },
            )
        }
    }

    fun upsertMaskKeyframeAtPlayhead(
        centerX: Float? = null,
        centerY: Float? = null,
        scaleX: Float? = null,
        scaleY: Float? = null,
        rotationDeg: Float? = null,
    ) {
        val timeUs = _playheadMs.value * 1000L
        updateSelectedMask(recordUndo = false) { mask ->
            val current = KeyframeMath.interpolateMask(mask, timeUs)
            val nextKf = MaskKeyframe(
                timeUs = timeUs,
                centerX = (centerX ?: current.centerX).coerceIn(0f, 1f),
                centerY = (centerY ?: current.centerY).coerceIn(0f, 1f),
                scaleX = (scaleX ?: current.scaleX).coerceIn(0.08f, 1.4f),
                scaleY = (scaleY ?: current.scaleY).coerceIn(0.08f, 1.4f),
                rotationDeg = rotationDeg ?: current.rotationDeg,
                cornerRadius = current.cornerRadius,
            )
            mask.copy(keyframes = KeyframeMath.upsertMaskKeyframe(mask.keyframes, nextKf))
        }
    }

    fun attachMaskToSelectedLayer(maskId: String, scope: MaskScope = MaskScope.INSIDE) {
        val layerId = _selectedLayerId.value ?: _activeProject.value?.effectLayers?.firstOrNull()?.id ?: return
        updateLayer(layerId, recordUndo = true) { it.copy(maskId = maskId, maskScope = scope) }
        _statusMessage.value = "Mask attached to active layer"
    }

    // --- Motion Tracking ---

    fun selectOrCreateTrack(mode: TrackingMode = TrackingMode.OBJECT) {
        val project = _activeProject.value ?: return
        val existing = project.tracks.firstOrNull { it.id == _selectedTrackId.value }
        if (existing != null) {
            mutateProject { p ->
                p.copy(tracks = p.tracks.map { if (it.id == existing.id) it.copy(mode = mode) else it })
            }
            return
        }
        val track = TrackingTrack(
            label = "Track ${project.tracks.size + 1}",
            mode = mode,
            attachedMaskId = _selectedMaskId.value,
            attachedLayerId = _selectedLayerId.value,
            keyframes = listOf(TrackKeyframe(timeUs = _playheadMs.value * 1000L, x = 0.5f, y = 0.5f, confidence = 1f, isManual = true)),
        )
        mutateProject { it.copy(tracks = it.tracks + track) }
        _selectedTrackId.value = track.id
    }

    fun updateTrackTargetPoint(x: Float, y: Float) {
        val project = _activeProject.value ?: return
        val timeUs = _playheadMs.value * 1000L
        val trackId = _selectedTrackId.value ?: project.tracks.firstOrNull()?.id ?: run {
            selectOrCreateTrack()
            _selectedTrackId.value
        } ?: return

        mutateProject(recordUndo = false) { p ->
            p.copy(
                tracks = p.tracks.map { tr ->
                    if (tr.id == trackId) {
                        val kf = TrackKeyframe(timeUs = timeUs, x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f), confidence = 1f, isManual = true)
                        tr.copy(keyframes = KeyframeMath.upsertTrackKeyframe(tr.keyframes, kf))
                    } else tr
                },
            )
        }
    }

    fun toggleTrackFollow(followX: Boolean? = null, followY: Boolean? = null, visible: Boolean? = null) {
        val trackId = _selectedTrackId.value ?: return
        mutateProject(recordUndo = false) { p ->
            p.copy(
                tracks = p.tracks.map { tr ->
                    if (tr.id == trackId) {
                        tr.copy(
                            followX = followX ?: tr.followX,
                            followY = followY ?: tr.followY,
                            visible = visible ?: tr.visible,
                        )
                    } else tr
                },
            )
        }
    }

    fun startMotionTracking() {
        val project = _activeProject.value ?: return
        if (project.videoUri.isBlank()) {
            _statusMessage.value = "Load a video first to run motion tracking."
            return
        }
        val trackId = _selectedTrackId.value ?: run {
            selectOrCreateTrack()
            _selectedTrackId.value
        } ?: return
        val currentTrack = project.tracks.firstOrNull { it.id == trackId }
        val startPt = currentTrack?.let { KeyframeMath.interpolateTrack(it, _playheadMs.value * 1000L) } ?: Point2D(0.5f, 0.5f)

        trackingJob?.cancel()
        _trackingState.value = TrackingJobUiState(isTracking = true, progress = 0f, statusText = "Analyzing frames...")

        trackingJob = viewModelScope.launch {
            runCatching {
                val results = trackerEngine.trackSubject(
                    context = appContext,
                    videoUri = project.videoUri,
                    startTimeMs = _playheadMs.value.coerceIn(0L, project.durationMs),
                    endTimeMs = project.durationMs.coerceAtLeast(1000L),
                    initialX = startPt.x,
                    initialY = startPt.y,
                    templateRadiusUv = currentTrack?.templateRadius ?: 0.08f,
                    sampleFps = 8,
                    onProgress = { prog ->
                        _trackingState.value = TrackingJobUiState(
                            isTracking = true,
                            progress = prog.fraction,
                            statusText = "Frame ${prog.currentFrame}/${prog.totalFrames} • ${(prog.latestKeyframe.confidence * 100).toInt()}% conf",
                        )
                    },
                )
                mutateProject(recordUndo = true) { p ->
                    p.copy(
                        tracks = p.tracks.map { tr ->
                            if (tr.id == trackId) tr.copy(keyframes = results) else tr
                        },
                    )
                }
                _trackingState.value = TrackingJobUiState(
                    isTracking = false,
                    progress = 1f,
                    statusText = "Tracked ${results.size} keyframes",
                )
                _statusMessage.value = "Motion tracking completed (${results.size} keyframes)"
            }.onFailure { err ->
                _trackingState.value = TrackingJobUiState(
                    isTracking = false,
                    progress = 0f,
                    error = err.localizedMessage ?: "Tracking cancelled",
                )
            }
        }
    }

    fun stopMotionTracking() {
        trackingJob?.cancel()
        _trackingState.value = TrackingJobUiState(isTracking = false, statusText = "Tracking paused")
    }

    fun clearActiveTrack() {
        val trackId = _selectedTrackId.value ?: return
        mutateProject { p ->
            p.copy(
                tracks = p.tracks.map { tr ->
                    if (tr.id == trackId) tr.copy(keyframes = emptyList()) else tr
                },
            )
        }
        _trackingState.value = TrackingJobUiState()
    }

    fun attachTrackToActiveLayerAndMask() {
        val trackId = _selectedTrackId.value ?: return
        val maskId = _selectedMaskId.value ?: _activeProject.value?.masks?.firstOrNull()?.id
        val layerId = _selectedLayerId.value ?: _activeProject.value?.effectLayers?.firstOrNull()?.id
        mutateProject { p ->
            p.copy(
                tracks = p.tracks.map { tr ->
                    if (tr.id == trackId) tr.copy(attachedMaskId = maskId, attachedLayerId = layerId) else tr
                },
                effectLayers = p.effectLayers.map { layer ->
                    if (layer.id == layerId) layer.copy(trackingTrackId = trackId, maskId = maskId, maskScope = MaskScope.INSIDE) else layer
                },
            )
        }
        _statusMessage.value = "Tracking data linked to mask & layer"
    }

    // --- Offline AI Vision (ML Kit Face Detection & Selfie Segmentation) ---

    fun runOfflineFaceDetection() {
        val project = _activeProject.value ?: return
        if (project.videoUri.isBlank()) {
            _statusMessage.value = "Load a video first to detect faces offline."
            return
        }
        faceAiJob?.cancel()
        _faceAiState.value = OfflineAiJobState(isRunning = true, progress = 0f, statusText = "Loading offline ML Kit Face model...")

        faceAiJob = viewModelScope.launch {
            runCatching {
                val faces = container.faceDetectorEngine.detectFacesInVideo(
                    context = appContext,
                    videoUri = project.videoUri,
                    durationMs = project.durationMs,
                    sampleFps = 6,
                    onProgress = { prog ->
                        _faceAiState.value = OfflineAiJobState(
                            isRunning = true,
                            progress = prog.fraction,
                            statusText = prog.statusText,
                        )
                    },
                )
                mutateProject(recordUndo = true) { p ->
                    val autoTrack = if (faces.isNotEmpty()) {
                        val kfs = faces.map { f ->
                            TrackKeyframe(timeUs = f.timeUs, x = f.centerX, y = f.centerY, confidence = 0.95f)
                        }
                        val faceTrack = TrackingTrack(
                            label = "AI Face Track",
                            mode = TrackingMode.FACE,
                            attachedMaskId = _selectedMaskId.value,
                            attachedLayerId = _selectedLayerId.value,
                            keyframes = kfs,
                        )
                        _selectedTrackId.value = faceTrack.id
                        p.tracks.filterNot { it.mode == TrackingMode.FACE } + faceTrack
                    } else p.tracks
                    p.copy(faceFrames = faces, tracks = autoTrack)
                }
                _faceAiState.value = OfflineAiJobState(
                    isRunning = false,
                    progress = 1f,
                    statusText = if (faces.isEmpty()) "No faces found in sampled frames" else "Detected faces across ${faces.size} frames",
                )
                _statusMessage.value = if (faces.isEmpty()) {
                    "No human faces detected — try a clip with a clear face."
                } else {
                    "Offline Face AI ready (${faces.size} landmark frames)"
                }
            }.onFailure { err ->
                _faceAiState.value = OfflineAiJobState(
                    isRunning = false,
                    error = err.localizedMessage ?: "Face detection stopped",
                )
            }
        }
    }

    fun stopOfflineFaceDetection() {
        faceAiJob?.cancel()
        _faceAiState.value = OfflineAiJobState(isRunning = false, statusText = "Face scan paused")
    }

    fun runOfflineBackgroundSegmentation() {
        val project = _activeProject.value ?: return
        if (project.videoUri.isBlank()) {
            _statusMessage.value = "Load a video first to remove the background."
            return
        }
        segAiJob?.cancel()
        _segAiState.value = OfflineAiJobState(isRunning = true, progress = 0f, statusText = "Loading offline ML Kit Segmenter...")

        segAiJob = viewModelScope.launch {
            runCatching {
                val entries = container.segmentationEngine.segmentVideoBackground(
                    context = appContext,
                    projectId = project.id,
                    videoUri = project.videoUri,
                    durationMs = project.durationMs,
                    sampleFps = 6,
                    onProgress = { prog ->
                        _segAiState.value = OfflineAiJobState(
                            isRunning = true,
                            progress = prog.fraction,
                            statusText = prog.statusText,
                        )
                    },
                )
                mutateProject(recordUndo = true) { p ->
                    p.copy(
                        background = p.background.copy(
                            method = com.example.core.BackgroundMethod.AI_SEGMENTATION,
                            segMasks = entries,
                        ),
                    )
                }
                _segAiState.value = OfflineAiJobState(
                    isRunning = false,
                    progress = 1f,
                    statusText = "Segmented ${entries.size} frames offline",
                )
                _statusMessage.value = "Offline AI background cutout ready (${entries.size} masks)"
            }.onFailure { err ->
                _segAiState.value = OfflineAiJobState(
                    isRunning = false,
                    error = err.localizedMessage ?: "Segmentation cancelled",
                )
            }
        }
    }

    fun stopOfflineBackgroundSegmentation() {
        segAiJob?.cancel()
        _segAiState.value = OfflineAiJobState(isRunning = false, statusText = "Segmentation stopped")
    }

    // --- Offline AI Vision (ML Kit Face Detection & Selfie Segmentation) ---

    fun runOfflineFaceDetection() {
        val project = _activeProject.value ?: return
        if (project.videoUri.isBlank()) {
            _statusMessage.value = "Load a video first to detect faces offline."
            return
        }
        faceAiJob?.cancel()
        _faceAiState.value = OfflineAiJobState(isRunning = true, progress = 0f, statusText = "Loading offline ML Kit Face model...")

        faceAiJob = viewModelScope.launch {
            runCatching {
                val faces = container.faceDetectorEngine.detectFacesInVideo(
                    context = appContext,
                    videoUri = project.videoUri,
                    durationMs = project.durationMs,
                    sampleFps = 6,
                    onProgress = { prog ->
                        _faceAiState.value = OfflineAiJobState(
                            isRunning = true,
                            progress = prog.fraction,
                            statusText = prog.statusText,
                        )
                    },
                )
                mutateProject(recordUndo = true) { p ->
                    val autoTrack = if (faces.isNotEmpty()) {
                        val kfs = faces.map { f ->
                            TrackKeyframe(timeUs = f.timeUs, x = f.centerX, y = f.centerY, confidence = 0.95f)
                        }
                        val faceTrack = TrackingTrack(
                            label = "AI Face Track",
                            mode = TrackingMode.FACE,
                            attachedMaskId = _selectedMaskId.value,
                            attachedLayerId = _selectedLayerId.value,
                            keyframes = kfs,
                        )
                        _selectedTrackId.value = faceTrack.id
                        p.tracks.filterNot { it.mode == TrackingMode.FACE } + faceTrack
                    } else p.tracks
                    p.copy(faceFrames = faces, tracks = autoTrack)
                }
                _faceAiState.value = OfflineAiJobState(
                    isRunning = false,
                    progress = 1f,
                    statusText = if (faces.isEmpty()) "No faces found in sampled frames" else "Detected faces across ${faces.size} frames",
                )
                _statusMessage.value = if (faces.isEmpty()) {
                    "No human faces detected — try a clip with a clear face."
                } else {
                    "Offline Face AI ready (${faces.size} landmark frames)"
                }
            }.onFailure { err ->
                _faceAiState.value = OfflineAiJobState(
                    isRunning = false,
                    error = err.localizedMessage ?: "Face detection stopped",
                )
            }
        }
    }

    fun stopOfflineFaceDetection() {
        faceAiJob?.cancel()
        _faceAiState.value = OfflineAiJobState(isRunning = false, statusText = "Face scan paused")
    }

    fun runOfflineBackgroundSegmentation() {
        val project = _activeProject.value ?: return
        if (project.videoUri.isBlank()) {
            _statusMessage.value = "Load a video first to remove the background."
            return
        }
        segAiJob?.cancel()
        _segAiState.value = OfflineAiJobState(isRunning = true, progress = 0f, statusText = "Loading offline ML Kit Segmenter...")

        segAiJob = viewModelScope.launch {
            runCatching {
                val entries = container.segmentationEngine.segmentVideoBackground(
                    context = appContext,
                    projectId = project.id,
                    videoUri = project.videoUri,
                    durationMs = project.durationMs,
                    sampleFps = 6,
                    onProgress = { prog ->
                        _segAiState.value = OfflineAiJobState(
                            isRunning = true,
                            progress = prog.fraction,
                            statusText = prog.statusText,
                        )
                    },
                )
                mutateProject(recordUndo = true) { p ->
                    p.copy(
                        background = p.background.copy(
                            method = com.example.core.BackgroundMethod.AI_SEGMENTATION,
                            segMasks = entries,
                        ),
                    )
                }
                _segAiState.value = OfflineAiJobState(
                    isRunning = false,
                    progress = 1f,
                    statusText = "Segmented ${entries.size} frames offline",
                )
                _statusMessage.value = "Offline AI background cutout ready (${entries.size} masks)"
            }.onFailure { err ->
                _segAiState.value = OfflineAiJobState(
                    isRunning = false,
                    error = err.localizedMessage ?: "Segmentation cancelled",
                )
            }
        }
    }

    fun stopOfflineBackgroundSegmentation() {
        segAiJob?.cancel()
        _segAiState.value = OfflineAiJobState(isRunning = false, statusText = "Segmentation stopped")
    }

    // --- Background Removal ---

    fun updateBackground(transform: (BackgroundConfig) -> BackgroundConfig) {
        mutateProject(recordUndo = false) { p -> p.copy(background = transform(p.background)) }
    }

    // --- AI Assistant ---

    fun sendAssistantPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        val userMsg = AssistantMessage(isUser = true, text = clean)
        val reply = assistantEngine.interpret(clean)
        _assistantMessages.update { it + userMsg + reply }
    }

    fun applyAssistantRecipe(messageId: Long, recipe: EditRecipe) {
        if (_activeProject.value == null) {
            _statusMessage.value = "Import a video or try the demo clip first to apply this recipe."
            return
        }
        mutateProject(recordUndo = true) { project ->
            val updatedMasks = if (recipe.maskToCreate != null) project.masks + recipe.maskToCreate else project.masks
            val updatedLayers = project.effectLayers + recipe.layersToAdd
            val updatedAdj = recipe.adjustmentDelta ?: project.adjustments
            val updatedBg = recipe.backgroundToSet ?: project.background
            project.copy(
                masks = updatedMasks,
                effectLayers = updatedLayers,
                adjustments = updatedAdj,
                background = updatedBg,
            )
        }
        recipe.maskToCreate?.let { _selectedMaskId.value = it.id }
        recipe.layersToAdd.lastOrNull()?.let { _selectedLayerId.value = it.id }
        _assistantMessages.update { msgs ->
            msgs.map { if (it.id == messageId) it.copy(recipeApplied = true) else it }
        }
        _statusMessage.value = "Applied: ${recipe.summary}"
    }

    // --- Export Studio ---

    fun updateExportSettings(transform: (ExportSettings) -> ExportSettings) {
        mutateProject(recordUndo = false) { p -> p.copy(exportSettings = transform(p.exportSettings)) }
    }

    fun startExport() {
        val project = _activeProject.value ?: return
        exportManager.startExport(
            scope = viewModelScope,
            project = project,
            settings = project.exportSettings,
            onState = { state -> _exportState.value = state },
        )
    }

    fun cancelExport() {
        exportManager.cancelExport()
        _exportState.value = ExportJobState.Cancelled
    }

    fun resetExportState() {
        _exportState.value = ExportJobState.Idle
    }

    // --- Settings & Storage ---

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        viewModelScope.launch { settingsStore.update(transform) }
    }

    fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = folderSize(appContext.cacheDir) +
                folderSize(File(appContext.filesDir, "thumbnails")) +
                folderSize(File(appContext.filesDir, "exports"))
            _cacheSizeMb.value = bytes.toFloat() / (1024f * 1024f)
        }
    }

    fun clearCache() {
        viewModelScope.launch(Dispatchers.IO) {
            appContext.cacheDir.deleteRecursively()
            File(appContext.filesDir, "exports").deleteRecursively()
            refreshStorageStats()
            _statusMessage.value = "Cleared temporary cache & old exports"
        }
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private data class VideoMeta(
        val width: Int,
        val height: Int,
        val durationMs: Long,
        val thumbnailPath: String?,
    )

    private fun extractMetadataAndThumbnail(uri: Uri): VideoMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            if (uri.scheme == "file") {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(appContext, uri)
            }
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 6000L
            val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            val thumbPath = frame?.let { bmp ->
                val dir = File(appContext.filesDir, "thumbnails").apply { mkdirs() }
                val file = File(dir, "thumb_${System.currentTimeMillis()}.jpg")
                val scaled = Bitmap.createScaledBitmap(bmp, 480, (480f * bmp.height / bmp.width.coerceAtLeast(1)).toInt().coerceAtLeast(200), true)
                FileOutputStream(file).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                if (scaled !== bmp) scaled.recycle()
                bmp.recycle()
                file.absolutePath
            }
            VideoMeta(w, h, dur, thumbPath)
        } catch (_: Exception) {
            VideoMeta(1280, 720, 6000L, null)
        } finally {
            runCatching { retriever.release() }
        }
    }

    override fun onCleared() {
        super.onCleared()
        trackingJob?.cancel()
        faceAiJob?.cancel()
        segAiJob?.cancel()
        exportManager.cancelExport()
    }
}
