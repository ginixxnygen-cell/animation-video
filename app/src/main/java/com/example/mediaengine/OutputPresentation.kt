package com.example.mediaengine

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import com.example.core.ExportAspectRatio
import com.example.core.ExportSettings
import com.example.core.ImageFitMode
import com.example.core.calculateExportDimensions

@OptIn(UnstableApi::class)
fun createExportPresentation(
    sourceWidth: Int,
    sourceHeight: Int,
    settings: ExportSettings,
): Presentation {
    val outputSize = calculateExportDimensions(
        sourceWidth = sourceWidth,
        sourceHeight = sourceHeight,
        resolution = settings.resolution,
        aspectRatio = settings.aspectRatio,
    )
    return Presentation.createForWidthAndHeight(
        outputSize.width,
        outputSize.height,
        settings.imageFitMode.toPresentationLayout(),
    )
}

@OptIn(UnstableApi::class)
fun createPreviewPresentation(
    sourceWidth: Int,
    sourceHeight: Int,
    aspectRatio: ExportAspectRatio,
    imageFitMode: ImageFitMode,
): Presentation {
    val ratio = aspectRatio.ratio
        ?: sourceWidth.coerceAtLeast(1).toFloat() / sourceHeight.coerceAtLeast(1)
    return Presentation.createForAspectRatio(ratio, imageFitMode.toPresentationLayout())
}

@OptIn(UnstableApi::class)
private fun ImageFitMode.toPresentationLayout(): Int = when (this) {
    ImageFitMode.FIT -> Presentation.LAYOUT_SCALE_TO_FIT
    ImageFitMode.FILL -> Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
    ImageFitMode.STRETCH -> Presentation.LAYOUT_STRETCH_TO_FIT
}
