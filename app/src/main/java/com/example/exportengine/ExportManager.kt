package com.example.exportengine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.effect.FrameDropEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.core.ExportSettings
import com.example.core.ProjectState
import com.example.core.RenderSnapshot
import com.example.mediaengine.AnimationRendererGlEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicReference

sealed class ExportJobState {
    data object Idle : ExportJobState()
    data class Exporting(
        val progressPercent: Int,
        val statusText: String,
        val etaSeconds: Int?,
    ) : ExportJobState()
    data class Completed(
        val outputFile: File,
        val shareUri: Uri,
        val galleryUri: Uri?,
        val fileSizeMb: Float,
    ) : ExportJobState()
    data class Failed(val message: String) : ExportJobState()
    data object Cancelled : ExportJobState()
}

/**
 * Exports MP4 videos using Media3 Transformer wired with the exact same AnimationRendererGlEffect
 * snapshot used in ExoPlayer preview, guaranteeing 1:1 preview-to-export rendering parity.
 */
@OptIn(UnstableApi::class)
class ExportManager(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private var pollingJob: Job? = null

    fun startExport(
        scope: CoroutineScope,
        project: ProjectState,
        settings: ExportSettings,
        onState: (ExportJobState) -> Unit,
    ) {
        cancelExport()

        if (project.videoUri.isBlank()) {
            onState(ExportJobState.Failed("Please import or load a video clip before exporting."))
            return
        }

        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val sanitizedName = settings.fileName.trim()
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .ifBlank { "AnimationRenderer_Output" }
        val outputFile = File(exportDir, "${sanitizedName}_${System.currentTimeMillis()}.mp4")

        val frozenSnapshot = RenderSnapshot.fromProject(
            project = project,
            bypassAll = false,
            showMaskOverlayInPreview = false, // Guides NEVER baked into export
        )

        val videoEffects = mutableListOf<Effect>(
            AnimationRendererGlEffect(AtomicReference(frozenSnapshot)),
        )
        // FrameDropEffect caps the output frame rate at the selected FPS. It does not
        // invent frames when the source itself has a lower frame rate.
        videoEffects.add(FrameDropEffect.createDefaultFrameDropEffect(settings.fps.fps.toFloat()))
        settings.resolution.shortSidePx?.let { shortSide ->
            videoEffects.add(Presentation.createForHeight(shortSide))
        }

        val clippingConfig = if (project.trimEndMs > project.trimStartMs && project.durationMs > 0L) {
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(project.trimStartMs.coerceAtLeast(0L))
                .setEndPositionMs(project.trimEndMs.coerceAtMost(project.durationMs))
                .build()
        } else {
            MediaItem.ClippingConfiguration.UNSET
        }

        val mediaItem = MediaItem.Builder()
            .setUri(project.videoUri)
            .setClippingConfiguration(clippingConfig)
            .build()

        val editedMediaItem = EditedMediaItem.Builder(mediaItem)
            .setRemoveAudio(!settings.preserveAudio || project.muted)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val startTimeMs = System.currentTimeMillis()
        onState(ExportJobState.Exporting(2, "Initializing GPU shader pipeline...", null))

        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(settings.quality.bitrateMbps * 1_000_000)
                    .build(),
            )
            .build()

        val transformer = Transformer.Builder(context)
            .setEncoderFactory(encoderFactory)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    pollingJob?.cancel()
                    scope.launch {
                        val galleryUri = saveToGalleryMediaStore(outputFile, "$sanitizedName.mp4")
                        val shareUri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            outputFile,
                        )
                        val sizeMb = outputFile.length().toFloat() / (1024f * 1024f)
                        onState(
                            ExportJobState.Completed(
                                outputFile = outputFile,
                                shareUri = shareUri,
                                galleryUri = galleryUri,
                                fileSizeMb = sizeMb,
                            ),
                        )
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    pollingJob?.cancel()
                    onState(
                        ExportJobState.Failed(
                            exportException.localizedMessage
                                ?: "Export failed on this codec/resolution. Try 720p or 1080p.",
                        ),
                    )
                }
            })
            .build()

        activeTransformer = transformer
        transformer.start(editedMediaItem, outputFile.absolutePath)

        val holder = ProgressHolder()
        pollingJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                delay(220L)
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val pct = holder.progress.coerceIn(0, 99)
                    val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000.0).coerceAtLeast(0.5)
                    val eta = if (pct > 3) {
                        ((elapsedSec / pct) * (100 - pct)).toInt().coerceAtLeast(1)
                    } else null
                    onState(
                        ExportJobState.Exporting(
                            progressPercent = pct,
                            statusText = "Rendering ${settings.resolution.label} • ${settings.fps.label}...",
                            etaSeconds = eta,
                        ),
                    )
                }
            }
        }
    }

    fun cancelExport() {
        pollingJob?.cancel()
        pollingJob = null
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
    }

    private suspend fun saveToGalleryMediaStore(source: File, displayName: String): Uri? =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext null
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/AnimationRenderer")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                resolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            }.getOrNull()
        }
}
