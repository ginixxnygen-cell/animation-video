package com.example.aiassistant

import com.example.core.BackgroundConfig
import com.example.core.BackgroundMethod
import com.example.core.BackgroundReplacementType
import com.example.core.BaseAdjustments
import com.example.core.EffectLayer
import com.example.core.MaskDefinition
import com.example.core.MaskScope
import com.example.core.MaskShape
import com.example.effectsengine.EffectsCatalog

data class OptionalModelSpec(
    val id: String,
    val title: String,
    val purpose: String,
    val approxSizeMb: Int,
    val installed: Boolean = false,
    val formatNote: String = "Weights only (not yet bundled)",
)

data class EditRecipe(
    val summary: String,
    val explanation: String,
    val layersToAdd: List<EffectLayer> = emptyList(),
    val adjustmentDelta: BaseAdjustments? = null,
    val maskToCreate: MaskDefinition? = null,
    val backgroundToSet: BackgroundConfig? = null,
)

data class AssistantMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val recipe: EditRecipe? = null,
    val recipeApplied: Boolean = false,
)

interface AssistantModelProvider {
    val engineName: String
    fun interpret(prompt: String): AssistantMessage
}

/**
 * Modular local natural-language editing command engine.
 * Translates plain-English requests into real, executable EffectLayer / Mask / Adjustment / Background recipes
 * completely offline with zero cloud API keys or subscriptions.
 */
class LocalCommandAssistantEngine : AssistantModelProvider {

    override val engineName: String = "Local Command Engine (Offline)"

    val optionalModels: List<OptionalModelSpec> = listOf(
        OptionalModelSpec(
            id = "cv_face_landmarks",
            title = "Face Detection & Landmarks (ML Kit)",
            purpose = "Bundled offline model powering eyes, mouth, nose, cheeks & face warps",
            approxSizeMb = 4,
            installed = true,
            formatNote = "Bundled offline inside APK",
        ),
        OptionalModelSpec(
            id = "cv_subject_seg",
            title = "Subject Segmentation (ML Kit)",
            purpose = "Bundled offline selfie/person cutout with no green screen required",
            approxSizeMb = 5,
            installed = true,
            formatNote = "Bundled offline inside APK",
        ),
        OptionalModelSpec(
            id = "llm_litert_compact",
            title = "Offline Editing LLM (LiteRT)",
            purpose = "Optional future model for open-ended conversational guidance",
            approxSizeMb = 620,
            installed = false,
            formatNote = "Future downloadable weights only",
        ),
    )

    override fun interpret(prompt: String): AssistantMessage {
        val lower = prompt.lowercase()
        val layers = mutableListOf<EffectLayer>()
        var adj: BaseAdjustments? = null
        var mask: MaskDefinition? = null
        var bg: BackgroundConfig? = null
        val notes = mutableListOf<String>()

        if ("anime" in lower || "manga" in lower || "cel" in lower || "cartoon" in lower) {
            layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("an_transform")))
            if ("manga" in lower) {
                layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("an_manga")).copy(intensity = 0.55f))
                notes.add("Added Anime Transformation + Manga Outlines.")
            } else {
                layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("an_lighting")).copy(intensity = 0.45f))
                notes.add("Added Anime Transformation + Anime Lighting.")
            }
        }

        if ("mouth" in lower || "big mouth" in lower) {
            mask = MaskDefinition(name = "Mouth Region Mask", shape = MaskShape.ELLIPSE, feather = 0.25f)
            layers.add(
                EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("ff_big_mouth"), MaskScope.INSIDE)
                    .copy(maskId = mask.id),
            )
            notes.add("Prepared Big Mouth bulge warp with a movable Ellipse mask. Position the mask over the mouth or track it in Motion Tracking (automatic face landmarks require the optional Face Landmark model).")
        }

        if ("eye" in lower || "eyes" in lower) {
            mask = MaskDefinition(name = "Eyes Mask", shape = MaskShape.ELLIPSE, feather = 0.28f)
            val effectId = if ("glow" in lower) "cl_glow" else "ff_big_eyes"
            layers.add(
                EffectsCatalog.createLayer(EffectsCatalog.byId.getValue(effectId), MaskScope.INSIDE)
                    .copy(maskId = mask.id),
            )
            notes.add("Added ${EffectsCatalog.byId.getValue(effectId).name} scoped inside a new Eyes Mask. Position & track it from Masking Studio or Motion Tracking.")
        }

        if ("background" in lower || "green screen" in lower || "chroma" in lower || "sunset" in lower) {
            val isSunset = "sunset" in lower
            bg = BackgroundConfig(
                method = BackgroundMethod.CHROMA_KEY,
                replacementType = BackgroundReplacementType.GRADIENT,
                gradientStartHex = if (isSunset) "#7C2D12" else "#120A2A",
                gradientEndHex = if (isSunset) "#C084FC" else "#6D28D9",
            )
            notes.add(
                if (isSunset) {
                    "Configured Chroma Key background removal with a warm sunset-violet gradient. Open Background Removal to fine-tune key color & tolerance (AI auto-segmentation without green screen is an optional future model)."
                } else {
                    "Enabled Chroma Key background removal with a studio purple gradient replacement."
                },
            )
        }

        if ("dark" in lower || "cinematic" in lower || "purple" in lower || "moody" in lower) {
            adj = BaseAdjustments(
                brightness = if ("dark" in lower) -0.18f else -0.05f,
                contrast = 0.24f,
                saturation = 0.14f,
                vignette = 0.42f,
            )
            layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("cl_cinematic")).copy(intensity = 0.8f))
            if ("glow" in lower || "atmosphere" in lower || "purple" in lower) {
                layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("cl_glow")).copy(intensity = 0.42f))
            }
            notes.add("Applied deep purple Cinematic Grade, contrast lift, and soft vignette.")
        }

        if ("neon" in lower || "cyber" in lower || "glitch" in lower) {
            layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("cl_neon")))
            if ("glitch" in lower) {
                layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("ar_glitch")).copy(intensity = 0.45f))
            }
            notes.add("Configured Neon violet look" + if ("glitch" in lower) " with RGB Glitch." else ".")
        }

        if ("pixel" in lower || "retro" in lower) {
            layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("ar_pixel")))
            notes.add("Added Pixel Art mosaic quantization layer.")
        }

        if ("comic" in lower || "halftone" in lower) {
            layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("cm_comic_book")))
            notes.add("Added Comic Book halftone and outline layer.")
        }

        if ("vintage" in lower || "film" in lower) {
            layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("cl_vintage")))
            layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("ar_noise")).copy(intensity = 0.28f))
            notes.add("Added Vintage film curve with subtle animated grain.")
        }

        if ("black and white" in lower || "mono" in lower || "noir" in lower) {
            layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue("cl_mono")))
            notes.add("Added high-contrast Monochrome layer.")
        }

        if ("swirl" in lower || "warp" in lower || "ripple" in lower) {
            val id = when {
                "swirl" in lower -> "ds_swirl"
                "ripple" in lower -> "ds_ripple"
                else -> "ds_warp"
            }
            layers.add(EffectsCatalog.createLayer(EffectsCatalog.byId.getValue(id)))
            notes.add("Added ${EffectsCatalog.byId.getValue(id).name} distortion layer.")
        }

        if (layers.isEmpty() && adj == null && bg == null) {
            return AssistantMessage(
                isUser = false,
                text = "I'm running on the offline Local Command Engine. Try concrete editing instructions like:\n• \"Make this video look like an anime\"\n• \"Make it darker with a cinematic purple atmosphere\"\n• \"Make the person's mouth bigger\"\n• \"Add glowing eyes mask\"\n• \"Remove background and replace with sunset\"\n• \"Cyber neon glitch look\"",
            )
        }

        val recipe = EditRecipe(
            summary = buildList {
                if (layers.isNotEmpty()) add("${layers.size} effect layer${if (layers.size > 1) "s" else ""}")
                if (mask != null) add("1 mask")
                if (adj != null) add("color grade")
                if (bg != null) add("background removal")
            }.joinToString(" + "),
            explanation = notes.joinToString(" "),
            layersToAdd = layers,
            adjustmentDelta = adj,
            maskToCreate = mask,
            backgroundToSet = bg,
        )

        return AssistantMessage(
            isUser = false,
            text = "Ready to apply: ${recipe.summary}. Tap \"Apply to Project\" below to add these real GPU layers to your active edit.",
            recipe = recipe,
        )
    }
}
