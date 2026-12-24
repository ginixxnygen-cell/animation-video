# AnimationRenderer — Video Editing & Visual Transformation Studio

AnimationRenderer is a modern, commercial-grade Android video editing and visual effects studio built on a **real, shared Media3 + OpenGL ES rendering pipeline** so previewed stacked effects, per-layer masks, and tracking curves match exported MP4s. It pairs deep visual transformation tools with a calm, uncluttered **dark-purple studio interface** and grows cleanly across a progressive 10-stage roadmap.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> **Progressive Delivery Gate (Matching Section 15)**: Rather than attempting all 10 advanced subsystems in a single giant code drop, the first build will deliver a rock-solid **Stage 1 & Stage 2 Foundation** (all 10 polished destinations, custom bundled dark-purple artwork, full working navigation, zero-permission Photo Picker video import, Room project persistence, and interactive playback-ready scaffolds), with clear status labels on features scheduled for Stages 3–9—never fake mockups pretending to run AI or rendering. Upon approval, let me know if you want **Stage 1–2 Foundation first** *(recommended)* or **Stage 1–4** bundled together.

- **Confirmed Visual Identity — Dark Purple & Violet Studio**: Switched completely from the previous cyan draft to your exact palette (`#0D0D16` background, `#131321` secondary, `#191827` cards, `#8B5CF6` primary purple, `#A78BFA` lavender accent, `#FFFFFF` primary text, `#A1A1B5` secondary text).
- **Confirmed Structure — 10 Destinations, 4 Bottom Tabs**: Bottom navigation stays focused on `Home`, `Effects`, `Projects`, and `Settings`. The other 6 workspaces (`Video Editor`, `AI Assistant`, `Masking Studio`, `Motion Tracking`, `Background Removal`, and `Export Studio`) launch naturally from Home feature cards, Effects selections, and Editor actions.
- **Confirmed Honest Engine Strategy**: Effects, masks, tracking, chroma key, and export will run natively on GPU/on-device via Media3 `1.11.1` and OpenGL ES. Heavy optional AI models (LLM assistant weights, face mesh, subject segmentation) are designed as **modular, downloadable future extensions** (data/model weights only—no executable dynamic code downloads) so the base APK stays lean and works completely offline without mandatory cloud subscriptions.
- **Confirmed Zero-Permission Privacy**: Uses Android Photo Picker (`PickVisualMedia`) for video/background image selection and `MediaStore` (`IS_PENDING`) for saving exports—requiring zero broad storage permissions, no ads, and no forced login.
- **Recommended Modularity Path**: Cleanly isolate every engine boundary (`core`, `core-ui`, `navigation`, `project-manager`, `media-engine`, `effects-engine`, `mask-engine`, `tracking-engine`, `background-removal`, `ai-assistant`, `export-engine`, `data-storage`) as strict, decoupled packages inside the single `:app` module first for fast, reliable incremental builds. Once the foundation stabilizes, any package can be promoted into its own Gradle subproject without rewriting dependent code.

---

## 1. Overview & Core Concept

- **What It Does**: Empowers users to import ordinary videos, browse 6 curated effect categories, stack and reorder GPU-accelerated visual layers, isolate subjects with per-layer frame-by-frame masks, track moving objects or faces, replace backgrounds, configure edits via natural-language assistant commands, and export frame-accurate MP4 videos matching the live preview.
- **Target Audience / Persona**: Mobile creators, editors, and visual storytellers seeking CapCut/TikTok-style creative transformations combined with pro-grade masking, tracking, and layer control—without a cluttered, intimidating interface.
- **Key Value**: One unified mobile creative studio where simplicity sits on top of real GPU rendering, genuine local persistence, and modular expandability.

---

## 2. User Experience & Visual Design

### Application Structure (10 Destinations)

- **Main Bottom Navigation (4 Tabs)**
  1. **Home**: Brand header (*ANIMATIONRENDERER* + *"Transform ordinary videos into extraordinary visuals."*), prominent **Import Video** hero card, **Recent Projects** horizontal carousel, and 7 visual **Feature Cards** linking directly to `Video Editor`, `Effects Library`, `AI Assistant`, `Background Removal`, `Masking Studio`, `Motion Tracking`, and `Export Studio`.
  2. **Effects**: Searchable, category-filtered **Effects Library** covering all 6 requested categories — **Funny Face** (Big Mouth, Big Eyes, Tiny Face, Puffy Cheeks, Alien Face, Face Stretch, Face Warp, Funny Nose, Wide Smile, Face Distortion), **Anime** (Anime Transformation, Anime Shading, Cel Shading, Manga Outlines, Anime Colouring, Comic Anime, Stylised Skin, Anime Lighting), **Comic & Cartoon** (Comic Book, Pop Art, Ink Drawing, Sketch, Halftone, Cartoon, Posterisation, Outline Enhancement), **Distortion** (Swirl, Warp, Stretch, Ripple, Liquid Distortion, Bulge, Pinch, Wave, Perspective Distortion), **Colour** (Cinematic Grade, Neon, Vintage, Monochrome, Duotone, Colour Separation, Selective Colour, Contrast Boost, Glow, HDR-Style), and **Artistic** (Oil Painting, Watercolour, Pencil Drawing, Glass Effect, Pixel Art, Dream Effect, Motion Blur, Glitch, Digital Noise). Browsing never auto-applies effects; tapping selects intentionally with actions to *Add to Project*, *Configure*, or *Save Preset*.
  3. **Projects**: Local project library with rich thumbnails, duration/resolution metadata, last-edited timestamps, editing state indicators, and full **Create, Open, Rename, Duplicate, Delete, and Resume** actions.
  4. **Settings**: Theme/appearance (dark-purple default), preview quality tier, default export resolution/FPS/quality, storage & cache usage with clear-cache action, **Optional AI Models** manager (modular offline download status & size info), performance controls, and *About AnimationRenderer*.

- **Dedicated Workspaces (6 Full Destinations)**
  5. **Video Editor**: Real Media3 preview stage, play/pause/seek/frame-step controls, undo/redo stack, multi-layer timeline scrubber (video, audio, effect layers, trim/split markers, keyframe diamonds, zoom), expandable basic controls (trim, split, crop, rotate, flip, speed, volume, audio extraction, exposure/contrast/brightness/saturation/temperature), stacked effect layer inspector (reorder, toggle visibility, intensity, duplicate, remove, attach mask), and direct **Export** button.
  6. **AI Assistant**: Command-driven workspace accepting natural-language instructions (e.g., *"Make this video look like an anime"*, *"Darker cinematic purple atmosphere"*, *"Make the mouth bigger"*, *"Remove background and replace with sunset"*) and translating them into structured editing recipes that apply directly to the active project via a clean preview-and-apply card. Includes quick prompt chips, workflow explanations, preset suggestions, and transparent labeling of the **Built-in Local Command Engine** vs. optional future offline LiteRT/LLM weights.
  7. **Masking Studio**: Full-bleed video canvas with direct-manipulation masking overlays and progressive controls: **Ellipse, Rectangle, Polygon, Freehand, Bezier Path, Brush, and Eraser** tools (plus an honestly labeled *Auto Subject* slot awaiting Stage 8 segmentation model), sliders for **Feather, Opacity, Expand/Contract, Edge Softness, Intensity**, **Invert** toggle, selection visibility toggle, per-layer mask assignment, and frame-by-frame keyframe interpolation controls.
  8. **Motion Tracking**: Focused tracking stage supporting **Point, Object, Mask, and Manual Correction** modes (plus an honestly labeled *Face Landmark* slot for optional future face-mesh weights), controls for Start/Pause/Stop/Recalculate, live confidence readout, tracking-point overlay toggle, frame stepping, and one-tap **Attach Track to Mask / Effect Layer**.
  9. **Background Removal**: Interactive subject isolation studio with working **Chroma Key / Green Screen** and **Manual Mask Cutout** modes (plus modular slot for future *AI Subject Segmentation*), background replacement picker (**Solid Color, Gradient, Image via Photo Picker, Video Clip, or Transparent Checkerboard preview**), edge feather/spill suppression sliders, and live composite preview.
  10. **Export Studio**: Output settings for **MP4** container, resolution (**480p, 720p, 1080p, 1440p, 4K** gated by device codec capabilities), frame rate (**24, 25, 30, 50, 60 FPS**), bitrate/quality presets, custom file naming, destination (`Movies/AnimationRenderer`), live `Transformer` progress %, status message, ETA, Cancel button, completion notification, and post-export **Open, Share, Save Copy, and Return to Editor** actions.

### Visual Identity & Theme

- **Aesthetic Direction**: **Luxury Dark Digital Studio** — calm, precise, clutter-free dark canvas where purple/violet accents illuminate active controls and video content remains the unmistakable hero.
- **Color Palette** (strictly mapped through `MaterialTheme.colorScheme` semantic tokens):
  - Main Background: `#0D0D16`
  - Secondary Background / Nav Surface: `#131321`
  - Card & Sheet Surface: `#191827`
  - Primary Purple Accent: `#8B5CF6`
  - Secondary Lavender Highlight: `#A78BFA`
  - Primary Text: `#FFFFFF`
  - Secondary Text: `#A1A1B5`
  - Subtle Borders / Dividers: `#2A2742`
  - Semantic Status: Success `#34D399`, Warning `#FBBF24`, Error `#F87171`
- **Bundled Custom Feature Imagery (Offline-First)**: High-quality cohesive dark-violet visual assets generated and bundled directly inside the app (no internet required) so every feature card communicates instantly:
  - *Video Editor* (sleek dark timeline & preview frame)
  - *Creative Effects* (split before/after stylized transformation)
  - *AI Assistant* (clean luminous violet prompt-to-edit graphic)
  - *Background Removal* (isolated portrait silhouette with subtle cutout grid)
  - *Masking Studio* (subject framed by luminous purple vector mask path)
  - *Motion Tracking* (subject with clean corner reticles & tracking points)
  - *Export Studio* (crisp rendered cinema frame & progress arc)
- **Typography & Hierarchy**: Locally bundled Google Fonts pairing **Space Grotesk** (brand, headings, card titles), **Inter** (clean controls, descriptions, menus), and **JetBrains Mono** (tabular numerals for timecodes, frame indices, FPS, bitrate, confidence %, and slider values).
- **Layout & Accessibility**:
  - Edge-to-edge layout honoring `WindowInsets.safeDrawing` and navigation bar insets.
  - Generous `8.dp` spacing grid, rounded cards (`16.dp`), pill CTAs, subtle `1.dp` border strokes on `#191827` surfaces.
  - `48.dp` minimum touch targets on every interactive control, chip, handle, and bottom nav item.
  - Adaptive layouts: single-column ergonomic flow on phones, side-by-side preview + inspector panels and `NavigationRail` on expanded tablets/foldables.
  - Spring transitions (`spring()` under 300 ms) between views, expandable sections, and bottom sheets; clear empty states and intentional status badges (*Available*, *Beta*, *Stage 6–9*) with zero dead buttons.

---

## 3. Key Product Decisions & Trade-Offs

- **Single Shared Media3 `1.11.1` + OpenGL ES Pipeline**
  - *Chosen Approach*: One ordered stack of `GlEffect` shader programs (`BaseGlShaderProgram`) shared identically between `ExoPlayer.setVideoEffects(...)` for live preview and `Transformer` (`EditedMediaItem`) for MP4 export, evaluating animated parameters and mask keyframes strictly by `presentationTimeUs`.
  - *Why*: Eliminates preview-vs-export mismatch completely—layer order, mask edges, tracking paths, and intensities bake into the exported video exactly as previewed.
  - *Alternatives Considered*: Fake Compose overlay filters (rejected — never export properly) or heavy FFmpeg binary bundling (rejected — huge APK size and maintenance burden).
- **Logical Modular Boundaries Inside `:app` First**
  - *Chosen Approach*: Enforce strict package/interface separation mirroring your 12 requested modules (`core`, `core-ui`, `navigation`, `project-manager`, `media-engine`, `effects-engine`, `mask-engine`, `tracking-engine`, `background-removal`, `ai-assistant`, `export-engine`, `data-storage`) with unidirectional dependencies.
  - *Why*: Keeps Gradle sync and incremental APK builds fast in this environment while keeping architecture completely modular and ready to extract into separate Gradle modules whenever desired.
- **Modular Offline AI & Computer Vision Strategy**
  - *Chosen Approach*: Define clean provider interfaces (`AssistantModelProvider`, `SegmentationProvider`, `FaceLandmarkProvider`). Ship a working local **Natural-Language Editing Command Interpreter** (no internet or subscription required) plus GPU **Chroma Key**, **SDF/Polygon Masking**, and **on-device template motion tracking** natively. Leave heavy neural weights (LiteRT LLM, selfie segmentation, face mesh) as optional future downloadable model assets (`.tflite`/`.task` data weights only—compliant with Play's prohibition on dynamic executable code loading).
  - *Why*: Protects initial APK size, guarantees offline reliability, avoids hallucinated "AI" mockups, and complies fully with Google Play policies.
- **Honest Progressive Labeling**
  - *Chosen Approach*: Every button, card, and route works immediately. Features whose heavy engine lands in a later stage display their full prepared interface plus an honest, non-deceptive status indicator and actionable path to what works right now—never faking an export or AI output.
- **Validated Dependencies**
  - Confirmed compliant: `media3-transformer/effect/exoplayer/ui/common:1.11.1`, `navigation-compose:2.8.9`, `room-runtime:2.7.0`, `moshi-kotlin:1.15.2`, `datastore-preferences:1.1.7`, and `coil-compose:2.7.0`.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Modular System & Pipeline Diagram

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                    Presentation Layer (core-ui / navigation)            │
│  ┌───────────────────────────────────────────────────────────────────┐  │
│  │ 4-Tab Shell: [Home]  [Effects]  [Projects]  [Settings]            │  │
│  └───────────────┬──────────────┬──────────────┬─────────────────────┘  │
│                  ▼              ▼              ▼                        │
│  ┌──────────────┐ ┌──────────────┐ ┌──────────────┐ ┌────────────────┐  │
│  │ Video Editor │ │Masking Studio│ │Motion Track  │ │Background Rem. │  │
│  └──────┬───────┘ └──────┬───────┘ └──────┬───────┘ └───────┬────────┘  │
│         │         ┌──────┴───────┐ ┌──────┴───────┐         │           │
│         └────────▶│ AI Assistant │ │Export Studio │◀────────┘           │
│                   └──────┬───────┘ └──────┬───────┘                     │
└──────────────────────────┼────────────────┼─────────────────────────────┘
                           ▼                ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                Domain & Orchestration (project-manager)                 │
│   ProjectViewModel • EditorSession • Undo/Redo Stack • Preset Manager   │
└────┬────────────┬────────────┬─────────────┬─────────────┬──────────────┘
     │            │            │             │             │
     ▼            ▼            ▼             ▼             ▼
┌──────────┐ ┌──────────┐ ┌──────────┐ ┌───────────┐ ┌──────────────────┐
│data-     │ │effects-  │ │mask-     │ │tracking-  │ │ai-assistant &    │
│storage   │ │engine    │ │engine    │ │engine     │ │background-removal│
│• Room DB │ │• 6 Cats  │ │• SDF/Poly│ │• Template │ │• Local NL Parser │
│• DataStr │ │• Ordered │ │• Feather │ │• Point/Obj│ │• Chroma Key GLSL │
│• Moshi   │ │  Layers  │ │• Keyfrms │ │• Manual   │ │• Optional Model  │
│  JSON    │ │• Presets │ │• Invert  │ │  Override │ │  Provider Slots  │
└────┬─────┘ └────┬─────┘ └────┬─────┘ └─────┬─────┘ └────────┬─────────┘
     │            └────────────┼─────────────┴────────────────┘
     │                         ▼
     │       ┌────────────────────────────────────────┐
     │       │        media-engine / export-engine    │
     │       │  Unified Ordered GlEffect Shader Stack │
     │       │  (Reads exact presentationTimeUs)      │
     │       │       ┌───────────┴───────────┐        │
     │       │       ▼                       ▼        │
     │       │   ExoPlayer              Transformer   │
     │       │  (Live Preview)        (MP4 -> Gallery)│
     │       └────────────────────────────────────────┘
     ▼
  Android Photo Picker (Zero-Permission Read)  &  MediaStore (IS_PENDING Write)
```

### Core Data Model

- **`ProjectRecord`** (Room + Moshi JSON serialization):
  - Metadata: `id`, `title`, `videoUri`, `thumbnailPath`, `width`, `height`, `durationMs`, `fps`, `createdAt`, `updatedAt`.
  - Timeline & Transform: `trimStartMs`, `trimEndMs`, `playbackSpeed`, `volume`, `rotationDeg`, `flipHorizontal`, `flipVertical`, `cropRect`, `baseColorAdjustments`.
  - **`EffectLayer`** (ordered list — stack order strictly affects final rendered output): `id`, `effectId`, `category`, `displayName`, `enabled`, `intensity`, `paramsMap`, `maskId?`, `blendOpacity`.
  - **`MaskDefinition`**: `id`, `shape` (`ELLIPSE`, `RECTANGLE`, `POLYGON`, `FREEHAND`, `BEZIER`, `SPLIT`, `BRUSH`), `feather`, `opacity`, `expansion`, `inverted`, `keyframes: List<MaskKeyframe>`.
  - **`TrackingTrack`**: `id`, `mode` (`POINT`, `OBJECT`, `MASK`, `FACE_SLOT`), `label`, `attachedLayerId?`, `keyframes: List<TrackKeyframe(timeUs, x, y, confidence, isManual)>`.
  - **`BackgroundConfig`**: `method` (`NONE`, `CHROMA_KEY`, `MANUAL_MASK`, `SEGMENTATION_SLOT`), `keyColor`, `tolerance`, `smoothness`, `replacementType` (`SOLID`, `GRADIENT`, `IMAGE`, `VIDEO`, `TRANSPARENT`), `replacementValue`.
- **`CustomPreset`**: Saved reusable `List<EffectLayer>` templates stored locally in Room.
- **`AppPreferences`** (DataStore): Theme posture, preview quality (`Draft`, `Balanced`, `Full`), default export resolution/FPS/bitrate, hardware acceleration preference, optional AI model download metadata.

### Progressive 10-Stage Development Roadmap

1. **Stage 1 — Interface, Assets & Navigation** *(First Build)*: All 10 screens in the dark-purple design system, bundled offline feature-card visuals, working 4-tab bottom bar + workspace routing, complete Effects Library catalog with intentional selection & search, and responsive adaptive layouts.
2. **Stage 2 — Project Management** *(First Build)*: Zero-permission Photo Picker video import, local Room database persistence, thumbnail extraction, Create/Open/Rename/Duplicate/Delete/Resume workflows, and DataStore Settings persistence.
3. **Stage 3 — Video Editor Core**: Live Media3 `ExoPlayer` preview, play/pause/seek/frame-step, trim/split/crop/rotate/flip/speed/volume controls, timeline scrubber with zoom, undo/redo stack, and basic color correction.
4. **Stage 4 — GPU Effects Engine**: Ordered stacked-effect pipeline using custom GLSL `BaseGlShaderProgram`, real GPU implementations across Color, Anime/Toon/Cel, Comic/Halftone, Distortion/Warp/Swirl, and Artistic/Blur/Glow/Pixelate/Glitch categories, intensity controls, layer reordering, visibility toggles, duplication, removal, and custom preset saving.
5. **Stage 5 — Export Rendering Parity**: Real Media3 `Transformer` MP4 export feeding the exact same ordered `GlEffect` stack (audio preserved, resolution `480p–4K` device-checked, `24–60 FPS`, bitrate presets, progress/ETA/cancel, `MediaStore` save, share/open actions).
6. **Stage 6 — Masking Studio**: Per-layer analytical SDF masks, polygon/freehand/bezier/brush masks, feather/opacity/expand/contract/invert controls, keyframe timeline, and smooth interpolation evaluated on the GPU by `presentationTimeUs`.
7. **Stage 7 — Motion Tracking**: On-device template/point/object/mask tracking engine producing editable keyframes with confidence scores, manual correction, and attachment to any mask or effect layer (plus optional face-landmark module slot).
8. **Stage 8 — Background Removal**: Real-time GPU chroma key/green screen + manual mask cutout + background replacement (solid, gradient, image, video, transparent preview), plus modular segmentation provider slot for optional on-device subject segmentation weights.
9. **Stage 9 — AI Assistant**: Local natural-language command parser wired directly to real editing operations (e.g., applying stacked anime/cinematic purple/distortion/background workflows from chat), plus optional downloadable offline LiteRT LLM model manager (weights only).
10. **Stage 10 — Verification & Release Polish**: Automated JVM unit tests (persistence round-trips, layer ordering, keyframe interpolation, tracking math, command parser), performance profiling, memory/lifecycle hardening, and verified release-ready APK build.

### Key Sequences & Honest Verification Scope

- **Interactive Editing**: User selections in `Effects` or commands in `AI Assistant` intentionally enqueue `EffectLayer` mutations inside `ProjectViewModel`, immediately persisted to Room and reflected in the shared `RenderSnapshot` consumed by both `ExoPlayer` and `Transformer`.
- **Environment Note**: I can compile and verify the APK directly in this container (`compile_applet` + local JVM tests), but I do not have ADB/emulator access for live GPU frame inspection. Visual, playback, and GPU export verification should be performed in your streaming browser preview or by installing the compiled APK on a physical Android device.
