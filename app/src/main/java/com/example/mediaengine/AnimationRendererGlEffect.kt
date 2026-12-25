package com.example.mediaengine

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.core.BackgroundMethod
import com.example.core.BackgroundReplacementType
import com.example.core.FaceFrameKey
import com.example.core.KeyframeMath
import com.example.core.MaskDefinition
import com.example.core.MaskScope
import com.example.core.MaskShape
import com.example.core.RenderSnapshot
import com.example.core.TrackingTrack
import com.example.effectsengine.EffectsCatalog
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI

/**
 * Single shared Media3 GlEffect powering both ExoPlayer live preview and Transformer MP4 export.
 * Executes:
 *  - Base color adjustments, flip, zoom, vignette
 *  - Chroma key OR cached offline ML Kit selfie segmentation mask compositing
 *  - Ordered stacked effect layers with analytical SDF masks AND offline ML Kit face landmarks
 */
@OptIn(UnstableApi::class)
class AnimationRendererGlEffect(
    private val snapshotRef: AtomicReference<RenderSnapshot>,
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AnimationRendererShaderProgram(useHdr, snapshotRef)
    }
}

@OptIn(UnstableApi::class)
private class AnimationRendererShaderProgram(
    useHdr: Boolean,
    private val snapshotRef: AtomicReference<RenderSnapshot>,
) : BaseGlShaderProgram(useHdr, /* inputTexturePoolCapacity = */ 1) {

    private var baseProgram: GlProgram? = null
    private var layerProgram: GlProgram? = null
    private var pingTexId = 0
    private var pingFboId = 0
    private var pongTexId = 0
    private var pongFboId = 0
    private var segMaskTexId = 0
    private var loadedMaskPath: String? = null
    private var pingPongWidth = 0
    private var pingPongHeight = 0
    private var frameWidth = 1
    private var frameHeight = 1
    private var outputFboId = 0
    private var fragmentHighPrecision: Boolean? = null

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        frameWidth = inputWidth.coerceAtLeast(1)
        frameHeight = inputHeight.coerceAtLeast(1)
        ensurePrograms()
        ensurePingPongTargets(frameWidth, frameHeight)
        return Size(frameWidth, frameHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            ensurePrograms()
            ensurePingPongTargets(frameWidth, frameHeight)

            val savedFbo = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, savedFbo, 0)
            outputFboId = savedFbo[0]

            val snapshot = snapshotRef.get()
            val activeLayers = if (snapshot.bypassAll) {
                emptyList()
            } else {
                snapshot.effectLayers.filter { it.enabled && it.intensity > 0.001f }
            }

            // Pass 1: Base transform, color adjustments, vignette, chroma key or offline AI cutout
            val firstTargetFbo = if (activeLayers.isEmpty()) outputFboId else pingFboId
            bindFramebuffer(firstTargetFbo, frameWidth, frameHeight)
            drawBasePass(inputTexId, snapshot, presentationTimeUs)

            if (activeLayers.isEmpty()) return

            // Resolve interpolated offline ML Kit face landmarks at exact frame timestamp
            val faceFrame = KeyframeMath.interpolateFace(snapshot.faceFrames, presentationTimeUs)

            // Pass 2..N: Execute every enabled layer in exact stack order using ping-pong FBOs
            var currentReadTex = pingTexId
            var writeToPong = true

            activeLayers.forEachIndexed { index, layer ->
                val isLast = index == activeLayers.lastIndex
                val targetFbo = when {
                    isLast -> outputFboId
                    writeToPong -> pongFboId
                    else -> pingFboId
                }
                val nextReadTex = if (writeToPong) pongTexId else pingTexId

                bindFramebuffer(targetFbo, frameWidth, frameHeight)
                val mask = layer.maskId?.let { id -> snapshot.masks.firstOrNull { it.id == id } }
                    ?: snapshot.masks.firstOrNull()
                val track = layer.trackingTrackId?.let { id -> snapshot.tracks.firstOrNull { it.id == id } }
                    ?: mask?.let { m -> snapshot.tracks.firstOrNull { it.attachedMaskId == m.id } }

                drawLayerPass(
                    inputTexId = currentReadTex,
                    presentationTimeUs = presentationTimeUs,
                    effectId = layer.effectId,
                    intensity = (layer.intensity * layer.blendOpacity).coerceIn(0f, 1f),
                    paramA = layer.paramA,
                    paramB = layer.paramB,
                    scope = layer.maskScope,
                    mask = mask,
                    track = track,
                    face = faceFrame,
                    showGuide = snapshot.showMaskOverlayInPreview && isLast,
                )

                currentReadTex = nextReadTex
                writeToPong = !writeToPong
            }
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    private fun drawBasePass(inputTexId: Int, snapshot: RenderSnapshot, presentationTimeUs: Long) {
        val program = baseProgram ?: return
        program.use()
        program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)

        val bg = snapshot.background
        val aiEntry = if (!snapshot.bypassAll && bg.method == BackgroundMethod.AI_SEGMENTATION) {
            KeyframeMath.findNearestSegMask(bg.segMasks, presentationTimeUs)
        } else null
        val aiMaskReady = aiEntry != null && uploadSegMaskIfNeeded(aiEntry.maskPath)

        ensureSegTextureExists()
        program.setSamplerTexIdUniform("uSegMaskSampler", segMaskTexId, 1)

        program.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )
        program.setBufferAttribute(
            "aTexCoord",
            GlUtil.getTextureCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )

        val adj = snapshot.adjustments
        program.setFloatUniform("uFlipX", if (!snapshot.bypassAll && snapshot.flipHorizontal) 1f else 0f)
        program.setFloatUniform("uFlipY", if (!snapshot.bypassAll && snapshot.flipVertical) 1f else 0f)
        program.setFloatUniform("uZoom", if (snapshot.bypassAll) 1f else snapshot.cropZoom.coerceIn(1f, 3f))
        program.setFloatUniform("uBrightness", if (snapshot.bypassAll) 0f else adj.brightness)
        program.setFloatUniform("uExposure", if (snapshot.bypassAll) 0f else adj.exposure)
        program.setFloatUniform("uContrast", if (snapshot.bypassAll) 0f else adj.contrast)
        program.setFloatUniform("uSaturation", if (snapshot.bypassAll) 0f else adj.saturation)
        program.setFloatUniform("uTemperature", if (snapshot.bypassAll) 0f else adj.temperature)
        program.setFloatUniform("uVignette", if (snapshot.bypassAll) 0f else adj.vignette)

        val keyMode = when {
            snapshot.bypassAll -> 0
            bg.method == BackgroundMethod.CHROMA_KEY -> 1
            bg.method == BackgroundMethod.AI_SEGMENTATION && aiMaskReady -> 2
            else -> 0
        }
        program.setIntUniform("uKeyMode", keyMode)
        val keyRgb = KeyframeMath.parseHexColorToRgb(bg.keyColorHex)
        program.setFloatsUniform("uKeyColor", floatArrayOf(keyRgb.first, keyRgb.second, keyRgb.third))
        program.setFloatUniform("uKeyTolerance", bg.tolerance)
        program.setFloatUniform("uKeySmoothness", bg.smoothness)
        program.setFloatUniform("uKeySpill", bg.spillSuppression)
        program.setFloatUniform("uAiThreshold", bg.aiThreshold)
        program.setFloatUniform("uAiFeather", bg.aiFeather)

        val bgTypeCode = when (bg.replacementType) {
            BackgroundReplacementType.SOLID -> 1
            BackgroundReplacementType.GRADIENT -> 2
            else -> 0
        }
        program.setIntUniform("uBgType", bgTypeCode)
        val bgA = KeyframeMath.parseHexColorToRgb(
            if (bgTypeCode == 1) bg.solidColorHex else bg.gradientStartHex,
            Triple(0.08f, 0.05f, 0.16f),
        )
        val bgB = KeyframeMath.parseHexColorToRgb(bg.gradientEndHex, Triple(0.42f, 0.16f, 0.85f))
        program.setFloatsUniform("uBgColorA", floatArrayOf(bgA.first, bgA.second, bgA.third))
        program.setFloatsUniform("uBgColorB", floatArrayOf(bgB.first, bgB.second, bgB.third))

        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    private fun drawLayerPass(
        inputTexId: Int,
        presentationTimeUs: Long,
        effectId: String,
        intensity: Float,
        paramA: Float,
        paramB: Float,
        scope: MaskScope,
        mask: MaskDefinition?,
        track: TrackingTrack?,
        face: FaceFrameKey?,
        showGuide: Boolean,
    ) {
        val program = layerProgram ?: return
        val def = EffectsCatalog.byId[effectId] ?: return

        program.use()
        program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        program.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )
        program.setBufferAttribute(
            "aTexCoord",
            GlUtil.getTextureCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )

        program.setIntUniform("uShaderCode", def.shaderFamily.shaderCode)
        program.setFloatUniform("uIntensity", intensity)
        program.setFloatUniform("uParamA", paramA)
        program.setFloatUniform("uParamB", paramB)
        program.setFloatUniform("uTimeSec", presentationTimeUs / 1_000_000f)
        program.setFloatsUniform("uTexelSize", floatArrayOf(1f / frameWidth, 1f / frameHeight))

        // Bind ML Kit Face Landmarks (flip Y from top-left bitmap space to bottom-left GL UV space)
        if (face != null) {
            program.setIntUniform("uHasFace", 1)
            program.setFloatsUniform("uFaceCenter", floatArrayOf(face.centerX, 1f - face.centerY))
            program.setFloatsUniform("uFaceSize", floatArrayOf(face.faceWidth, face.faceHeight))
            program.setFloatsUniform("uLeftEye", floatArrayOf(face.leftEye.x, 1f - face.leftEye.y))
            program.setFloatsUniform("uRightEye", floatArrayOf(face.rightEye.x, 1f - face.rightEye.y))
            program.setFloatsUniform("uNose", floatArrayOf(face.nose.x, 1f - face.nose.y))
            program.setFloatsUniform("uMouth", floatArrayOf(face.mouth.x, 1f - face.mouth.y))
            program.setFloatsUniform("uLeftCheek", floatArrayOf(face.leftCheek.x, 1f - face.leftCheek.y))
            program.setFloatsUniform("uRightCheek", floatArrayOf(face.rightCheek.x, 1f - face.rightCheek.y))
        } else {
            program.setIntUniform("uHasFace", 0)
            program.setFloatsUniform("uFaceCenter", floatArrayOf(0.5f, 0.5f))
            program.setFloatsUniform("uFaceSize", floatArrayOf(0.3f, 0.38f))
            program.setFloatsUniform("uLeftEye", floatArrayOf(0.42f, 0.58f))
            program.setFloatsUniform("uRightEye", floatArrayOf(0.58f, 0.58f))
            program.setFloatsUniform("uNose", floatArrayOf(0.5f, 0.48f))
            program.setFloatsUniform("uMouth", floatArrayOf(0.5f, 0.38f))
            program.setFloatsUniform("uLeftCheek", floatArrayOf(0.38f, 0.44f))
            program.setFloatsUniform("uRightCheek", floatArrayOf(0.62f, 0.44f))
        }

        val effectiveScope = when {
            mask == null || !mask.visible -> 0
            scope == MaskScope.GLOBAL -> 0
            scope == MaskScope.INSIDE -> 1
            else -> 2
        }
        val interpMask = mask?.let { KeyframeMath.interpolateMask(it, presentationTimeUs) }
        val center = KeyframeMath.resolveCenterForLayer(mask, track, presentationTimeUs)

        val shapeCode = when (mask?.shape) {
            MaskShape.RECTANGLE -> 1
            MaskShape.SPLIT -> 2
            else -> 0
        }

        program.setIntUniform("uMaskScope", effectiveScope)
        program.setIntUniform("uMaskShape", shapeCode)
        program.setFloatsUniform("uMaskCenter", floatArrayOf(center.x, 1f - center.y))
        program.setFloatsUniform(
            "uMaskScale",
            floatArrayOf(interpMask?.scaleX ?: 0.36f, interpMask?.scaleY ?: 0.40f),
        )
        program.setFloatUniform(
            "uMaskRotRad",
            ((interpMask?.rotationDeg ?: 0f) * PI / 180.0).toFloat(),
        )
        program.setFloatUniform("uMaskCorner", interpMask?.cornerRadius ?: 0.16f)
        program.setFloatUniform("uMaskFeather", mask?.feather ?: 0.18f)
        program.setFloatUniform("uMaskOpacity", (mask?.opacity ?: 1f) * (mask?.intensity ?: 1f))
        program.setFloatUniform("uMaskExpand", mask?.expansion ?: 0f)
        program.setIntUniform("uMaskInvert", if (mask?.inverted == true) 1 else 0)
        program.setIntUniform("uShowGuide", if (showGuide) 1 else 0)

        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    private fun ensureSegTextureExists() {
        if (segMaskTexId != 0) return
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        segMaskTexId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, segMaskTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val fallback = java.nio.ByteBuffer.allocateDirect(4).apply {
            put(byteArrayOf(-1, -1, -1, -1))
            position(0)
        }
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, fallback)
    }

    private fun uploadSegMaskIfNeeded(path: String): Boolean {
        ensureSegTextureExists()
        if (path == loadedMaskPath) return true
        val file = File(path)
        if (!file.exists()) return false
        val bmp = BitmapFactory.decodeFile(path) ?: return false
        return try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, segMaskTexId)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            loadedMaskPath = path
            true
        } catch (_: Exception) {
            false
        } finally {
            bmp.recycle()
        }
    }

    private fun ensurePrograms() {
        val highPrecision = fragmentHighPrecision ?: supportsFragmentHighPrecision().also {
            fragmentHighPrecision = it
        }
        if (baseProgram == null) {
            baseProgram = GlProgram(
                StudioShaders.withFragmentPrecision(StudioShaders.FULLSCREEN_VERTEX_SHADER, highPrecision),
                StudioShaders.withFragmentPrecision(
                    StudioShaders.BASE_AND_KEY_FRAGMENT_SHADER,
                    highPrecision,
                ),
            )
        }
        if (layerProgram == null) {
            layerProgram = GlProgram(
                StudioShaders.withFragmentPrecision(StudioShaders.FULLSCREEN_VERTEX_SHADER, highPrecision),
                StudioShaders.withFragmentPrecision(
                    StudioShaders.LAYER_EFFECT_FRAGMENT_SHADER,
                    highPrecision,
                ),
            )
        }
    }

    private fun supportsFragmentHighPrecision(): Boolean {
        val range = IntArray(2)
        val precision = IntArray(1)
        GLES20.glGetShaderPrecisionFormat(
            GLES20.GL_FRAGMENT_SHADER,
            GLES20.GL_HIGH_FLOAT,
            range,
            0,
            precision,
            0,
        )
        return precision[0] > 0 && range.any { it > 0 }
    }

    private fun ensurePingPongTargets(width: Int, height: Int) {
        if (pingTexId != 0 && pongTexId != 0 && pingPongWidth == width && pingPongHeight == height) return
        if (pingTexId != 0) GlUtil.deleteTexture(pingTexId)
        if (pongTexId != 0) GlUtil.deleteTexture(pongTexId)
        if (pingFboId != 0) GlUtil.deleteFbo(pingFboId)
        if (pongFboId != 0) GlUtil.deleteFbo(pongFboId)
        pingTexId = GlUtil.createTexture(width, height, /* useHighPrecisionColorComponents = */ false)
        pingFboId = GlUtil.createFboForTexture(pingTexId)
        pongTexId = GlUtil.createTexture(width, height, /* useHighPrecisionColorComponents = */ false)
        pongFboId = GlUtil.createFboForTexture(pongTexId)
        pingPongWidth = width
        pingPongHeight = height
    }

    private fun bindFramebuffer(fboId: Int, width: Int, height: Int) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glViewport(0, 0, width, height)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
    }

    override fun release() {
        super.release()
        runCatching { baseProgram?.delete() }
        runCatching { layerProgram?.delete() }
        baseProgram = null
        layerProgram = null
        if (pingTexId != 0) runCatching { GlUtil.deleteTexture(pingTexId) }
        if (pongTexId != 0) runCatching { GlUtil.deleteTexture(pongTexId) }
        if (pingFboId != 0) runCatching { GlUtil.deleteFbo(pingFboId) }
        if (pongFboId != 0) runCatching { GlUtil.deleteFbo(pongFboId) }
        if (segMaskTexId != 0) {
            runCatching { GLES20.glDeleteTextures(1, intArrayOf(segMaskTexId), 0) }
        }
        pingTexId = 0
        pongTexId = 0
        pingFboId = 0
        pongFboId = 0
        pingPongWidth = 0
        pingPongHeight = 0
        segMaskTexId = 0
        loadedMaskPath = null
    }
}
