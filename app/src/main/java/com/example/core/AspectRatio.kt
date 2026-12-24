package com.example.core

import kotlin.math.roundToInt

enum class ExportAspectRatio(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    PORTRAIT_9_16("9:16", 9f / 16f),
    SQUARE_1_1("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
}

enum class ImageFitMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    STRETCH("Stretch"),
}

data class PixelSize(val width: Int, val height: Int)

fun orientedPixelSize(width: Int, height: Int, rotationDegrees: Int): PixelSize {
    val safeWidth = width.coerceAtLeast(1)
    val safeHeight = height.coerceAtLeast(1)
    return if (rotationDegrees.mod(180) == 90) {
        PixelSize(safeHeight, safeWidth)
    } else {
        PixelSize(safeWidth, safeHeight)
    }
}

fun fitPixelSizeWithin(
    sourceWidth: Int,
    sourceHeight: Int,
    maxWidth: Int,
    maxHeight: Int,
): PixelSize {
    val width = sourceWidth.coerceAtLeast(1)
    val height = sourceHeight.coerceAtLeast(1)
    val scale = minOf(
        maxWidth.coerceAtLeast(1).toFloat() / width,
        maxHeight.coerceAtLeast(1).toFloat() / height,
        1f,
    )
    return PixelSize(
        width = (width * scale).roundToInt().coerceAtLeast(1),
        height = (height * scale).roundToInt().coerceAtLeast(1),
    )
}

fun evenPixelSize(size: PixelSize): PixelSize = PixelSize(
    width = evenAtLeastTwo(size.width),
    height = evenAtLeastTwo(size.height),
)

fun calculateExportDimensions(
    sourceWidth: Int,
    sourceHeight: Int,
    resolution: ExportResolution,
    aspectRatio: ExportAspectRatio,
): PixelSize {
    val source = orientedPixelSize(sourceWidth, sourceHeight, 0)
    val ratio = aspectRatio.ratio ?: source.width.toFloat() / source.height
    val sourceShortSide = minOf(source.width, source.height)
    val shortSide = resolution.shortSidePx ?: sourceShortSide

    val rawWidth: Float
    val rawHeight: Float
    if (aspectRatio == ExportAspectRatio.ORIGINAL && resolution.shortSidePx == null) {
        rawWidth = source.width.toFloat()
        rawHeight = source.height.toFloat()
    } else if (ratio >= 1f) {
        rawHeight = shortSide.toFloat()
        rawWidth = shortSide * ratio
    } else {
        rawWidth = shortSide.toFloat()
        rawHeight = shortSide / ratio
    }

    return PixelSize(
        width = nearestEvenPixel(rawWidth),
        height = nearestEvenPixel(rawHeight),
    )
}

private fun nearestEvenPixel(value: Float): Int = evenAtLeastTwo(value.roundToInt())

private fun evenAtLeastTwo(value: Int): Int = ((value.coerceAtLeast(1) + 1) / 2) * 2
