package com.example.mediaengine

/**
 * GLSL ES 2.0 shaders shared identically by ExoPlayer live preview
 * and Media3 Transformer export.
 * Supports:
 * - Base color grading, flip, zoom, vignette
 * - Real-time GPU Chroma Key AND Offline AI Selfie Segmentation cutout masks
 * - 35 GPU effect modes including Multi-Anchor Facial Deformations driven by ML Kit landmarks
 * - Per-layer analytical SDF masking (Ellipse, Rectangle, Split)
 */
object StudioShaders {

    internal fun withFragmentPrecision(source: String, highPrecision: Boolean): String {
        val precision = if (highPrecision) "highp" else "mediump"
        return source
            .replace("precision mediump float;", "precision $precision float;")
            .replace("precision highp float;", "precision $precision float;")
            .replace("varying highp vec2 vTexCoord;", "varying $precision vec2 vTexCoord;")
            .replace("varying mediump vec2 vTexCoord;", "varying $precision vec2 vTexCoord;")
            .replace("varying vec2 vTexCoord;", "varying $precision vec2 vTexCoord;")
    }

    const val FULLSCREEN_VERTEX_SHADER = """
        attribute vec4 aFramePosition;
        attribute vec2 aTexCoord;
        varying highp vec2 vTexCoord;
        void main() {
            gl_Position = aFramePosition;
            vTexCoord = aTexCoord;
        }
    """

    /**
     * Pass 1: Flip, Zoom, Base Color Adjustments, Vignette, Chroma Key OR Offline AI Segmentation cutout.
     */
    const val BASE_AND_KEY_FRAGMENT_SHADER = """
        precision highp float;
        varying highp vec2 vTexCoord;
        uniform sampler2D uTexSampler;
        uniform sampler2D uSegMaskSampler;

        uniform float uFlipX;
        uniform float uFlipY;
        uniform float uZoom;
        uniform float uBrightness;
        uniform float uExposure;
        uniform float uContrast;
        uniform float uSaturation;
        uniform float uTemperature;
        uniform float uVignette;

        uniform int uKeyMode; // 0 = none, 1 = chroma key, 2 = offline AI segmentation mask
        uniform vec3 uKeyColor;
        uniform float uKeyTolerance;
        uniform float uKeySmoothness;
        uniform float uKeySpill;
        uniform float uAiThreshold;
        uniform float uAiFeather;
        uniform int uBgType; // 0 = checkerboard, 1 = solid, 2 = gradient
        uniform vec3 uBgColorA;
        uniform vec3 uBgColorB;

        vec3 applyColorAdjust(vec3 col) {
            col *= pow(2.0, uExposure * 1.15);
            col += uBrightness * 0.35;
            col = (col - 0.5) * (1.0 + uContrast * 0.85) + 0.5;
            col.r += uTemperature * 0.14;
            col.b -= uTemperature * 0.14;
            float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
            col = mix(vec3(luma), col, 1.0 + uSaturation);
            return clamp(col, 0.0, 1.0);
        }

        vec3 sampleReplacementBg(vec2 uv) {
            if (uBgType == 0) {
                vec2 cell = floor(uv * vec2(24.0, 14.0));
                float checker = mod(cell.x + cell.y, 2.0);
                return mix(vec3(0.11, 0.11, 0.16), vec3(0.19, 0.18, 0.27), checker);
            } else if (uBgType == 1) {
                return uBgColorA;
            } else {
                return mix(uBgColorA, uBgColorB, clamp(1.0 - uv.y, 0.0, 1.0));
            }
        }

        void main() {
            vec2 uv = (vTexCoord - 0.5) / max(uZoom, 0.1) + 0.5;
            if (uFlipX > 0.5) uv.x = 1.0 - uv.x;
            if (uFlipY > 0.5) uv.y = 1.0 - uv.y;
            uv = clamp(uv, 0.0, 1.0);

            vec4 src = texture2D(uTexSampler, uv);
            vec3 color = applyColorAdjust(src.rgb);

            if (uKeyMode == 1) {
                float dist = distance(src.rgb, uKeyColor);
                float alpha = smoothstep(uKeyTolerance, uKeyTolerance + max(uKeySmoothness, 0.02), dist);
                float spill = (1.0 - alpha) * uKeySpill;
                float avgRb = 0.5 * (color.r + color.b);
                if (uKeyColor.g > uKeyColor.r && uKeyColor.g > uKeyColor.b && color.g > avgRb) {
                    color.g = mix(color.g, avgRb, uKeySpill * (1.0 - smoothstep(uKeyTolerance, uKeyTolerance + 0.25, dist)));
                } else {
                    color = mix(color, vec3(dot(color, vec3(0.299, 0.587, 0.114))), spill * 0.4);
                }
                color = mix(sampleReplacementBg(vTexCoord), color, alpha);
            } else if (uKeyMode == 2) {
                // Flip Y from top-left bitmap mask space to OpenGL bottom-left UV space
                float conf = texture2D(uSegMaskSampler, vec2(uv.x, 1.0 - uv.y)).r;
                float feather = max(uAiFeather * 0.45, 0.02);
                float alpha = smoothstep(uAiThreshold - feather, uAiThreshold + feather, conf);
                color = mix(sampleReplacementBg(vTexCoord), color, alpha);
            }

            if (uVignette > 0.001) {
                float d = length((vTexCoord - 0.5) * vec2(1.25, 1.05));
                float vig = 1.0 - smoothstep(0.35, 0.95, d) * uVignette * 0.85;
                color *= vig;
            }

            gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
        }
    """

    /**
     * Pass 2+: Single stacked effect layer with analytical SDF masking and
     * offline ML Kit multi-anchor facial deformations.
     */
    const val LAYER_EFFECT_FRAGMENT_SHADER = """
        precision highp float;
        varying highp vec2 vTexCoord;
        uniform sampler2D uTexSampler;

        uniform int uShaderCode;
        uniform float uIntensity;
        uniform float uParamA;
        uniform float uParamB;
        uniform float uTimeSec;
        uniform vec2 uTexelSize;

        // Offline ML Kit Face Landmark uniforms (GL bottom-left UV coordinates)
        uniform int uHasFace;
        uniform vec2 uFaceCenter;
        uniform vec2 uFaceSize;
        uniform vec2 uLeftEye;
        uniform vec2 uRightEye;
        uniform vec2 uNose;
        uniform vec2 uMouth;
        uniform vec2 uLeftCheek;
        uniform vec2 uRightCheek;

        // Per-layer mask parameters
        uniform int uMaskScope; // 0 = global, 1 = inside, 2 = outside
        uniform int uMaskShape; // 0 = ellipse, 1 = rect, 2 = split
        uniform vec2 uMaskCenter;
        uniform vec2 uMaskScale;
        uniform float uMaskRotRad;
        uniform float uMaskCorner;
        uniform float uMaskFeather;
        uniform float uMaskOpacity;
        uniform float uMaskExpand;
        uniform int uMaskInvert;
        uniform int uShowGuide;

        float luma(vec3 c) {
            return dot(c, vec3(0.2126, 0.7152, 0.0722));
        }

        float hash21(vec2 p) {
            p = fract(p * vec2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        vec2 rotate2d(vec2 p, float a) {
            float c = cos(a);
            float s = sin(a);
            return vec2(p.x * c - p.y * s, p.x * s + p.y * c);
        }

        vec2 radialBulge(vec2 uv, vec2 center, float radius, float strength) {
            vec2 d = uv - center;
            float r = length(d);
            if (r < radius && radius > 0.001) {
                float normR = r / radius;
                float power = max(1.0 + strength, 0.25);
                return center + d * pow(max(normR, 0.0001), power - 1.0);
            }
            return uv;
        }

        vec2 radialPinch(vec2 uv, vec2 center, float radius, float strength) {
            vec2 d = uv - center;
            float r = length(d);
            if (r < radius && radius > 0.001) {
                float normR = r / radius;
                float power = max(1.0 - strength, 0.28);
                return center + d * pow(max(normR, 0.0001), power - 1.0);
            }
            return uv;
        }

        float evalMaskSdf(vec2 uv) {
            vec2 p = rotate2d(uv - uMaskCenter, -uMaskRotRad);
            vec2 halfSize = max(uMaskScale * 0.5 + uMaskExpand * 0.2, vec2(0.02));
            if (uMaskShape == 0) {
                vec2 q = p / halfSize;
                return (length(q) - 1.0) * min(halfSize.x, halfSize.y);
            } else if (uMaskShape == 1) {
                float r = clamp(uMaskCorner * min(halfSize.x, halfSize.y), 0.0, min(halfSize.x, halfSize.y));
                vec2 d = abs(p) - halfSize + r;
                return length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - r;
            } else {
                return p.x - uMaskExpand * 0.15;
            }
        }

        float computeMaskFactor(vec2 uv) {
            if (uMaskScope == 0) return 1.0;
            float sdf = evalMaskSdf(uv);
            float soft = max(uMaskFeather * 0.18, 0.004);
            float inside = 1.0 - smoothstep(-soft, soft, sdf);
            if (uMaskInvert == 1) inside = 1.0 - inside;
            if (uMaskScope == 2) inside = 1.0 - inside;
            return clamp(inside * uMaskOpacity, 0.0, 1.0);
        }

        float edgeStrength(vec2 uv, float spread) {
            vec2 ox = vec2(uTexelSize.x * spread, 0.0);
            vec2 oy = vec2(0.0, uTexelSize.y * spread);
            float tl = luma(texture2D(uTexSampler, clamp(uv - ox - oy, 0.0, 1.0)).rgb);
            float tr = luma(texture2D(uTexSampler, clamp(uv + ox - oy, 0.0, 1.0)).rgb);
            float bl = luma(texture2D(uTexSampler, clamp(uv - ox + oy, 0.0, 1.0)).rgb);
            float br = luma(texture2D(uTexSampler, clamp(uv + ox + oy, 0.0, 1.0)).rgb);
            float gx = (tr + br) - (tl + bl);
            float gy = (bl + br) - (tl + tr);
            return sqrt(gx * gx + gy * gy);
        }

        vec3 blurSample(vec2 uv, float spread) {
            vec2 o = uTexelSize * spread;
            vec3 acc = texture2D(uTexSampler, uv).rgb * 0.28;
            acc += texture2D(uTexSampler, clamp(uv + vec2( o.x, 0.0), 0.0, 1.0)).rgb * 0.12;
            acc += texture2D(uTexSampler, clamp(uv + vec2(-o.x, 0.0), 0.0, 1.0)).rgb * 0.12;
            acc += texture2D(uTexSampler, clamp(uv + vec2(0.0,  o.y), 0.0, 1.0)).rgb * 0.12;
            acc += texture2D(uTexSampler, clamp(uv + vec2(0.0, -o.y), 0.0, 1.0)).rgb * 0.12;
            acc += texture2D(uTexSampler, clamp(uv + vec2( o.x,  o.y), 0.0, 1.0)).rgb * 0.06;
            acc += texture2D(uTexSampler, clamp(uv + vec2(-o.x,  o.y), 0.0, 1.0)).rgb * 0.06;
            acc += texture2D(uTexSampler, clamp(uv + vec2( o.x, -o.y), 0.0, 1.0)).rgb * 0.06;
            acc += texture2D(uTexSampler, clamp(uv + vec2(-o.x, -o.y), 0.0, 1.0)).rgb * 0.06;
            return acc;
        }

        vec2 distortUv(vec2 uv) {
            vec2 center = (uHasFace == 1) ? uFaceCenter : uMaskCenter;
            float faceRad = (uHasFace == 1) ? max(uFaceSize.x, uFaceSize.y) : mix(0.20, 0.50, uParamB);
            vec2 d = uv - center;
            float r = length(d);
            float radius = mix(0.18, 0.55, uParamB);

            if (uShaderCode == 6) { // SWIRL
                if (r < radius) {
                    float percent = (radius - r) / radius;
                    float theta = percent * percent * (uParamA * 5.0 - 0.5) * uIntensity;
                    d = rotate2d(d, theta);
                    return clamp(center + d, 0.0, 1.0);
                }
            } else if (uShaderCode == 7) { // BULGE
                return clamp(radialBulge(uv, center, radius, uParamA * 1.15 * uIntensity), 0.0, 1.0);
            } else if (uShaderCode == 8) { // PINCH
                return clamp(radialPinch(uv, center, radius, uParamA * 0.58 * uIntensity), 0.0, 1.0);
            } else if (uShaderCode == 9) { // RIPPLE
                float wave = sin(r * mix(25.0, 75.0, uParamB) - uTimeSec * 4.5) * 0.018 * uIntensity * uParamA;
                return clamp(uv + normalize(d + vec2(0.0001)) * wave, 0.0, 1.0);
            } else if (uShaderCode == 10) { // WAVE
                float freq = mix(10.0, 32.0, uParamB);
                float amp = 0.025 * uIntensity * uParamA;
                return clamp(vec2(uv.x + sin(uv.y * freq + uTimeSec * 3.0) * amp, uv.y + cos(uv.x * freq * 0.8 + uTimeSec * 2.4) * amp * 0.6), 0.0, 1.0);
            } else if (uShaderCode == 11) { // STRETCH
                float factor = mix(1.0, 1.65, uIntensity);
                if (uParamB > 0.5) d.x /= factor; else d.y /= factor;
                return clamp(center + d, 0.0, 1.0);
            } else if (uShaderCode == 25) { // GLASS WARP
                float cells = mix(18.0, 54.0, uParamB);
                vec2 offset = vec2(sin(uv.y * cells), cos(uv.x * cells)) * 0.015 * uParamA * uIntensity;
                return clamp(uv + offset, 0.0, 1.0);
            } else if (uShaderCode == 29) { // FACE_BIG_MOUTH
                vec2 mouthAnchor = (uHasFace == 1) ? uMouth : uMaskCenter;
                float rad = faceRad * mix(0.28, 0.58, uParamB);
                return clamp(radialBulge(uv, mouthAnchor, rad, uParamA * 1.45 * uIntensity), 0.0, 1.0);
            } else if (uShaderCode == 30) { // FACE_BIG_EYES
                vec2 lEye = (uHasFace == 1) ? uLeftEye : (uMaskCenter + vec2(-0.09, 0.04));
                vec2 rEye = (uHasFace == 1) ? uRightEye : (uMaskCenter + vec2(0.09, 0.04));
                float rad = faceRad * mix(0.18, 0.36, uParamB);
                vec2 outUv = radialBulge(uv, lEye, rad, uParamA * 1.25 * uIntensity);
                outUv = radialBulge(outUv, rEye, rad, uParamA * 1.25 * uIntensity);
                return clamp(outUv, 0.0, 1.0);
            } else if (uShaderCode == 31) { // FACE_FUNNY_NOSE
                vec2 noseAnchor = (uHasFace == 1) ? uNose : uMaskCenter;
                float rad = faceRad * mix(0.18, 0.38, uParamB);
                return clamp(radialBulge(uv, noseAnchor, rad, uParamA * 1.6 * uIntensity), 0.0, 1.0);
            } else if (uShaderCode == 32) { // FACE_PUFFY_CHEEKS
                vec2 lChk = (uHasFace == 1) ? uLeftCheek : (uMaskCenter + vec2(-0.12, -0.02));
                vec2 rChk = (uHasFace == 1) ? uRightCheek : (uMaskCenter + vec2(0.12, -0.02));
                float rad = faceRad * mix(0.26, 0.48, uParamB);
                vec2 outUv = radialBulge(uv, lChk, rad, uParamA * 1.15 * uIntensity);
                outUv = radialBulge(outUv, rChk, rad, uParamA * 1.15 * uIntensity);
                return clamp(outUv, 0.0, 1.0);
            } else if (uShaderCode == 33) { // FACE_TINY_FACE
                float rad = faceRad * mix(0.55, 0.92, uParamB);
                return clamp(radialPinch(uv, center, rad, uParamA * 0.62 * uIntensity), 0.0, 1.0);
            } else if (uShaderCode == 34) { // FACE_WIDE_SMILE
                vec2 mouthAnchor = (uHasFace == 1) ? uMouth : uMaskCenter;
                vec2 dm = uv - mouthAnchor;
                float rad = faceRad * mix(0.32, 0.62, uParamB);
                float w = smoothstep(rad, 0.0, length(dm));
                dm.x /= (1.0 + w * uParamA * 0.85 * uIntensity);
                return clamp(mouthAnchor + dm, 0.0, 1.0);
            } else if (uShaderCode == 35) { // FACE_ALIEN (big forehead + pinched chin)
                vec2 brow = center + vec2(0.0, faceRad * 0.24);
                vec2 chin = center - vec2(0.0, faceRad * 0.28);
                vec2 outUv = radialBulge(uv, brow, faceRad * 0.56, uParamA * 1.1 * uIntensity);
                outUv = radialPinch(outUv, chin, faceRad * 0.48, uParamA * 0.55 * uIntensity);
                return clamp(outUv, 0.0, 1.0);
            }
            return uv;
        }

        void main() {
            vec3 baseColor = texture2D(uTexSampler, vTexCoord).rgb;
            vec2 sampleUv = distortUv(vTexCoord);
            vec3 fxColor = texture2D(uTexSampler, sampleUv).rgb;

            if (uShaderCode == 1) { // ANIME CEL
                float levels = mix(3.0, 7.0, 1.0 - uParamB);
                vec3 smoothCol = blurSample(sampleUv, 1.5);
                vec3 quant = floor(smoothCol * levels + 0.5) / levels;
                float edge = edgeStrength(sampleUv, mix(1.0, 2.4, uParamA));
                float ink = 1.0 - smoothstep(0.14, 0.34, edge * mix(0.9, 2.4, uParamA));
                fxColor = quant * mix(0.2, 1.0, ink);
                float satL = luma(fxColor);
                fxColor = mix(vec3(satL), fxColor, 1.25);
            } else if (uShaderCode == 2) { // MANGA OUTLINE
                float edge = edgeStrength(sampleUv, mix(1.0, 2.6, uParamB));
                float line = 1.0 - smoothstep(mix(0.08, 0.32, 1.0 - uParamA), mix(0.20, 0.45, 1.0 - uParamA), edge);
                fxColor = mix(vec3(0.05, 0.04, 0.09), vec3(0.97, 0.96, 1.0), line);
            } else if (uShaderCode == 3) { // COMIC HALFTONE
                float levels = 4.0;
                vec3 quant = floor(fxColor * levels + 0.5) / levels;
                float edge = edgeStrength(sampleUv, 1.8);
                float dotScale = mix(65.0, 140.0, 1.0 - uParamA);
                vec2 cell = fract(vTexCoord * dotScale) - 0.5;
                float dotMask = step(length(cell), (1.0 - luma(fxColor)) * 0.42);
                float ink = 1.0 - smoothstep(0.15, 0.35, edge * 1.8);
                fxColor = mix(quant, quant * 0.38, dotMask * 0.55) * ink;
            } else if (uShaderCode == 4) { // INK SKETCH
                float edge = edgeStrength(sampleUv, mix(1.2, 2.8, uParamA));
                float paper = 0.92 + 0.06 * hash21(vTexCoord * 220.0);
                float ink = 1.0 - smoothstep(0.06, 0.28, edge * mix(1.2, 2.8, uParamB));
                fxColor = vec3(ink * paper);
            } else if (uShaderCode == 5) { // POSTERIZE
                float steps = mix(2.0, 8.0, uParamA);
                fxColor = floor(fxColor * steps + 0.5) / steps;
            } else if (uShaderCode == 12) { // CINEMATIC GRADE
                float l = luma(fxColor);
                vec3 shadows = vec3(0.09, 0.06, 0.20);
                vec3 highs = vec3(0.84, 0.74, 1.0);
                vec3 graded = mix(shadows, highs, smoothstep(0.0, 1.0, l));
                fxColor = mix(fxColor, graded, 0.48 + uParamA * 0.25);
                fxColor = (fxColor - 0.5) * (1.0 + uParamB * 0.45) + 0.5;
            } else if (uShaderCode == 13) { // NEON VIOLET
                float edge = edgeStrength(sampleUv, 1.8);
                vec3 tint = mix(vec3(0.28, 0.12, 0.65), vec3(0.92, 0.40, 1.0), luma(fxColor));
                fxColor = mix(fxColor * 0.45, tint, 0.68) + vec3(0.70, 0.42, 1.0) * smoothstep(0.10, 0.35, edge) * 0.95;
            } else if (uShaderCode == 14) { // VINTAGE
                vec3 sepia = vec3(
                    dot(fxColor, vec3(0.393, 0.769, 0.189)),
                    dot(fxColor, vec3(0.349, 0.686, 0.168)),
                    dot(fxColor, vec3(0.272, 0.534, 0.131))
                );
                fxColor = mix(fxColor, sepia, 0.78) + vec3(0.05, 0.03, 0.01) * uParamA;
            } else if (uShaderCode == 15) { // MONOCHROME
                float g = luma(fxColor);
                g = (g - 0.5) * (1.0 + uParamA * 0.6) + 0.5;
                fxColor = vec3(clamp(g, 0.0, 1.0));
            } else if (uShaderCode == 16) { // DUOTONE
                float g = smoothstep(0.05, 0.95, luma(fxColor));
                fxColor = mix(vec3(0.09, 0.05, 0.24), vec3(0.84, 0.70, 1.0), g);
            } else if (uShaderCode == 17) { // COLOR SEPARATION
                float off = mix(0.004, 0.025, uParamA);
                float r = texture2D(uTexSampler, clamp(sampleUv + vec2(off, 0.0), 0.0, 1.0)).r;
                float g = texture2D(uTexSampler, sampleUv).g;
                float b = texture2D(uTexSampler, clamp(sampleUv - vec2(off, 0.0), 0.0, 1.0)).b;
                fxColor = vec3(r, g, b);
            } else if (uShaderCode == 18) { // GLOW BLOOM
                vec3 blurred = blurSample(sampleUv, mix(2.0, 6.0, uParamB));
                float bright = smoothstep(mix(0.25, 0.75, uParamA), 1.0, luma(blurred));
                fxColor = fxColor + blurred * bright * 1.15;
            } else if (uShaderCode == 19) { // HDR BOOST
                float l = luma(fxColor);
                vec3 detail = fxColor - blurSample(sampleUv, 2.2);
                fxColor = mix(vec3(l), fxColor, 1.0 + uParamA * 0.65) + detail * (0.65 + uParamB * 0.75);
            } else if (uShaderCode == 20) { // PIXEL ART
                float cells = mix(140.0, 28.0, uParamA);
                vec2 puv = floor(vTexCoord * cells) / cells;
                fxColor = texture2D(uTexSampler, clamp(puv, 0.0, 1.0)).rgb;
                fxColor = floor(fxColor * 6.0 + 0.5) / 6.0;
            } else if (uShaderCode == 21) { // DREAM BLUR
                vec3 b = blurSample(sampleUv, mix(1.8, 5.5, uParamB));
                fxColor = mix(fxColor, b, 0.72) + b * 0.14 * uParamA;
            } else if (uShaderCode == 22) { // GLITCH
                float band = floor(vTexCoord.y * 28.0);
                float jitter = hash21(vec2(band, floor(uTimeSec * 12.0))) - 0.5;
                float shift = step(0.72, abs(jitter) * 2.0) * jitter * 0.08 * uParamA;
                float r = texture2D(uTexSampler, clamp(vec2(sampleUv.x + shift + 0.008, sampleUv.y), 0.0, 1.0)).r;
                float g = texture2D(uTexSampler, clamp(vec2(sampleUv.x + shift, sampleUv.y), 0.0, 1.0)).g;
                float b = texture2D(uTexSampler, clamp(vec2(sampleUv.x - shift - 0.008, sampleUv.y), 0.0, 1.0)).b;
                fxColor = vec3(r, g, b);
            } else if (uShaderCode == 23) { // DIGITAL NOISE
                float grain = (hash21(vTexCoord * 420.0 + vec2(uTimeSec * 37.0, uTimeSec * 19.0)) - 0.5) * 0.28;
                fxColor = fxColor + vec3(grain);
            } else if (uShaderCode == 24) { // OIL PAINT
                vec3 b = blurSample(sampleUv, mix(2.0, 4.5, uParamA));
                fxColor = floor(b * mix(8.0, 14.0, uParamB) + 0.5) / mix(8.0, 14.0, uParamB);
            } else if (uShaderCode == 26) { // SELECTIVE VIOLET
                float purpleWeight = clamp((fxColor.r + fxColor.b) * 0.75 - fxColor.g * 1.15, 0.0, 1.0);
                float keep = smoothstep(0.05, 0.28, purpleWeight);
                fxColor = mix(vec3(luma(fxColor)), fxColor * vec3(1.12, 0.94, 1.18), keep);
            } else if (uShaderCode == 27) { // CONTRAST BOOST
                fxColor = (fxColor - 0.5) * (1.0 + uParamA * 0.95) + 0.5;
            } else if (uShaderCode == 28) { // MOTION STREAK
                float stepSz = uTexelSize.x * mix(3.0, 10.0, uParamA);
                vec3 acc = vec3(0.0);
                acc += texture2D(uTexSampler, clamp(sampleUv + vec2(-2.0 * stepSz, 0.0), 0.0, 1.0)).rgb * 0.16;
                acc += texture2D(uTexSampler, clamp(sampleUv + vec2(-1.0 * stepSz, 0.0), 0.0, 1.0)).rgb * 0.22;
                acc += fxColor * 0.24;
                acc += texture2D(uTexSampler, clamp(sampleUv + vec2( 1.0 * stepSz, 0.0), 0.0, 1.0)).rgb * 0.22;
                acc += texture2D(uTexSampler, clamp(sampleUv + vec2( 2.0 * stepSz, 0.0), 0.0, 1.0)).rgb * 0.16;
                fxColor = acc;
            }

            float maskFactor = computeMaskFactor(vTexCoord);
            vec3 outCol = mix(baseColor, clamp(fxColor, 0.0, 1.0), clamp(uIntensity * maskFactor, 0.0, 1.0));

            if (uShowGuide == 1 && uMaskScope != 0) {
                float sdf = abs(evalMaskSdf(vTexCoord));
                float border = 1.0 - smoothstep(0.002, 0.006, sdf);
                outCol = mix(outCol, vec3(0.65, 0.55, 0.98), border * 0.85);
            }

            gl_FragColor = vec4(clamp(outCol, 0.0, 1.0), 1.0);
        }
    """
}
