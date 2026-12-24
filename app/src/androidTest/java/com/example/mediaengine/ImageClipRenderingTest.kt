package com.example.mediaengine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.example.core.ExportResolution
import com.example.core.ExportSettings
import com.example.core.PixelSize
import com.example.core.RenderSnapshot
import com.example.core.evenPixelSize
import com.example.core.fitPixelSizeWithin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class ImageClipRenderingTest {

    @Test
    fun imageClipsPreservePixelContentAcrossAspectRatiosAndResolutions() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fixtures = listOf(
            PixelSize(4032, 3024),
            PixelSize(1600, 3200),
            PixelSize(2048, 2048),
        )

        fixtures.forEachIndexed { index, sourceSize ->
            val imageFile = File(context.cacheDir, "render_test_$index.png")
            val source = createColorBandImage(sourceSize)
            try {
                imageFile.outputStream().use { output ->
                    assertTrue(source.compress(Bitmap.CompressFormat.PNG, 100, output))
                }
            } finally {
                source.recycle()
            }

            val clip = SampleVideoGenerator.generateImageClip(
                context = context,
                imageUri = Uri.fromFile(imageFile),
                durationMs = 1_000L,
            )
            val expectedOutput = evenPixelSize(
                fitPixelSizeWithin(
                    sourceSize.width,
                    sourceSize.height,
                    if (sourceSize.width >= sourceSize.height) 1920 else 1080,
                    if (sourceSize.width >= sourceSize.height) 1080 else 1920,
                ),
            )
            assertEquals(expectedOutput.width, clip.width)
            assertEquals(expectedOutput.height, clip.height)

            try {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(Uri.parse(clip.uri).path)
                    val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST)
                    requireNotNull(frame) { "No decoded frame for fixture $sourceSize" }
                    try {
                        assertEquals(expectedOutput.width, frame.width)
                        assertEquals(expectedOutput.height, frame.height)
                        assertColorDominance(frame, 1f / 6f, Color.RED)
                        assertColorDominance(frame, 1f / 2f, Color.GREEN)
                        assertColorDominance(frame, 5f / 6f, Color.BLUE)
                    } finally {
                        frame.recycle()
                    }
                } finally {
                    retriever.release()
                }

                val exportedFile = File(context.cacheDir, "render_test_export_$index.mp4")
                try {
                    exportThroughRenderer(context, clip, exportedFile)
                    val exportedRetriever = MediaMetadataRetriever()
                    try {
                        exportedRetriever.setDataSource(exportedFile.absolutePath)
                        val frame = exportedRetriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST)
                        requireNotNull(frame) { "No exported frame for fixture $sourceSize" }
                        try {
                            assertEquals(expectedOutput.width, frame.width)
                            assertEquals(expectedOutput.height, frame.height)
                            assertColorDominance(frame, 1f / 6f, Color.RED)
                            assertColorDominance(frame, 1f / 2f, Color.GREEN)
                            assertColorDominance(frame, 5f / 6f, Color.BLUE)
                        } finally {
                            frame.recycle()
                        }
                    } finally {
                        exportedRetriever.release()
                    }
                } finally {
                    exportedFile.delete()
                }
            } finally {
                File(Uri.parse(clip.uri).path!!).delete()
                imageFile.delete()
            }
        }
    }

    private fun exportThroughRenderer(context: android.content.Context, clip: GeneratedClipResult, output: File) {
        val completion = CountDownLatch(1)
        val failure = AtomicReference<ExportException?>()
        val transformer = Transformer.Builder(context)
            .addListener(
                object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        completion.countDown()
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        failure.set(exportException)
                        completion.countDown()
                    }
                },
            )
            .build()
        val settings = ExportSettings(resolution = ExportResolution.SOURCE)
        val item = EditedMediaItem.Builder(MediaItem.fromUri(clip.uri))
            .setEffects(
                Effects(
                    emptyList(),
                    listOf(
                        AnimationRendererGlEffect(AtomicReference(RenderSnapshot())),
                        createExportPresentation(clip.width, clip.height, settings),
                    ),
                ),
            )
            .build()

        transformer.start(item, output.absolutePath)
        assertTrue("Transformer timed out exporting ${clip.width}x${clip.height}", completion.await(120, TimeUnit.SECONDS))
        failure.get()?.let { throw AssertionError("Transformer failed", it) }
    }

    private fun createColorBandImage(size: PixelSize): Bitmap {
        return Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            val paint = Paint()
            val colors = intArrayOf(Color.RED, Color.GREEN, Color.BLUE)
            colors.forEachIndexed { index, color ->
                paint.color = color
                val left = size.width * index / colors.size
                val right = size.width * (index + 1) / colors.size
                canvas.drawRect(left.toFloat(), 0f, right.toFloat(), size.height.toFloat(), paint)
            }
        }
    }

    private fun assertColorDominance(bitmap: Bitmap, xFraction: Float, expectedColor: Int) {
        val pixel = bitmap.getPixel((bitmap.width * xFraction).toInt(), bitmap.height / 2)
        val expectedChannel = when (expectedColor) {
            Color.RED -> Color.red(pixel)
            Color.GREEN -> Color.green(pixel)
            else -> Color.blue(pixel)
        }
        val otherChannels = when (expectedColor) {
            Color.RED -> maxOf(Color.green(pixel), Color.blue(pixel))
            Color.GREEN -> maxOf(Color.red(pixel), Color.blue(pixel))
            else -> maxOf(Color.red(pixel), Color.green(pixel))
        }
        assertTrue(
            "Expected $expectedColor to dominate pixel 0x${Integer.toHexString(pixel)}",
            expectedChannel > otherChannels + 40,
        )
    }
}
