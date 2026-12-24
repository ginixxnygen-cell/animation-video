package com.example.offlineai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.core.FaceFrameKey
import com.example.core.Point2D
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class OfflineAiProgress(
    val fraction: Float,
    val currentFrame: Int,
    val totalFrames: Int,
    val statusText: String,
)

/**
 * 100% offline bundled ML Kit Face Detection & Landmark extraction engine.
 * Extracts normalized (0..1 top-left bitmap space) anchor points for eyes, nose, mouth,
 * cheeks, and face bounds so GPU facial distortion shaders track moving faces identically
 * in both ExoPlayer live preview and Media3 Transformer MP4 export.
 */
class OfflineFaceDetectorEngine {

    private val options = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
        .setMinFaceSize(0.10f)
        .build()

    suspend fun detectFacesInVideo(
        context: Context,
        videoUri: String,
        durationMs: Long,
        sampleFps: Int = 6,
        onProgress: (OfflineAiProgress) -> Unit,
    ): List<FaceFrameKey> = withContext(Dispatchers.Default) {
        val detector = FaceDetection.getClient(options)
        val retriever = MediaMetadataRetriever()
        val results = mutableListOf<FaceFrameKey>()

        try {
            if (videoUri.startsWith("content://") || videoUri.startsWith("file://")) {
                retriever.setDataSource(context, Uri.parse(videoUri))
            } else {
                retriever.setDataSource(videoUri)
            }

            val actualDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: durationMs.coerceAtLeast(1000L)
            val stepMs = (1000L / sampleFps.coerceIn(2, 12)).coerceAtLeast(80L)
            val timesMs = mutableListOf<Long>()
            var t = 0L
            while (t <= actualDuration) {
                timesMs.add(t)
                t += stepMs
            }
            if (timesMs.isEmpty()) timesMs.add(0L)

            var lastKnown: FaceFrameKey? = null

            timesMs.forEachIndexed { idx, timeMs ->
                coroutineContext.ensureActive()
                val timeUs = timeMs * 1000L
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                if (raw != null) {
                    val maxDim = 480f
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
                    val faces = detector.process(image).awaitResult()
                    val bestFace = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }

                    val frameKey = if (bestFace != null) {
                        mapFaceToKey(bestFace, bmp.width.toFloat(), bmp.height.toFloat(), timeUs).also {
                            lastKnown = it
                        }
                    } else {
                        lastKnown?.copy(timeUs = timeUs)
                    }

                    if (frameKey != null) results.add(frameKey)

                    if (bmp !== raw) bmp.recycle()
                    raw.recycle()
                }
                onProgress(
                    OfflineAiProgress(
                        fraction = (idx + 1).toFloat() / timesMs.size,
                        currentFrame = idx + 1,
                        totalFrames = timesMs.size,
                        statusText = if (results.isNotEmpty()) {
                            "Offline Face AI • ${idx + 1}/${timesMs.size} (${results.size} faces)"
                        } else {
                            "Scanning frame ${idx + 1}/${timesMs.size}..."
                        },
                    ),
                )
            }
        } finally {
            runCatching { retriever.release() }
            runCatching { detector.close() }
        }

        smoothFaceFrames(results)
    }

    private fun mapFaceToKey(face: Face, w: Float, h: Float, timeUs: Long): FaceFrameKey {
        val box = face.boundingBox
        val cx = (box.centerX() / w).coerceIn(0f, 1f)
        val cy = (box.centerY() / h).coerceIn(0f, 1f)
        val fw = (box.width() / w).coerceIn(0.08f, 1f)
        val fh = (box.height() / h).coerceIn(0.08f, 1f)

        fun pt(type: Int, fallbackX: Float, fallbackY: Float): Point2D {
            val pos = face.getLandmark(type)?.position
            return if (pos != null) {
                Point2D((pos.x / w).coerceIn(0f, 1f), (pos.y / h).coerceIn(0f, 1f))
            } else {
                Point2D(fallbackX.coerceIn(0f, 1f), fallbackY.coerceIn(0f, 1f))
            }
        }

        val leftEye = pt(FaceLandmark.LEFT_EYE, cx - fw * 0.22f, cy - fh * 0.14f)
        val rightEye = pt(FaceLandmark.RIGHT_EYE, cx + fw * 0.22f, cy - fh * 0.14f)
        val nose = pt(FaceLandmark.NOSE_BASE, cx, cy + fh * 0.05f)
        val mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
        val mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position
        val mouthBottom = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position

        val mouth = when {
            mouthLeft != null && mouthRight != null && mouthBottom != null -> Point2D(
                x = (((mouthLeft.x + mouthRight.x) * 0.5f) / w).coerceIn(0f, 1f),
                y = (((mouthLeft.y + mouthRight.y) * 0.35f + mouthBottom.y * 0.3f) / h).coerceIn(0f, 1f),
            )
            mouthBottom != null -> Point2D((mouthBottom.x / w).coerceIn(0f, 1f), (mouthBottom.y / h).coerceIn(0f, 1f))
            else -> Point2D(cx, (cy + fh * 0.26f).coerceIn(0f, 1f))
        }

        val leftCheek = pt(FaceLandmark.LEFT_CHEEK, cx - fw * 0.28f, cy + fh * 0.10f)
        val rightCheek = pt(FaceLandmark.RIGHT_CHEEK, cx + fw * 0.28f, cy + fh * 0.10f)

        return FaceFrameKey(
            timeUs = timeUs,
            centerX = cx,
            centerY = cy,
            faceWidth = fw,
            faceHeight = fh,
            leftEye = leftEye,
            rightEye = rightEye,
            nose = nose,
            mouth = mouth,
            leftCheek = leftCheek,
            rightCheek = rightCheek,
            smilingProb = face.smilingProbability ?: 0f,
        )
    }

    private fun smoothFaceFrames(frames: List<FaceFrameKey>): List<FaceFrameKey> {
        if (frames.size <= 2) return frames
        return frames.mapIndexed { i, cur ->
            if (i == 0 || i == frames.lastIndex) cur
            else {
                val p = frames[i - 1]
                val n = frames[i + 1]
                fun avg(a: Float, b: Float, c: Float) = a * 0.2f + b * 0.6f + c * 0.2f
                fun avgP(a: Point2D, b: Point2D, c: Point2D) = Point2D(avg(a.x, b.x, c.x), avg(a.y, b.y, c.y))
                cur.copy(
                    centerX = avg(p.centerX, cur.centerX, n.centerX),
                    centerY = avg(p.centerY, cur.centerY, n.centerY),
                    faceWidth = avg(p.faceWidth, cur.faceWidth, n.faceWidth),
                    faceHeight = avg(p.faceHeight, cur.faceHeight, n.faceHeight),
                    leftEye = avgP(p.leftEye, cur.leftEye, n.leftEye),
                    rightEye = avgP(p.rightEye, cur.rightEye, n.rightEye),
                    nose = avgP(p.nose, cur.nose, n.nose),
                    mouth = avgP(p.mouth, cur.mouth, n.mouth),
                    leftCheek = avgP(p.leftCheek, cur.leftCheek, n.leftCheek),
                    rightCheek = avgP(p.rightCheek, cur.rightCheek, n.rightCheek),
                )
            }
        }
    }
}

internal suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { error ->
        if (cont.isActive) cont.resumeWithException(error)
    }
    addOnCanceledListener {
        cont.cancel()
    }
}
