package com.example.mediaengine

import android.content.Context
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class GeneratedClipResult(
    val uri: String,
    val width: Int,
    val height: Int,
    val durationMs: Long,
)

/**
 * Generates a crisp local 6-second 720p MP4 test clip natively via MediaCodec + MediaMuxer + Canvas
 * so users can immediately test real GPU effects, masking, motion tracking, and export on first launch.
 */
object SampleVideoGenerator {

    suspend fun generateDemoClip(context: Context): GeneratedClipResult = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "samples").apply { mkdirs() }
        val outFile = File(dir, "animation_renderer_demo.mp4")
        if (outFile.exists() && outFile.length() > 50_000L) {
            return@withContext GeneratedClipResult(
                uri = Uri.fromFile(outFile).toString(),
                width = 1280,
                height = 720,
                durationMs = 6000L,
            )
        }

        val width = 1280
        val height = 720
        val fps = 30
        val durationSec = 6
        val totalFrames = fps * durationSec
        val mime = MediaFormat.MIMETYPE_VIDEO_AVC

        val format = MediaFormat.createVideoFormat(mime, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 3_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(mime)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        val bufferInfo = MediaCodec.BufferInfo()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(40, 167, 139, 250)
            strokeWidth = 2f
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.rgb(196, 181, 253)
        }
        val greenKeyChipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 184, 83)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            textAlign = Paint.Align.CENTER
        }

        try {
            for (frame in 0 until totalFrames) {
                val canvas = inputSurface.lockCanvas(null)
                try {
                    val t = frame.toFloat() / totalFrames.toFloat()
                    val angle = t * 2f * PI.toFloat()

                    // Deep studio gradient background
                    bgPaint.shader = LinearGradient(
                        0f, 0f, width.toFloat(), height.toFloat(),
                        intArrayOf(Color.rgb(14, 14, 28), Color.rgb(28, 22, 54), Color.rgb(18, 12, 34)),
                        null, Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                    // Subtle perspective grid
                    var gx = 0f
                    while (gx <= width) {
                        canvas.drawLine(gx, 0f, gx, height.toFloat(), gridPaint)
                        gx += 128f
                    }
                    var gy = 0f
                    while (gy <= height) {
                        canvas.drawLine(0f, gy, width.toFloat(), gy, gridPaint)
                        gy += 120f
                    }

                    // Moving high-contrast glowing hero subject (ideal for motion tracking!)
                    val cx = width * (0.5f + 0.28f * sin(angle))
                    val cy = height * (0.5f + 0.16f * sin(angle * 2f))
                    val r = 92f + 10f * cos(angle * 2f)

                    glowPaint.shader = RadialGradient(
                        cx, cy, r * 2.1f,
                        Color.argb(140, 139, 92, 246),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawCircle(cx, cy, r * 2.1f, glowPaint)

                    orbPaint.shader = RadialGradient(
                        cx - r * 0.28f, cy - r * 0.28f, r * 1.25f,
                        intArrayOf(Color.WHITE, Color.rgb(167, 139, 250), Color.rgb(91, 33, 182)),
                        floatArrayOf(0f, 0.35f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawCircle(cx, cy, r, orbPaint)
                    canvas.drawOval(RectF(cx - r * 1.25f, cy - r * 0.38f, cx + r * 1.25f, cy + r * 0.38f), ringPaint)

                    // High-contrast secondary chroma-key patch for testing green screen
                    canvas.drawRoundRect(RectF(48f, height - 118f, 188f, height - 48f), 18f, 18f, greenKeyChipPaint)
                    canvas.drawText("DEMO", width / 2f, 64f, textPaint)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(encoder, muxer, bufferInfo, endOfStream = false, onTrackAdded = {
                    trackIndex = it
                    muxerStarted = true
                }, trackIndexProvider = { trackIndex }, muxerStartedProvider = { muxerStarted })
            }

            encoder.signalEndOfInputStream()
            drainEncoder(encoder, muxer, bufferInfo, endOfStream = true, onTrackAdded = {
                trackIndex = it
                muxerStarted = true
            }, trackIndexProvider = { trackIndex }, muxerStartedProvider = { muxerStarted })
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }

        GeneratedClipResult(
            uri = Uri.fromFile(outFile).toString(),
            width = width,
            height = height,
            durationMs = durationSec * 1000L,
        )
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onTrackAdded: (Int) -> Unit,
        trackIndexProvider: () -> Int,
        muxerStartedProvider: () -> Boolean,
    ) {
        val timeoutUs = if (endOfStream) 10_000L else 0L
        while (true) {
            val outIndex = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val idx = muxer.addTrack(encoder.outputFormat)
                    muxer.start()
                    onTrackAdded(idx)
                }
                outIndex >= 0 -> {
                    val encoded = encoder.getOutputBuffer(outIndex)
                    if (encoded != null && bufferInfo.size > 0 && muxerStartedProvider() &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        encoded.position(bufferInfo.offset)
                        encoded.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(trackIndexProvider(), encoded, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }
}
