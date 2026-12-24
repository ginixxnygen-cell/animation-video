package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import com.example.core.ExportAspectRatio
import com.example.core.ExportResolution
import com.example.core.ExportSettings
import com.example.core.ImageFitMode
import com.example.core.PixelSize
import com.example.core.calculateExportDimensions
import com.example.core.fitPixelSizeWithin
import com.example.core.orientedPixelSize
import com.example.mediaengine.createExportPresentation
import com.example.mediaengine.createPreviewPresentation
import com.example.mediaengine.drawStillImageFrame
import com.example.mediaengine.StudioShaders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

class AspectRatioSizingTest {

    @Test
    fun shaderTextureCoordinatePrecisionUsesDeviceCapabilityConsistently() {
        val highPrecision = StudioShaders.withFragmentPrecision(
            "precision mediump float; varying highp vec2 vTexCoord;",
            highPrecision = true,
        )
        assertTrue(highPrecision.contains("precision highp float;"))
        assertTrue(highPrecision.contains("varying highp vec2 vTexCoord;"))

        val fallback = StudioShaders.withFragmentPrecision(
            "precision highp float; varying highp vec2 vTexCoord;",
            highPrecision = false,
        )
        assertTrue(fallback.contains("precision mediump float;"))
        assertTrue(fallback.contains("varying mediump vec2 vTexCoord;"))
    }

    @Test
    fun exportDimensionsSupportCommonAspectRatiosAtSelectedResolution() {
        val source = PixelSize(4000, 3000)
        val cases = mapOf(
            ExportAspectRatio.LANDSCAPE_16_9 to PixelSize(1920, 1080),
            ExportAspectRatio.PORTRAIT_9_16 to PixelSize(1080, 1920),
            ExportAspectRatio.SQUARE_1_1 to PixelSize(1080, 1080),
            ExportAspectRatio.PORTRAIT_4_5 to PixelSize(1080, 1350),
        )

        cases.forEach { (aspect, expected) ->
            assertEquals(
                aspect.label,
                expected,
                calculateExportDimensions(
                    source.width,
                    source.height,
                    ExportResolution.RES_1080P,
                    aspect,
                ),
            )
        }
    }

    @Test
    fun sourceDimensionsPreserveInputAspectAndChooseEvenEncoderDimensions() {
        assertEquals(
            PixelSize(4032, 3024),
            calculateExportDimensions(
                4032,
                3024,
                ExportResolution.SOURCE,
                ExportAspectRatio.ORIGINAL,
            ),
        )
        assertEquals(
            PixelSize(1080, 1920),
            calculateExportDimensions(
                1920,
                1080,
                ExportResolution.RES_1080P,
                ExportAspectRatio.PORTRAIT_9_16,
            ),
        )
    }

    @Test
    fun thumbnailSizingKeepsPortraitLandscapeAndPanoramaRatiosInsideBounds() {
        assertEquals(PixelSize(384, 480), fitPixelSizeWithin(4000, 5000, 480, 480))
        assertEquals(PixelSize(480, 270), fitPixelSizeWithin(1920, 1080, 480, 480))
        assertEquals(PixelSize(480, 135), fitPixelSizeWithin(3840, 1080, 480, 480))
    }

    @Test
    fun orientedDimensionsSwapOnlyForQuarterTurnRotation() {
        assertEquals(PixelSize(1080, 1920), orientedPixelSize(1920, 1080, 90))
        assertEquals(PixelSize(1920, 1080), orientedPixelSize(1920, 1080, 180))
        assertEquals(PixelSize(1080, 1920), orientedPixelSize(1920, 1080, 270))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(UnstableApi::class)
class AspectRatioPresentationTest {

    @Test
    fun exportPresentationSetsEncoderDimensionsAndPreservesContentForFit() {
        val presentation = createExportPresentation(
            sourceWidth = 4000,
            sourceHeight = 3000,
            settings = ExportSettings(
                resolution = ExportResolution.RES_1080P,
                aspectRatio = ExportAspectRatio.LANDSCAPE_16_9,
                imageFitMode = ImageFitMode.FIT,
            ),
        )

        val output = presentation.configure(4000, 3000)
        assertEquals(1920, output.width)
        assertEquals(1080, output.height)
        val values = FloatArray(9)
        presentation.getMatrix(0L).getValues(values)
        assertEquals(0.75f, values[0], 0.001f)
        assertEquals(1f, values[4], 0.001f)
    }

    @Test
    fun previewAndExportUseTheSameFitTransform() {
        val export = createExportPresentation(
            4000,
            3000,
            ExportSettings(
                resolution = ExportResolution.RES_1080P,
                aspectRatio = ExportAspectRatio.PORTRAIT_9_16,
                imageFitMode = ImageFitMode.FIT,
            ),
        )
        val preview = createPreviewPresentation(
            4000,
            3000,
            ExportAspectRatio.PORTRAIT_9_16,
            ImageFitMode.FIT,
        )
        export.configure(4000, 3000)
        preview.configure(4000, 3000)

        val exportValues = FloatArray(9)
        val previewValues = FloatArray(9)
        export.getMatrix(0L).getValues(exportValues)
        preview.getMatrix(0L).getValues(previewValues)
        assertEquals(exportValues.toList(), previewValues.toList())
    }

    @Test
    fun imageFramesKeepAllSourceContentAndUseBarsInsteadOfStretching() {
        val source = Bitmap.createBitmap(4, 2, Bitmap.Config.ARGB_8888)
        for (y in 0 until source.height) {
            for (x in 0 until source.width) {
                source.setPixel(x, y, if (x < 2) Color.RED else Color.BLUE)
            }
        }
        val output = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)

        drawStillImageFrame(Canvas(output), source, output.width, output.height)

        assertEquals(Color.BLACK, output.getPixel(0, 0))
        assertEquals(Color.BLACK, output.getPixel(0, 3))
        assertEquals(Color.RED, output.getPixel(0, 1))
        assertEquals(Color.RED, output.getPixel(1, 2))
        assertEquals(Color.BLUE, output.getPixel(2, 1))
        assertEquals(Color.BLUE, output.getPixel(3, 2))
        source.recycle()
        output.recycle()
    }

    @Test
    fun imageFrameFittingPreservesColorsForPortraitLandscapeAndSquareSources() {
        val sourceSizes = listOf(
            PixelSize(120, 90),
            PixelSize(90, 180),
            PixelSize(96, 96),
        )

        sourceSizes.forEach { size ->
            val source = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            for (y in 0 until size.height) {
                for (x in 0 until size.width) {
                    source.setPixel(
                        x,
                        y,
                        when {
                            x < size.width / 3 -> Color.RED
                            x < 2 * size.width / 3 -> Color.GREEN
                            else -> Color.BLUE
                        },
                    )
                }
            }
            val output = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
            val fitted = fitPixelSizeWithin(size.width, size.height, output.width, output.height)

            drawStillImageFrame(Canvas(output), source, output.width, output.height, fittedSize = fitted)

            val centerY = (output.height - fitted.height) / 2 + fitted.height / 2
            val left = (output.width - fitted.width) / 2
            assertEquals(Color.RED, output.getPixel(left + fitted.width / 6, centerY))
            assertEquals(Color.GREEN, output.getPixel(left + fitted.width / 2, centerY))
            assertEquals(Color.BLUE, output.getPixel(left + fitted.width * 5 / 6, centerY))
            if (size.width != size.height) {
                assertEquals(Color.BLACK, output.getPixel(0, 0))
            }
            source.recycle()
            output.recycle()
        }
    }

    @Test
    fun exportPresentationConfiguresAllRequestedOutputDimensions() {
        val cases = listOf(
            ExportAspectRatio.LANDSCAPE_16_9 to PixelSize(1920, 1080),
            ExportAspectRatio.PORTRAIT_9_16 to PixelSize(1080, 1920),
            ExportAspectRatio.SQUARE_1_1 to PixelSize(1080, 1080),
            ExportAspectRatio.PORTRAIT_4_5 to PixelSize(1080, 1350),
        )

        cases.forEach { (aspect, expected) ->
            val output = createExportPresentation(
                sourceWidth = 4000,
                sourceHeight = 3000,
                settings = ExportSettings(
                    resolution = ExportResolution.RES_1080P,
                    aspectRatio = aspect,
                    imageFitMode = ImageFitMode.FIT,
                ),
            ).configure(4000, 3000)
            assertEquals(aspect.label, expected.width, output.width)
            assertEquals(aspect.label, expected.height, output.height)
        }
    }

    @Test
    fun fillCropsExcessWhileStretchAloneChangesImageGeometry() {
        val fill = createExportPresentation(
            4000,
            3000,
            ExportSettings(
                resolution = ExportResolution.RES_1080P,
                aspectRatio = ExportAspectRatio.LANDSCAPE_16_9,
                imageFitMode = ImageFitMode.FILL,
            ),
        )
        val stretch = createExportPresentation(
            4000,
            3000,
            ExportSettings(
                resolution = ExportResolution.RES_1080P,
                aspectRatio = ExportAspectRatio.LANDSCAPE_16_9,
                imageFitMode = ImageFitMode.STRETCH,
            ),
        )
        val fillOutput = fill.configure(4000, 3000)
        val stretchOutput = stretch.configure(4000, 3000)
        assertEquals(1920, fillOutput.width)
        assertEquals(1080, fillOutput.height)
        assertEquals(1920, stretchOutput.width)
        assertEquals(1080, stretchOutput.height)

        val fillValues = FloatArray(9)
        fill.getMatrix(0L).getValues(fillValues)
        assertEquals(1f, fillValues[0], 0.001f)
        assertEquals(4f / 3f, fillValues[4], 0.001f)

        val stretchValues = FloatArray(9)
        stretch.getMatrix(0L).getValues(stretchValues)
        assertEquals(1f, stretchValues[0], 0.001f)
        assertEquals(1f, stretchValues[4], 0.001f)
        assertFalse(fillValues.contentEquals(stretchValues))
    }

    @Test
    fun fillFitAndStretchRemainDistinctForPortraitAndSquareInputs() {
        val sourceAspectRatios = listOf(9f / 16f, 1f)
        sourceAspectRatios.forEach { ratio ->
            val sourceWidth = 1080
            val sourceHeight = (sourceWidth / ratio).toInt()
            val output = calculateExportDimensions(
                sourceWidth,
                sourceHeight,
                ExportResolution.RES_1080P,
                ExportAspectRatio.PORTRAIT_4_5,
            )
            assertEquals(1080, output.width)
            assertEquals(1350, output.height)
        }

        val fit = createExportPresentation(
            1080,
            1920,
            ExportSettings(
                resolution = ExportResolution.RES_1080P,
                aspectRatio = ExportAspectRatio.SQUARE_1_1,
                imageFitMode = ImageFitMode.FIT,
            ),
        )
        fit.configure(1080, 1920)
        val values = FloatArray(9)
        fit.getMatrix(0L).getValues(values)
        assertTrue(values[0] < values[4])
    }
}
