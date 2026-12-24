package com.example.offlineai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.core.SegmentationFrameEntry
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext

/**
 * 100% offline bundled ML Kit Selfie/Subject Segmentation engine.
 * Extracts per-frame foreground alpha mask PNGs saved locally inside filesDir/seg_masks/<projectId>/
 * so both ExoPlayer live preview and Media3 Transformer export sample the exact same AI cutout mask.
 */
class OfflineSegmentationEngine {

    private val options = SelfieSegmenterOptions.Builder()
        .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
        .enableRawSizeMask()
        .build()

    suspend fun segmentVideoBackground(
        context: Context,
        projectId: String,
        videoUri: String,
        durationMs: Long,
        sampleFps: Int = 6,
        onProgress: (OfflineAiProgress) -> Unit,
    ): List<SegmentationFrameEntry> = withContext(Dispatchers.Default) {
        val segmenter = Segmentation.getClient(options)
        val retriever = MediaMetadataRetriever()
        val maskDir = File(context.filesDir, "seg_masks/$projectId").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val entries = mutableListOf<SegmentationFrameEntry>()

        try {
            if (videoUri.startsWith("content://") || videoUri.startsWith("file://")) {
                retriever.setDataSource(context, Uri.parse(videoUri))
            } else {
                retriever.setDataSource(videoUri)
            }

            val actualDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: durationMs.coerceAtLeast(1000L)
            val stepMs = (1000L / sampleFps.coerceIn(2, 10)).coerceAtLeast(90L)
            val timesMs = mutableListOf<Long>()
            var t = 0L
            while (t <= actualDuration) {
                timesMs.add(t)
                t += stepMs
            }
            if (timesMs.isEmpty()) timesMs.add(0L)

            timesMs.forEachIndexed { idx, timeMs ->
                coroutineContext.ensureActive()
                val timeUs = timeMs * 1000L
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                if (raw != null) {
                    val maxDim = 320f
                    val scale = (maxDim / maxOf(raw.width, raw.height).coerceAtLeast(1)).coerceAtMost(1f)
                    val bmp = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * scale).toInt().coerceAtLeast(1),
                            (raw.height * scale).toInt().coerceAtLeast(1),
                            true,
                        )
                    } else raw

                    val image = InputImage.fromBitmap(bmp, 0)
                    val mask = segmenter.process(image).awaitResult()
                    val mw = mask.width
                    val mh = mask.height
                    val buffer = mask.buffer
                    buffer.rewind()

                    val pixels = IntArray(mw * mh)
                    for (i in pixels.indices) {
                        val conf = buffer.float.coerceIn(0f, 1f)
                        val v = (conf * 255f).toInt().coerceIn(0, 255)
                        pixels[i] = Color.argb(255, v, v, v)
                    }
                    val maskBmp = Bitmap.createBitmap(pixels, mw, mh, Bitmap.Config.ARGB_8888)
                    val outFile = File(maskDir, "seg_${idx.toString().padStart(4, '0')}.png")
                    FileOutputStream(outFile).use { out ->
                        maskBmp.compress(Bitmap.CompressFormat.PNG, 90, out)
                    }
                    maskBmp.recycle()

                    if (bmp !== raw) bmp.recycle()
                    raw.recycle()

                    entries.add(SegmentationFrameEntry(timeUs = timeUs, maskPath = outFile.absolutePath))
                }

                onProgress(
                    OfflineAiProgress(
                        fraction = (idx + 1).toFloat() / timesMs.size,
                        currentFrame = idx + 1,
                        totalFrames = timesMs.size,
                        statusText = "Offline AI Cutout • ${idx + 1}/${timesMs.size}",
                    ),
                )
            }
        } finally {
            runCatching { retriever.release() }
            runCatching { segmenter.close() }
        }

        entries
    }
}
