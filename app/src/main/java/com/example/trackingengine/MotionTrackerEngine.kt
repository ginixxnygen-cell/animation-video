package com.example.trackingengine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.core.TrackKeyframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class TrackingProgress(
    val fraction: Float,
    val currentFrame: Int,
    val totalFrames: Int,
    val latestKeyframe: TrackKeyframe,
)

/**
 * On-device luminance SAD template-matching motion tracker.
 * Runs fully offline on downscaled analysis frames extracted from MediaMetadataRetriever.
 */
class MotionTrackerEngine {

    suspend fun trackSubject(
        context: Context,
        videoUri: String,
        startTimeMs: Long,
        endTimeMs: Long,
        initialX: Float,
        initialY: Float,
        templateRadiusUv: Float = 0.08f,
        sampleFps: Int = 8,
        onProgress: (TrackingProgress) -> Unit,
    ): List<TrackKeyframe> = withContext(Dispatchers.Default) {
        val retriever = MediaMetadataRetriever()
        val keyframes = mutableListOf<TrackKeyframe>()

        try {
            if (videoUri.startsWith("content://") || videoUri.startsWith("file://")) {
                retriever.setDataSource(context, Uri.parse(videoUri))
            } else {
                retriever.setDataSource(videoUri)
            }

            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: endTimeMs
            val safeStart = startTimeMs.coerceIn(0L, durationMs)
            val safeEnd = endTimeMs.coerceIn(safeStart + 100L, durationMs.coerceAtLeast(safeStart + 100L))
            val stepMs = (1000L / sampleFps.coerceIn(3, 15)).coerceAtLeast(66L)

            val timesMs = mutableListOf<Long>()
            var t = safeStart
            while (t <= safeEnd) {
                timesMs.add(t)
                t += stepMs
            }
            if (timesMs.lastOrNull() != safeEnd) timesMs.add(safeEnd)

            val analysisW = 160
            val analysisH = 90
            val templateHalfW = (analysisW * templateRadiusUv).toInt().coerceIn(5, 16)
            val templateHalfH = (analysisH * templateRadiusUv).toInt().coerceIn(4, 12)
            val searchRadius = 18

            var currentX = (initialX * analysisW).toInt().coerceIn(templateHalfW, analysisW - templateHalfW - 1)
            var currentY = (initialY * analysisH).toInt().coerceIn(templateHalfH, analysisH - templateHalfH - 1)
            var template: FloatArray? = null
            val tw = templateHalfW * 2 + 1
            val th = templateHalfH * 2 + 1

            timesMs.forEachIndexed { index, timeMs ->
                coroutineContext.ensureActive()
                val timeUs = timeMs * 1000L
                val rawBitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                if (rawBitmap != null) {
                    val scaled = Bitmap.createScaledBitmap(rawBitmap, analysisW, analysisH, true)
                    val luma = extractLuma(scaled)
                    if (scaled !== rawBitmap) scaled.recycle()
                    rawBitmap.recycle()

                    if (template == null) {
                        template = cropPatch(luma, analysisW, analysisH, currentX, currentY, templateHalfW, templateHalfH)
                        val kf = TrackKeyframe(
                            timeUs = timeUs,
                            x = currentX.toFloat() / analysisW,
                            y = currentY.toFloat() / analysisH,
                            confidence = 1f,
                        )
                        keyframes.add(kf)
                        onProgress(TrackingProgress((index + 1).toFloat() / timesMs.size, index + 1, timesMs.size, kf))
                    } else {
                        val match = searchBestMatch(
                            luma = luma,
                            w = analysisW,
                            h = analysisH,
                            template = template,
                            halfW = templateHalfW,
                            halfH = templateHalfH,
                            centerX = currentX,
                            centerY = currentY,
                            searchRadius = searchRadius,
                        )
                        currentX = match.bestX
                        currentY = match.bestY
                        // Gentle adaptive template update when confidence is high
                        if (match.confidence > 0.65f) {
                            val newPatch = cropPatch(luma, analysisW, analysisH, currentX, currentY, templateHalfW, templateHalfH)
                            for (i in 0 until tw * th) {
                                template[i] = template[i] * 0.85f + newPatch[i] * 0.15f
                            }
                        }
                        val kf = TrackKeyframe(
                            timeUs = timeUs,
                            x = (currentX.toFloat() / analysisW).coerceIn(0f, 1f),
                            y = (currentY.toFloat() / analysisH).coerceIn(0f, 1f),
                            confidence = match.confidence,
                        )
                        keyframes.add(kf)
                        onProgress(TrackingProgress((index + 1).toFloat() / timesMs.size, index + 1, timesMs.size, kf))
                    }
                }
            }
        } finally {
            runCatching { retriever.release() }
        }

        smoothKeyframes(keyframes)
    }

    private fun extractLuma(bitmap: Bitmap): FloatArray {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = FloatArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            out[i] = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        }
        return out
    }

    private fun cropPatch(
        luma: FloatArray,
        w: Int,
        h: Int,
        cx: Int,
        cy: Int,
        halfW: Int,
        halfH: Int,
    ): FloatArray {
        val tw = halfW * 2 + 1
        val th = halfH * 2 + 1
        val patch = FloatArray(tw * th)
        var idx = 0
        for (dy in -halfH..halfH) {
            val y = (cy + dy).coerceIn(0, h - 1)
            for (dx in -halfW..halfW) {
                val x = (cx + dx).coerceIn(0, w - 1)
                patch[idx++] = luma[y * w + x]
            }
        }
        return patch
    }

    private data class MatchResult(val bestX: Int, val bestY: Int, val confidence: Float)

    private fun searchBestMatch(
        luma: FloatArray,
        w: Int,
        h: Int,
        template: FloatArray,
        halfW: Int,
        halfH: Int,
        centerX: Int,
        centerY: Int,
        searchRadius: Int,
    ): MatchResult {
        val minX = max(halfW, centerX - searchRadius)
        val maxX = min(w - halfW - 1, centerX + searchRadius)
        val minY = max(halfH, centerY - searchRadius)
        val maxY = min(h - halfH - 1, centerY + searchRadius)

        var bestSad = Float.MAX_VALUE
        var bestX = centerX
        var bestY = centerY
        val patchSize = (halfW * 2 + 1) * (halfH * 2 + 1)

        // Coarse pass (step 2) for responsiveness
        for (y in minY..maxY step 2) {
            for (x in minX..maxX step 2) {
                val sad = computeSad(luma, w, template, halfW, halfH, x, y)
                if (sad < bestSad) {
                    bestSad = sad
                    bestX = x
                    bestY = y
                }
            }
        }
        // Fine pass around coarse winner
        for (y in max(minY, bestY - 2)..min(maxY, bestY + 2)) {
            for (x in max(minX, bestX - 2)..min(maxX, bestX + 2)) {
                val sad = computeSad(luma, w, template, halfW, halfH, x, y)
                if (sad < bestSad) {
                    bestSad = sad
                    bestX = x
                    bestY = y
                }
            }
        }

        val meanAbsDiff = bestSad / patchSize.coerceAtLeast(1)
        val confidence = (1f - meanAbsDiff * 2.2f).coerceIn(0.05f, 0.99f)
        return MatchResult(bestX, bestY, confidence)
    }

    private fun computeSad(
        luma: FloatArray,
        w: Int,
        template: FloatArray,
        halfW: Int,
        halfH: Int,
        cx: Int,
        cy: Int,
    ): Float {
        var sad = 0f
        var tIdx = 0
        for (dy in -halfH..halfH) {
            val row = (cy + dy) * w
            for (dx in -halfW..halfW) {
                sad += abs(luma[row + cx + dx] - template[tIdx++])
            }
        }
        return sad
    }

    /** Light 3-point smoothing while keeping endpoints intact. */
    private fun smoothKeyframes(input: List<TrackKeyframe>): List<TrackKeyframe> {
        if (input.size <= 2) return input
        return input.mapIndexed { i, kf ->
            if (i == 0 || i == input.lastIndex || kf.isManual) {
                kf
            } else {
                val prev = input[i - 1]
                val next = input[i + 1]
                kf.copy(
                    x = prev.x * 0.2f + kf.x * 0.6f + next.x * 0.2f,
                    y = prev.y * 0.2f + kf.y * 0.6f + next.y * 0.2f,
                )
            }
        }
    }
}
