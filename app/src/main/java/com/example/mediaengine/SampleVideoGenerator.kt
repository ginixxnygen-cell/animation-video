package com.example.mediaengine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.ExifInterface
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.view.Surface
import com.example.core.PixelSize
import com.example.core.evenPixelSize
import com.example.core.fitPixelSizeWithin
import com.example.core.orientedPixelSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import java.util.UUID

data class GeneratedClipResult(
    val uri: String,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val sourceImageWidth: Int? = null,
    val sourceImageHeight: Int? = null,
)

/**
 * Generates a crisp local 6-second 720p MP4 test clip natively via MediaCodec + MediaMuxer + Canvas
 * so users can immediately test real GPU effects, masking, motion tracking, and export on first launch.
 */
object SampleVideoGenerator {

    suspend fun generateImageClip(
        context: Context,
        imageUri: Uri,
        durationMs: Long = 6_000L,
    ): GeneratedClipResult = withContext(Dispatchers.IO) {
        val source = decodeStillImage(context, imageUri)
        val maxFrameSize = if (source.originalSize.width >= source.originalSize.height) {
            PixelSize(1920, 1080)
        } else {
            PixelSize(1080, 1920)
        }
        val outputSize = evenPixelSize(
            fitPixelSizeWithin(
                source.originalSize.width,
                source.originalSize.height,
                maxFrameSize.width,
                maxFrameSize.height,
            ),
        )
        val fps = 30
        val duration = durationMs.coerceAtLeast(1_000L)
        val totalFrames = ((duration * fps) / 1_000L).toInt().coerceAtLeast(1)
        val dir = File(context.filesDir, "samples").apply { mkdirs() }
        val outFile = File(dir, "image_${UUID.randomUUID()}.mp4")
        val mime = MediaFormat.MIMETYPE_VIDEO_AVC
        val bitRate = (outputSize.width.toLong() * outputSize.height * fps / 12L)
            .coerceIn(2_000_000L, 18_000_000L)
            .toInt()
        val format = MediaFormat.createVideoFormat(mime, outputSize.width, outputSize.height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = try {
            MediaCodec.createEncoderByType(mime)
        } catch (error: Exception) {
            source.bitmap.recycle()
            throw error
        }
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var encoderStarted = false
        var muxerStarted = false
        val bufferInfo = MediaCodec.BufferInfo()
        var trackIndex = -1

        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()
            encoderStarted = true
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val surface = checkNotNull(inputSurface)
            val activeMuxer = checkNotNull(muxer)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val fitted = fitPixelSizeWithin(
                source.bitmap.width,
                source.bitmap.height,
                outputSize.width,
                outputSize.height,
            )

            for (frame in 0 until totalFrames) {
                val canvas = surface.lockCanvas(null)
                try {
                    drawStillImageFrame(canvas, source.bitmap, outputSize.width, outputSize.height, paint, fitted)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }

                Thread.sleep(1_000L / fps)
                drainEncoder(
                    encoder = encoder,
                    muxer = activeMuxer,
                    bufferInfo = bufferInfo,
                    endOfStream = false,
                    onTrackAdded = {
                        trackIndex = it
                        muxerStarted = true
                    },
                    trackIndexProvider = { trackIndex },
                    muxerStartedProvider = { muxerStarted },
                )
            }

            encoder.signalEndOfInputStream()
            drainEncoder(
                encoder = encoder,
                muxer = activeMuxer,
                bufferInfo = bufferInfo,
                endOfStream = true,
                onTrackAdded = {
                    trackIndex = it
                    muxerStarted = true
                },
                trackIndexProvider = { trackIndex },
                muxerStartedProvider = { muxerStarted },
            )
        } catch (error: Exception) {
            outFile.delete()
            throw error
        } finally {
            source.bitmap.recycle()
            if (encoderStarted) runCatching { encoder.stop() }
            inputSurface?.release()
            encoder.release()
            if (muxerStarted) runCatching { muxer?.stop() }
            muxer?.release()
        }

        GeneratedClipResult(
            uri = Uri.fromFile(outFile).toString(),
            width = outputSize.width,
            height = outputSize.height,
            durationMs = duration,
            sourceImageWidth = source.originalSize.width,
            sourceImageHeight = source.originalSize.height,
        )
    }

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

    private data class DecodedStillImage(
        val bitmap: Bitmap,
        val originalSize: PixelSize,
    )

    private fun decodeStillImage(context: Context, uri: Uri): DecodedStillImage {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = resolver.openInputStream(uri) ?: throw IOException("Unable to open selected image.")
        boundsStream.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("Selected file is not a readable image.")
        }

        val orientation = resolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
        val rotation = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270
            else -> 0
        }
        val originalSize = orientedPixelSize(bounds.outWidth, bounds.outHeight, rotation)
        val sampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight)

        val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize(
                    (info.size.width / sampleSize).coerceAtLeast(1),
                    (info.size.height / sampleSize).coerceAtLeast(1),
                )
            }
        } else {
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: throw IOException("Unable to decode selected image.")
        } ?: throw IOException("Unable to decode selected image.")

        val oriented = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decoded
        } else {
            applyExifOrientation(decoded, orientation)
        }
        if (oriented !== decoded) decoded.recycle()
        val maxFrameSize = if (originalSize.width >= originalSize.height) {
            PixelSize(1920, 1080)
        } else {
            PixelSize(1080, 1920)
        }
        val targetSize = fitPixelSizeWithin(
            oriented.width,
            oriented.height,
            maxFrameSize.width,
            maxFrameSize.height,
        )
        val bitmap = if (oriented.width == targetSize.width && oriented.height == targetSize.height) {
            oriented
        } else {
            Bitmap.createScaledBitmap(oriented, targetSize.width, targetSize.height, true).also {
                oriented.recycle()
            }
        }
        return DecodedStillImage(bitmap, originalSize)
    }

    private fun calculateSampleSize(width: Int, height: Int): Int {
        var sampleSize = 1
        while (maxOf(width / (sampleSize * 2), height / (sampleSize * 2)) >= 1920) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val transform = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> transform.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> transform.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> transform.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                transform.setRotate(90f)
                transform.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> transform.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                transform.setRotate(270f)
                transform.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> transform.setRotate(270f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
    }
}

internal fun drawStillImageFrame(
    canvas: Canvas,
    bitmap: Bitmap,
    outputWidth: Int,
    outputHeight: Int,
    paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
    fittedSize: PixelSize = fitPixelSizeWithin(bitmap.width, bitmap.height, outputWidth, outputHeight),
) {
    canvas.drawColor(Color.BLACK)
    val left = (outputWidth - fittedSize.width) / 2f
    val top = (outputHeight - fittedSize.height) / 2f
    val destination = RectF(left, top, left + fittedSize.width, top + fittedSize.height)
    val saveCount = canvas.save()
    try {
        canvas.clipRect(destination)
        canvas.drawBitmap(bitmap, null, destination, paint)
    } finally {
        canvas.restoreToCount(saveCount)
    }
}
