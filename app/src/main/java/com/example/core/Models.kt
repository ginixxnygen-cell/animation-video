package com.example.core

import com.squareup.moshi.JsonClass
import java.util.UUID

@JsonClass(generateAdapter = true)
data class Point2D(
    val x: Float = 0.5f,
    val y: Float = 0.5f,
)

enum class MaskShape(val label: String) {
    ELLIPSE("Ellipse"),
    RECTANGLE("Rectangle"),
    SPLIT("Split"),
    POLYGON("Polygon"),
    FREEHAND("Freehand"),
    BEZIER("Bezier"),
    BRUSH("Brush"),
}

@JsonClass(generateAdapter = true)
data class MaskKeyframe(
    val timeUs: Long = 0L,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val scaleX: Float = 0.32f,
    val scaleY: Float = 0.36f,
    val rotationDeg: Float = 0f,
    val cornerRadius: Float = 0.16f,
)

@JsonClass(generateAdapter = true)
data class MaskDefinition(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Primary Mask",
    val shape: MaskShape = MaskShape.ELLIPSE,
    val feather: Float = 0.18f,
    val opacity: Float = 1f,
    val expansion: Float = 0f,
    val edgeSoftness: Float = 0.25f,
    val intensity: Float = 1f,
    val inverted: Boolean = false,
    val visible: Boolean = true,
    val polygonPoints: List<Point2D> = emptyList(),
    val keyframes: List<MaskKeyframe> = listOf(MaskKeyframe()),
)

enum class TrackingMode(val label: String, val isAvailableNow: Boolean) {
    POINT("Point Track", true),
    OBJECT("Object Track", true),
    MASK("Mask Track", true),
    MANUAL("Manual Keyframes", true),
    FACE("Face Landmarks (AI)", true),
}

@JsonClass(generateAdapter = true)
data class TrackKeyframe(
    val timeUs: Long,
    val x: Float,
    val y: Float,
    val confidence: Float = 1f,
    val isManual: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class TrackingTrack(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Subject Track",
    val mode: TrackingMode = TrackingMode.OBJECT,
    val attachedLayerId: String? = null,
    val attachedMaskId: String? = null,
    val visible: Boolean = true,
    val followX: Boolean = true,
    val followY: Boolean = true,
    val templateRadius: Float = 0.08f,
    val keyframes: List<TrackKeyframe> = emptyList(),
)

enum class EffectCategory(val label: String) {
    FUNNY_FACE("Funny Face"),
    ANIME("Anime"),
    COMIC("Comic & Cartoon"),
    DISTORTION("Distortion"),
    COLOUR("Colour"),
    ARTISTIC("Artistic"),
}

enum class EngineSupportStatus(val badgeLabel: String) {
    GPU_REALTIME("Real-Time GPU"),
    FACE_MODEL_OPTIONAL("Offline Face AI"),
}

@JsonClass(generateAdapter = true)
data class FaceFrameKey(
    val timeUs: Long,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val faceWidth: Float = 0.3f,
    val faceHeight: Float = 0.38f,
    val leftEye: Point2D = Point2D(0.42f, 0.42f),
    val rightEye: Point2D = Point2D(0.58f, 0.42f),
    val nose: Point2D = Point2D(0.5f, 0.52f),
    val mouth: Point2D = Point2D(0.5f, 0.62f),
    val leftCheek: Point2D = Point2D(0.38f, 0.56f),
    val rightCheek: Point2D = Point2D(0.62f, 0.56f),
    val smilingProb: Float = 0f,
)

@JsonClass(generateAdapter = true)
data class SegmentationFrameEntry(
    val timeUs: Long,
    val maskPath: String,
)

@JsonClass(generateAdapter = true)
data class EffectLayer(
    val id: String = UUID.randomUUID().toString(),
    val effectId: String,
    val displayName: String,
    val category: EffectCategory,
    val enabled: Boolean = true,
    val intensity: Float = 0.75f,
    val blendOpacity: Float = 1f,
    val paramA: Float = 0.5f,
    val paramB: Float = 0.5f,
    val maskId: String? = null,
    val maskScope: MaskScope = MaskScope.INSIDE,
    val trackingTrackId: String? = null,
)

enum class MaskScope(val label: String) {
    GLOBAL("Global"),
    INSIDE("Inside Mask"),
    OUTSIDE("Outside Mask"),
}

@JsonClass(generateAdapter = true)
data class BaseAdjustments(
    val brightness: Float = 0f,     // -1..1
    val exposure: Float = 0f,       // -1..1
    val contrast: Float = 0f,       // -1..1
    val saturation: Float = 0f,     // -1..1
    val temperature: Float = 0f,    // -1..1
    val vignette: Float = 0f,       // 0..1
)

enum class BackgroundMethod(val label: String, val isAvailableNow: Boolean) {
    NONE("Original", true),
    CHROMA_KEY("Chroma Key", true),
    MANUAL_MASK("Manual Mask", true),
    AI_SEGMENTATION("Offline AI Cutout", true),
}

enum class BackgroundReplacementType(val label: String) {
    TRANSPARENT("Checkerboard"),
    SOLID("Solid Color"),
    GRADIENT("Gradient"),
    IMAGE("Image"),
    VIDEO("Video"),
}

@JsonClass(generateAdapter = true)
data class BackgroundConfig(
    val method: BackgroundMethod = BackgroundMethod.NONE,
    val keyColorHex: String = "#16B853",
    val tolerance: Float = 0.34f,
    val smoothness: Float = 0.14f,
    val spillSuppression: Float = 0.35f,
    val aiThreshold: Float = 0.48f,
    val aiFeather: Float = 0.18f,
    val replacementType: BackgroundReplacementType = BackgroundReplacementType.GRADIENT,
    val solidColorHex: String = "#1E1438",
    val gradientStartHex: String = "#120A2A",
    val gradientEndHex: String = "#6D28D9",
    val replacementMediaUri: String? = null,
    val segMasks: List<SegmentationFrameEntry> = emptyList(),
)

enum class ExportResolution(val label: String, val shortSidePx: Int?) {
    SOURCE("Source", null),
    RES_480P("480p", 480),
    RES_720P("720p", 720),
    RES_1080P("1080p", 1080),
    RES_1440P("1440p", 1440),
    RES_4K("4K", 2160),
}

enum class ExportFps(val label: String, val fps: Int) {
    FPS_24("24 FPS", 24),
    FPS_25("25 FPS", 25),
    FPS_30("30 FPS", 30),
    FPS_50("50 FPS", 50),
    FPS_60("60 FPS", 60),
}

enum class ExportQuality(val label: String, val bitrateMbps: Int) {
    COMPACT("Compact", 6),
    HIGH("High", 12),
    MASTER("Master", 22),
}

@JsonClass(generateAdapter = true)
data class ExportSettings(
    val resolution: ExportResolution = ExportResolution.RES_1080P,
    val aspectRatio: ExportAspectRatio = ExportAspectRatio.ORIGINAL,
    val imageFitMode: ImageFitMode = ImageFitMode.FIT,
    val fps: ExportFps = ExportFps.FPS_30,
    val quality: ExportQuality = ExportQuality.HIGH,
    val fileName: String = "AnimationRenderer_Output",
    val preserveAudio: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class ProjectState(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled Edit",
    val videoUri: String = "",
    val thumbnailPath: String? = null,
    val width: Int = 1280,
    val height: Int = 720,
    val sourceImageWidth: Int? = null,
    val sourceImageHeight: Int? = null,
    val durationMs: Long = 0L,
    val fps: Int = 30,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val rotationDeg: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropZoom: Float = 1f,
    val adjustments: BaseAdjustments = BaseAdjustments(),
    val effectLayers: List<EffectLayer> = emptyList(),
    val masks: List<MaskDefinition> = emptyList(),
    val tracks: List<TrackingTrack> = emptyList(),
    val faceFrames: List<FaceFrameKey> = emptyList(),
    val background: BackgroundConfig = BackgroundConfig(),
    val exportSettings: ExportSettings = ExportSettings(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Immutable thread-safe snapshot fed into both ExoPlayer preview and Transformer export.
 */
data class RenderSnapshot(
    val bypassAll: Boolean = false,
    val adjustments: BaseAdjustments = BaseAdjustments(),
    val effectLayers: List<EffectLayer> = emptyList(),
    val masks: List<MaskDefinition> = emptyList(),
    val tracks: List<TrackingTrack> = emptyList(),
    val faceFrames: List<FaceFrameKey> = emptyList(),
    val background: BackgroundConfig = BackgroundConfig(),
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropZoom: Float = 1f,
    val showMaskOverlayInPreview: Boolean = false,
) {
    companion object {
        fun fromProject(
            project: ProjectState,
            bypassAll: Boolean = false,
            showMaskOverlayInPreview: Boolean = false,
        ): RenderSnapshot = RenderSnapshot(
            bypassAll = bypassAll,
            adjustments = project.adjustments,
            effectLayers = project.effectLayers.toList(),
            masks = project.masks.toList(),
            tracks = project.tracks.toList(),
            faceFrames = project.faceFrames.toList(),
            background = project.background,
            flipHorizontal = project.flipHorizontal,
            flipVertical = project.flipVertical,
            cropZoom = project.cropZoom,
            showMaskOverlayInPreview = showMaskOverlayInPreview,
        )
    }
}

@JsonClass(generateAdapter = true)
data class CustomPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "Custom layer stack",
    val layers: List<EffectLayer>,
    val createdAt: Long = System.currentTimeMillis(),
)

enum class PreviewQuality(val label: String) {
    DRAFT("Draft (Fast)"),
    BALANCED("Balanced"),
    FULL("Full Resolution"),
}

data class AppPreferences(
    val previewQuality: PreviewQuality = PreviewQuality.BALANCED,
    val defaultExportResolution: ExportResolution = ExportResolution.RES_1080P,
    val defaultExportFps: ExportFps = ExportFps.FPS_30,
    val defaultExportQuality: ExportQuality = ExportQuality.HIGH,
    val hardwareAcceleration: Boolean = true,
    val autoSaveEnabled: Boolean = true,
    val showMaskGuides: Boolean = true,
)

fun formatTimecode(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (safe % 1000L) / 100L
    return String.format("%02d:%02d.%d", minutes, seconds, tenths)
}

fun formatDurationShort(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format("%02d:%02d", minutes, seconds)
}
