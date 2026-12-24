package com.example

import com.example.aiassistant.LocalCommandAssistantEngine
import com.example.core.BackgroundConfig
import com.example.core.BackgroundMethod
import com.example.core.EffectCategory
import com.example.core.FaceFrameKey
import com.example.core.KeyframeMath
import com.example.core.MaskDefinition
import com.example.core.MaskKeyframe
import com.example.core.MaskScope
import com.example.core.Point2D
import com.example.core.ProjectState
import com.example.core.SegmentationFrameEntry
import com.example.core.TrackKeyframe
import com.example.core.TrackingTrack
import com.example.datastorage.StudioJsonSerializer
import com.example.effectsengine.EffectsCatalog
import com.example.effectsengine.ShaderFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationRendererCoreTest {

    @Test
    fun maskKeyframeInterpolation_midpointIsAccurate() {
        val mask = MaskDefinition(
            keyframes = listOf(
                MaskKeyframe(timeUs = 0L, centerX = 0.2f, centerY = 0.3f, scaleX = 0.2f, scaleY = 0.2f, rotationDeg = 0f),
                MaskKeyframe(timeUs = 1_000_000L, centerX = 0.8f, centerY = 0.7f, scaleX = 0.6f, scaleY = 0.4f, rotationDeg = 90f),
            ),
        )
        val mid = KeyframeMath.interpolateMask(mask, 500_000L)
        assertEquals(0.5f, mid.centerX, 0.001f)
        assertEquals(0.5f, mid.centerY, 0.001f)
        assertEquals(0.4f, mid.scaleX, 0.001f)
        assertEquals(0.3f, mid.scaleY, 0.001f)
        assertEquals(45f, mid.rotationDeg, 0.01f)
    }

    @Test
    fun angleInterpolation_wrapsShortestPath() {
        assertEquals(0f, KeyframeMath.lerpAngle(350f, 10f, 0.5f) % 360f, 0.01f)
    }

    @Test
    fun resolveCenterForLayer_respectsFollowAxes() {
        val mask = MaskDefinition(keyframes = listOf(MaskKeyframe(timeUs = 0L, centerX = 0.2f, centerY = 0.3f)))
        val track = TrackingTrack(
            followX = true,
            followY = false,
            keyframes = listOf(TrackKeyframe(timeUs = 0L, x = 0.8f, y = 0.9f)),
        )
        val resolved = KeyframeMath.resolveCenterForLayer(mask, track, 0L)
        assertEquals(0.8f, resolved.x, 0.001f)
        assertEquals(0.3f, resolved.y, 0.001f)
    }

    @Test
    fun effectsCatalog_hasAllSixCategoriesAndUniqueIds() {
        val ids = EffectsCatalog.allEffects.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(EffectsCatalog.allEffects.size >= 50)
        EffectCategory.entries.forEach { category ->
            assertTrue("Missing effects in $category", EffectsCatalog.byCategory(category).isNotEmpty())
        }
    }

    @Test
    fun assistantEngine_parsesAnimeAndSunsetBackgroundCommands() {
        val engine = LocalCommandAssistantEngine()
        val anime = engine.interpret("Make this video look like an anime")
        assertNotNull(anime.recipe)
        assertTrue(anime.recipe!!.layersToAdd.any { it.category == EffectCategory.ANIME })

        val bg = engine.interpret("Remove the background and replace it with a sunset")
        assertNotNull(bg.recipe)
        assertEquals(BackgroundMethod.CHROMA_KEY, bg.recipe!!.backgroundToSet?.method)
    }

    @Test
    fun serializer_roundTripsFullProjectState() {
        val serializer = StudioJsonSerializer()
        val original = ProjectState(
            title = "Test Anime Edit",
            videoUri = "file:///tmp/demo.mp4",
            width = 1280,
            height = 720,
            sourceImageWidth = 4032,
            sourceImageHeight = 3024,
            durationMs = 6000L,
            effectLayers = listOf(
                EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("an_transform"), MaskScope.INSIDE),
            ),
            masks = listOf(MaskDefinition(name = "Subject")),
        )
        val json = serializer.encodeProject(original)
        val decoded = serializer.decodeProject(json)
        assertNotNull(decoded)
        assertEquals(original.title, decoded!!.title)
        assertEquals(1, decoded.effectLayers.size)
        assertEquals(4032, decoded.sourceImageWidth)
        assertEquals(3024, decoded.sourceImageHeight)
        assertEquals(MaskScope.INSIDE, decoded.effectLayers.first().maskScope)
        assertEquals(1, decoded.masks.size)
    }

    @Test
    fun hexColorParser_handlesValidAndInvalidHex() {
        val rgb = KeyframeMath.parseHexColorToRgb("#8B5CF6")
        assertEquals(0x8B / 255f, rgb.first, 0.01f)
        assertEquals(0x5C / 255f, rgb.second, 0.01f)
        assertEquals(0xF6 / 255f, rgb.third, 0.01f)

        val fallback = KeyframeMath.parseHexColorToRgb("not-a-color")
        assertTrue(fallback.second > fallback.first)
    }

    @Test
    fun faceInterpolation_interpolatesMidpointAndClampsBounds() {
        assertNull(KeyframeMath.interpolateFace(emptyList(), 500_000L))

        val frames = listOf(
            FaceFrameKey(
                timeUs = 1_000_000L,
                centerX = 0.7f,
                centerY = 0.6f,
                faceWidth = 0.4f,
                faceHeight = 0.5f,
                leftEye = Point2D(0.62f, 0.52f),
                rightEye = Point2D(0.78f, 0.52f),
                nose = Point2D(0.70f, 0.60f),
                mouth = Point2D(0.70f, 0.72f),
                leftCheek = Point2D(0.58f, 0.66f),
                rightCheek = Point2D(0.82f, 0.66f),
                smilingProb = 0.8f,
            ),
            FaceFrameKey(
                timeUs = 0L,
                centerX = 0.3f,
                centerY = 0.4f,
                faceWidth = 0.2f,
                faceHeight = 0.3f,
                leftEye = Point2D(0.22f, 0.32f),
                rightEye = Point2D(0.38f, 0.32f),
                nose = Point2D(0.30f, 0.40f),
                mouth = Point2D(0.30f, 0.52f),
                leftCheek = Point2D(0.18f, 0.46f),
                rightCheek = Point2D(0.42f, 0.46f),
                smilingProb = 0.2f,
            ),
        )

        val before = KeyframeMath.interpolateFace(frames, -100L)!!
        assertEquals(0.3f, before.centerX, 0.001f)

        val after = KeyframeMath.interpolateFace(frames, 2_000_000L)!!
        assertEquals(0.7f, after.centerX, 0.001f)

        val mid = KeyframeMath.interpolateFace(frames, 500_000L)!!
        assertEquals(0.5f, mid.centerX, 0.001f)
        assertEquals(0.5f, mid.centerY, 0.001f)
        assertEquals(0.3f, mid.faceWidth, 0.001f)
        assertEquals(0.4f, mid.faceHeight, 0.001f)
        assertEquals(0.42f, mid.leftEye.x, 0.001f)
        assertEquals(0.58f, mid.rightEye.x, 0.001f)
        assertEquals(0.50f, mid.nose.x, 0.001f)
        assertEquals(0.62f, mid.mouth.y, 0.001f)
        assertEquals(0.5f, mid.smilingProb, 0.001f)
    }

    @Test
    fun findNearestSegMask_returnsClosestOrNullWhenEmpty() {
        assertNull(KeyframeMath.findNearestSegMask(emptyList(), 250_000L))

        val entries = listOf(
            SegmentationFrameEntry(timeUs = 0L, maskPath = "/cache/m0.png"),
            SegmentationFrameEntry(timeUs = 500_000L, maskPath = "/cache/m1.png"),
            SegmentationFrameEntry(timeUs = 1_000_000L, maskPath = "/cache/m2.png"),
        )
        assertEquals("/cache/m0.png", KeyframeMath.findNearestSegMask(entries, 120_000L)?.maskPath)
        assertEquals("/cache/m1.png", KeyframeMath.findNearestSegMask(entries, 480_000L)?.maskPath)
        assertEquals("/cache/m2.png", KeyframeMath.findNearestSegMask(entries, 9_000_000L)?.maskPath)
    }

    @Test
    fun serializer_roundTripsOfflineAiFaceFramesAndSegMasks() {
        val serializer = StudioJsonSerializer()
        val original = ProjectState(
            title = "Offline AI Edit",
            videoUri = "file:///tmp/face.mp4",
            faceFrames = listOf(
                FaceFrameKey(
                    timeUs = 333_000L,
                    centerX = 0.51f,
                    centerY = 0.44f,
                    leftEye = Point2D(0.43f, 0.36f),
                    rightEye = Point2D(0.59f, 0.36f),
                    mouth = Point2D(0.51f, 0.55f),
                    smilingProb = 0.91f,
                ),
            ),
            background = BackgroundConfig(
                method = BackgroundMethod.AI_SEGMENTATION,
                aiThreshold = 0.52f,
                aiFeather = 0.24f,
                segMasks = listOf(
                    SegmentationFrameEntry(timeUs = 0L, maskPath = "/data/seg_masks/p1/seg_00000.png"),
                    SegmentationFrameEntry(timeUs = 333_000L, maskPath = "/data/seg_masks/p1/seg_00001.png"),
                ),
            ),
        )
        val decoded = serializer.decodeProject(serializer.encodeProject(original))
        assertNotNull(decoded)
        assertEquals(1, decoded!!.faceFrames.size)
        assertEquals(333_000L, decoded.faceFrames.first().timeUs)
        assertEquals(0.43f, decoded.faceFrames.first().leftEye.x, 0.001f)
        assertEquals(0.91f, decoded.faceFrames.first().smilingProb, 0.001f)
        assertEquals(BackgroundMethod.AI_SEGMENTATION, decoded.background.method)
        assertEquals(0.52f, decoded.background.aiThreshold, 0.001f)
        assertEquals(2, decoded.background.segMasks.size)
        assertEquals("/data/seg_masks/p1/seg_00001.png", decoded.background.segMasks.last().maskPath)
    }

    @Test
    fun effectsCatalog_mapsFunnyFaceEffectsToDedicatedAiShaders() {
        val expectedMappings = mapOf(
            "ff_big_mouth" to ShaderFamily.FACE_BIG_MOUTH,
            "ff_big_eyes" to ShaderFamily.FACE_BIG_EYES,
            "ff_funny_nose" to ShaderFamily.FACE_FUNNY_NOSE,
            "ff_puffy_cheeks" to ShaderFamily.FACE_PUFFY_CHEEKS,
            "ff_tiny_face" to ShaderFamily.FACE_TINY_FACE,
            "ff_wide_smile" to ShaderFamily.FACE_WIDE_SMILE,
            "ff_alien_face" to ShaderFamily.FACE_ALIEN,
        )
        expectedMappings.forEach { (id, family) ->
            val def = EffectsCatalog.byId[id]
            assertNotNull("Missing effect $id", def)
            assertEquals("Wrong shader family for $id", family, def!!.shaderFamily)
            assertTrue("Shader code must be in 29..35 for $id", def.shaderFamily.shaderCode in 29..35)
        }
    }
}
