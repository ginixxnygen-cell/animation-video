package com.example.effectsengine

import com.example.core.EffectCategory
import com.example.core.EffectLayer
import com.example.core.EngineSupportStatus
import com.example.core.MaskScope

enum class ShaderFamily(val shaderCode: Int) {
    ANIME_CEL(1),
    MANGA_OUTLINE(2),
    COMIC_HALFTONE(3),
    INK_SKETCH(4),
    POSTERIZE(5),
    SWIRL(6),
    BULGE(7),
    PINCH(8),
    RIPPLE(9),
    WAVE(10),
    STRETCH(11),
    CINEMATIC_GRADE(12),
    NEON_VIOLET(13),
    VINTAGE(14),
    MONOCHROME(15),
    DUOTONE(16),
    COLOR_SEPARATION(17),
    GLOW_BLOOM(18),
    HDR_BOOST(19),
    PIXEL_ART(20),
    DREAM_BLUR(21),
    GLITCH(22),
    DIGITAL_NOISE(23),
    OIL_PAINT(24),
    GLASS_WARP(25),
    SELECTIVE_VIOLET(26),
    CONTRAST_BOOST(27),
    MOTION_STREAK(28),
    FACE_BIG_MOUTH(29),
    FACE_BIG_EYES(30),
    FACE_FUNNY_NOSE(31),
    FACE_PUFFY_CHEEKS(32),
    FACE_TINY_FACE(33),
    FACE_WIDE_SMILE(34),
    FACE_ALIEN(35),
}

data class EffectDefinition(
    val id: String,
    val name: String,
    val category: EffectCategory,
    val shortDescription: String,
    val shaderFamily: ShaderFamily,
    val defaultIntensity: Float = 0.72f,
    val defaultParamA: Float = 0.5f,
    val defaultParamB: Float = 0.5f,
    val paramALabel: String = "Strength",
    val paramBLabel: String = "Scale",
    val supportStatus: EngineSupportStatus = EngineSupportStatus.GPU_REALTIME,
    val accentHex: Long = 0xFF8B5CF6,
)

data class BuiltInPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val layers: () -> List<EffectLayer>,
)

object EffectsCatalog {

    val allEffects: List<EffectDefinition> = listOf(
        // A. Funny Face Effects (powered by offline ML Kit face landmarks + multi-anchor GPU warps)
        EffectDefinition("ff_big_mouth", "Big Mouth", EffectCategory.FUNNY_FACE, "Enlarges detected mouth anchored by offline face AI", ShaderFamily.FACE_BIG_MOUTH, 0.85f, 0.65f, 0.5f, "Bulge", "Radius", EngineSupportStatus.FACE_MODEL_OPTIONAL, 0xFFF472B6),
        EffectDefinition("ff_big_eyes", "Big Eyes", EffectCategory.FUNNY_FACE, "Twin radial magnification on left & right eyes", ShaderFamily.FACE_BIG_EYES, 0.78f, 0.62f, 0.5f, "Size", "Softness", EngineSupportStatus.FACE_MODEL_OPTIONAL, 0xFFA78BFA),
        EffectDefinition("ff_tiny_face", "Tiny Face", EffectCategory.FUNNY_FACE, "Pinches detected face center inward comedically", ShaderFamily.FACE_TINY_FACE, 0.82f, 0.6f, 0.5f, "Pinch", "Radius", EngineSupportStatus.FACE_MODEL_OPTIONAL, 0xFF818CF8),
        EffectDefinition("ff_puffy_cheeks", "Puffy Cheeks", EffectCategory.FUNNY_FACE, "Twin outward puff warp on left & right cheeks", ShaderFamily.FACE_PUFFY_CHEEKS, 0.76f, 0.7f, 0.55f, "Puff", "Spread", EngineSupportStatus.FACE_MODEL_OPTIONAL, 0xFFFB7185),
        EffectDefinition("ff_alien_face", "Alien Face", EffectCategory.FUNNY_FACE, "Tall brow expansion & tapered chin on detected face", ShaderFamily.FACE_ALIEN, 0.84f, 0.7f, 0.5f, "Warp", "Narrow", EngineSupportStatus.FACE_MODEL_OPTIONAL, 0xFF34D399),
        EffectDefinition("ff_face_stretch", "Face Stretch", EffectCategory.FUNNY_FACE, "Elongates detected face region vertically", ShaderFamily.STRETCH, 0.75f, 0.65f, 0.4f, "Stretch", "Axis", EngineSupportStatus.FACE_MODEL_OPTIONAL, 0xFFC084FC),
        EffectDefinition("ff_face_warp", "Face Warp", EffectCategory.FUNNY_FACE, "Twisted swirl warp centered on detected face", ShaderFamily.SWIRL, 0.65f, 0.55f, 0.5f, "Twist", "Radius", EngineSupportStatus.FACE_MODEL_OPTIONAL, 0xFF8B5CF6),
        EffectDefinition("ff_funny_nose", "Funny Nose", EffectCategory.FUNNY_FACE, "Focused round lens bulge centered on nose tip", ShaderFamily.FACE_FUNNY_NOSE, 0.88f, 0.65f, 0.5f, "Size", "Focus", EngineSupportStatus.FACE_MODEL_OPTIONAL, 0xFFFBBF24),
        EffectDefinition("ff_wide_smile", "Wide Smile", EffectCategory.FUNNY_FACE, "Elastic horizontal grin pull centered on mouth", ShaderFamily.FACE_WIDE_SMILE, 0.78f, 0.62f, 0.5f, "Width", "Curve", EngineSupportStatus.FACE_MODEL_OPTIONAL, 0xFFEC4899),
        EffectDefinition("ff_face_distortion", "Face Distortion", EffectCategory.FUNNY_FACE, "Animated liquid ripple centered on detected face", ShaderFamily.RIPPLE, 0.72f, 0.6f, 0.5f, "Ripple", "Speed", EngineSupportStatus.FACE_MODEL_OPTIONAL, 0xFF9333EA),

        // B. Anime Effects
        EffectDefinition("an_transform", "Anime Transformation", EffectCategory.ANIME, "Cel color bands with crisp dark ink edges", ShaderFamily.ANIME_CEL, 0.85f, 0.62f, 0.6f, "Ink Edge", "Bands", accentHex = 0xFF8B5CF6),
        EffectDefinition("an_shading", "Anime Shading", EffectCategory.ANIME, "Smooth stepped cel shadows & highlights", ShaderFamily.ANIME_CEL, 0.7f, 0.38f, 0.52f, "Outline", "Levels", accentHex = 0xFFA78BFA),
        EffectDefinition("an_cel_shading", "Cel Shading", EffectCategory.ANIME, "Hard graphic shading tones for animation look", ShaderFamily.POSTERIZE, 0.78f, 0.45f, 0.5f, "Steps", "Softness", accentHex = 0xFF7C3AED),
        EffectDefinition("an_manga", "Manga Outlines", EffectCategory.ANIME, "High-contrast monochrome ink lineart", ShaderFamily.MANGA_OUTLINE, 0.9f, 0.7f, 0.55f, "Threshold", "Weight", accentHex = 0xFFE2E8F0),
        EffectDefinition("an_coloring", "Anime Colouring", EffectCategory.ANIME, "Vibrant pastel-boosted anime palette", ShaderFamily.HDR_BOOST, 0.72f, 0.68f, 0.45f, "Vivid", "Glow", accentHex = 0xFFC084FC),
        EffectDefinition("an_comic_anime", "Comic Anime", EffectCategory.ANIME, "Hybrid cel shading with stylized halftone grain", ShaderFamily.COMIC_HALFTONE, 0.76f, 0.55f, 0.6f, "Dots", "Ink", accentHex = 0xFF6366F1),
        EffectDefinition("an_skin", "Stylised Skin", EffectCategory.ANIME, "Soft luminous smoothing with subtle cel tone", ShaderFamily.DREAM_BLUR, 0.55f, 0.45f, 0.5f, "Smooth", "Bloom", accentHex = 0xFFF0ABFC),
        EffectDefinition("an_lighting", "Anime Lighting", EffectCategory.ANIME, "Atmospheric purple-lavender rim bloom", ShaderFamily.GLOW_BLOOM, 0.68f, 0.5f, 0.65f, "Threshold", "Radius", accentHex = 0xFFA78BFA),

        // C. Comic and Cartoon Effects
        EffectDefinition("cm_comic_book", "Comic Book", EffectCategory.COMIC, "Halftone dot shading with bold comic outlines", ShaderFamily.COMIC_HALFTONE, 0.85f, 0.6f, 0.62f, "Halftone", "Edge", accentHex = 0xFFF59E0B),
        EffectDefinition("cm_pop_art", "Pop Art", EffectCategory.COMIC, "Saturated posterized violet & amber contrast", ShaderFamily.DUOTONE, 0.82f, 0.6f, 0.7f, "Contrast", "Split", accentHex = 0xFFEC4899),
        EffectDefinition("cm_ink_drawing", "Ink Drawing", EffectCategory.COMIC, "Fine black ink contour rendering", ShaderFamily.INK_SKETCH, 0.88f, 0.65f, 0.5f, "Detail", "Contrast", accentHex = 0xFFCBD5E1),
        EffectDefinition("cm_sketch", "Sketch", EffectCategory.COMIC, "Graphite-style directional edge sketch", ShaderFamily.INK_SKETCH, 0.72f, 0.4f, 0.42f, "Stroke", "Paper", accentHex = 0xFF94A3B8),
        EffectDefinition("cm_halftone", "Halftone", EffectCategory.COMIC, "Classic print dot screen pattern", ShaderFamily.COMIC_HALFTONE, 0.75f, 0.78f, 0.35f, "Dot Size", "Contrast", accentHex = 0xFF8B5CF6),
        EffectDefinition("cm_cartoon", "Cartoon", EffectCategory.COMIC, "Quantized vibrant fills with smooth ink lines", ShaderFamily.ANIME_CEL, 0.8f, 0.55f, 0.45f, "Line", "Flatten", accentHex = 0xFF38BDF8),
        EffectDefinition("cm_posterise", "Posterisation", EffectCategory.COMIC, "Bold stepped tonal color reduction", ShaderFamily.POSTERIZE, 0.85f, 0.35f, 0.5f, "Bands", "Balance", accentHex = 0xFFA855F7),
        EffectDefinition("cm_outline", "Outline Enhancement", EffectCategory.COMIC, "Crisp Sobel contour reinforcement over video", ShaderFamily.MANGA_OUTLINE, 0.62f, 0.5f, 0.5f, "Edge", "Blend", accentHex = 0xFFDDD6FE),

        // D. Distortion Effects
        EffectDefinition("ds_swirl", "Swirl", EffectCategory.DISTORTION, "Smooth radial vortex twist around target point", ShaderFamily.SWIRL, 0.75f, 0.6f, 0.55f, "Angle", "Radius", accentHex = 0xFF8B5CF6),
        EffectDefinition("ds_warp", "Warp", EffectCategory.DISTORTION, "Fluid organic UV bend distortion", ShaderFamily.GLASS_WARP, 0.7f, 0.55f, 0.5f, "Warp", "Frequency", accentHex = 0xFF7C3AED),
        EffectDefinition("ds_stretch", "Stretch", EffectCategory.DISTORTION, "Elastic horizontal or vertical pull", ShaderFamily.STRETCH, 0.72f, 0.62f, 0.5f, "Amount", "Axis", accentHex = 0xFFA78BFA),
        EffectDefinition("ds_ripple", "Ripple", EffectCategory.DISTORTION, "Concentric animated water waves", ShaderFamily.RIPPLE, 0.75f, 0.55f, 0.6f, "Strength", "Speed", accentHex = 0xFF38BDF8),
        EffectDefinition("ds_liquid", "Liquid Distortion", EffectCategory.DISTORTION, "Flowing harmonic melt across the frame", ShaderFamily.WAVE, 0.78f, 0.6f, 0.65f, "Flow", "Scale", accentHex = 0xFF6366F1),
        EffectDefinition("ds_bulge", "Bulge", EffectCategory.DISTORTION, "Convex fisheye lens expansion", ShaderFamily.BULGE, 0.72f, 0.58f, 0.52f, "Power", "Radius", accentHex = 0xFFC084FC),
        EffectDefinition("ds_pinch", "Pinch", EffectCategory.DISTORTION, "Concave inward focal compression", ShaderFamily.PINCH, 0.72f, 0.55f, 0.52f, "Power", "Radius", accentHex = 0xFF818CF8),
        EffectDefinition("ds_wave", "Wave", EffectCategory.DISTORTION, "Rhythmic sine-wave scanline motion", ShaderFamily.WAVE, 0.68f, 0.48f, 0.5f, "Amp", "Freq", accentHex = 0xFFA855F7),
        EffectDefinition("ds_perspective", "Perspective Distortion", EffectCategory.DISTORTION, "Subtle stylized lens tilt & zoom stretch", ShaderFamily.STRETCH, 0.6f, 0.35f, 0.62f, "Tilt", "Stretch", accentHex = 0xFF9333EA),

        // E. Colour Effects
        EffectDefinition("cl_cinematic", "Cinematic Grade", EffectCategory.COLOUR, "Deep obsidian shadows & lavender-violet highlights", ShaderFamily.CINEMATIC_GRADE, 0.8f, 0.55f, 0.62f, "Mood", "Contrast", accentHex = 0xFF8B5CF6),
        EffectDefinition("cl_neon", "Neon", EffectCategory.COLOUR, "Electric violet & magenta night luminescence", ShaderFamily.NEON_VIOLET, 0.82f, 0.68f, 0.65f, "Glow", "Boost", accentHex = 0xFFD946EF),
        EffectDefinition("cl_vintage", "Vintage", EffectCategory.COLOUR, "Warm faded film stock tone curve", ShaderFamily.VINTAGE, 0.75f, 0.58f, 0.45f, "Fade", "Warmth", accentHex = 0xFFF59E0B),
        EffectDefinition("cl_mono", "Monochrome", EffectCategory.COLOUR, "Rich theatrical silver-black contrast", ShaderFamily.MONOCHROME, 1.0f, 0.55f, 0.5f, "Contrast", "Tint", accentHex = 0xFF94A3B8),
        EffectDefinition("cl_duotone", "Duotone", EffectCategory.COLOUR, "Deep indigo shadows mapped to bright lavender", ShaderFamily.DUOTONE, 0.85f, 0.52f, 0.6f, "Balance", "Contrast", accentHex = 0xFFA78BFA),
        EffectDefinition("cl_separation", "Colour Separation", EffectCategory.COLOUR, "Crisp RGB chromatic channel split", ShaderFamily.COLOR_SEPARATION, 0.65f, 0.55f, 0.5f, "Offset", "Angle", accentHex = 0xFF38BDF8),
        EffectDefinition("cl_selective", "Selective Colour", EffectCategory.COLOUR, "Isolates vivid violet/purple hues against muted scene", ShaderFamily.SELECTIVE_VIOLET, 0.85f, 0.5f, 0.5f, "Range", "Softness", accentHex = 0xFF8B5CF6),
        EffectDefinition("cl_contrast", "Contrast Enhancement", EffectCategory.COLOUR, "Adaptive S-curve punch without crushing blacks", ShaderFamily.CONTRAST_BOOST, 0.75f, 0.6f, 0.5f, "Punch", "Lift", accentHex = 0xFF60A5FA),
        EffectDefinition("cl_glow", "Glow", EffectCategory.COLOUR, "Soft radiant highlight bloom", ShaderFamily.GLOW_BLOOM, 0.72f, 0.55f, 0.65f, "Threshold", "Spread", accentHex = 0xFFC4B5FD),
        EffectDefinition("cl_hdr", "HDR-Style Boost", EffectCategory.COLOUR, "Vibrant dynamic contrast & clarity enhancement", ShaderFamily.HDR_BOOST, 0.75f, 0.58f, 0.58f, "Clarity", "Color", accentHex = 0xFFA855F7),

        // F. Artistic Effects
        EffectDefinition("ar_oil", "Oil Painting", EffectCategory.ARTISTIC, "Painterly smoothed color blocks with brushwork", ShaderFamily.OIL_PAINT, 0.8f, 0.6f, 0.55f, "Brush", "Richness", accentHex = 0xFFF97316),
        EffectDefinition("ar_watercolor", "Watercolour", EffectCategory.ARTISTIC, "Soft bled pigments with translucent highlights", ShaderFamily.DREAM_BLUR, 0.72f, 0.62f, 0.5f, "Wash", "Pigment", accentHex = 0xFF67E8F9),
        EffectDefinition("ar_pencil", "Pencil Drawing", EffectCategory.ARTISTIC, "Tactile shaded pencil contour texture", ShaderFamily.INK_SKETCH, 0.82f, 0.5f, 0.45f, "Shade", "Grain", accentHex = 0xFFCBD5E1),
        EffectDefinition("ar_glass", "Glass Effect", EffectCategory.ARTISTIC, "Refracted prism distortion texture", ShaderFamily.GLASS_WARP, 0.74f, 0.62f, 0.55f, "Refract", "Cells", accentHex = 0xFFA5B4FC),
        EffectDefinition("ar_pixel", "Pixel Art", EffectCategory.ARTISTIC, "Retro quantized mosaic blocks", ShaderFamily.PIXEL_ART, 0.78f, 0.58f, 0.5f, "Block Size", "Palette", accentHex = 0xFF34D399),
        EffectDefinition("ar_dream", "Dream Effect", EffectCategory.ARTISTIC, "Hazy luminous diffusion for soft cinematic glow", ShaderFamily.DREAM_BLUR, 0.76f, 0.58f, 0.62f, "Haze", "Bloom", accentHex = 0xFFE879F9),
        EffectDefinition("ar_motion_blur", "Motion Blur", EffectCategory.ARTISTIC, "Directional kinetic trail blur", ShaderFamily.MOTION_STREAK, 0.68f, 0.55f, 0.5f, "Length", "Angle", accentHex = 0xFF818CF8),
        EffectDefinition("ar_glitch", "Glitch", EffectCategory.ARTISTIC, "Scanline tearing & RGB digital interference", ShaderFamily.GLITCH, 0.75f, 0.65f, 0.55f, "Glitch", "Speed", accentHex = 0xFFF43F5E),
        EffectDefinition("ar_noise", "Digital Noise", EffectCategory.ARTISTIC, "Procedural animated film grain texture", ShaderFamily.DIGITAL_NOISE, 0.55f, 0.5f, 0.5f, "Grain", "Size", accentHex = 0xFFA1A1B5),
    )

    val byId: Map<String, EffectDefinition> = allEffects.associateBy { it.id }

    fun byCategory(category: EffectCategory): List<EffectDefinition> =
        allEffects.filter { it.category == category }

    fun createLayer(definition: EffectDefinition, scope: MaskScope = MaskScope.GLOBAL): EffectLayer =
        EffectLayer(
            effectId = definition.id,
            displayName = definition.name,
            category = definition.category,
            enabled = true,
            intensity = definition.defaultIntensity,
            paramA = definition.defaultParamA,
            paramB = definition.defaultParamB,
            maskScope = scope,
        )

    val builtInPresets: List<BuiltInPreset> = listOf(
        BuiltInPreset(
            id = "preset_anime_studio",
            name = "Anime Studio",
            subtitle = "Cel shading + glow rim",
            layers = {
                listOf(
                    createLayer(byId.getValue("an_transform")),
                    createLayer(byId.getValue("an_lighting")).copy(intensity = 0.45f),
                )
            },
        ),
        BuiltInPreset(
            id = "preset_violet_cinema",
            name = "Violet Cinema",
            subtitle = "Deep purple grade + soft bloom",
            layers = {
                listOf(
                    createLayer(byId.getValue("cl_cinematic")),
                    createLayer(byId.getValue("cl_glow")).copy(intensity = 0.4f),
                    createLayer(byId.getValue("ar_noise")).copy(intensity = 0.22f),
                )
            },
        ),
        BuiltInPreset(
            id = "preset_neon_glitch",
            name = "Cyber Glitch",
            subtitle = "Neon violet + RGB split + glitch",
            layers = {
                listOf(
                    createLayer(byId.getValue("cl_neon")),
                    createLayer(byId.getValue("cl_separation")).copy(intensity = 0.45f),
                    createLayer(byId.getValue("ar_glitch")).copy(intensity = 0.35f),
                )
            },
        ),
        BuiltInPreset(
            id = "preset_comic_panel",
            name = "Comic Panel",
            subtitle = "Halftone dots + bold ink contours",
            layers = {
                listOf(
                    createLayer(byId.getValue("cm_comic_book")),
                    createLayer(byId.getValue("cm_outline")).copy(intensity = 0.5f),
                )
            },
        ),
    )
}
