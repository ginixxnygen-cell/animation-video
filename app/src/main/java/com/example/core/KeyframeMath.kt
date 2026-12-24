package com.example.core

import kotlin.math.abs

/**
 * Pure Kotlin interpolation & coordinate math shared by GPU shader engine,
 * timeline UI overlay, and unit tests.
 */
object KeyframeMath {

    fun interpolateMask(mask: MaskDefinition, timeUs: Long): MaskKeyframe {
        val sorted = mask.keyframes.sortedBy { it.timeUs }
        if (sorted.isEmpty()) return MaskKeyframe()
        if (sorted.size == 1 || timeUs <= sorted.first().timeUs) return sorted.first()
        if (timeUs >= sorted.last().timeUs) return sorted.last()

        val upperIdx = sorted.indexOfFirst { it.timeUs >= timeUs }.coerceAtLeast(1)
        val a = sorted[upperIdx - 1]
        val b = sorted[upperIdx]
        val span = (b.timeUs - a.timeUs).coerceAtLeast(1L)
        val t = ((timeUs - a.timeUs).toFloat() / span.toFloat()).coerceIn(0f, 1f)

        return MaskKeyframe(
            timeUs = timeUs,
            centerX = lerp(a.centerX, b.centerX, t),
            centerY = lerp(a.centerY, b.centerY, t),
            scaleX = lerp(a.scaleX, b.scaleX, t),
            scaleY = lerp(a.scaleY, b.scaleY, t),
            rotationDeg = lerpAngle(a.rotationDeg, b.rotationDeg, t),
            cornerRadius = lerp(a.cornerRadius, b.cornerRadius, t),
        )
    }

    fun interpolateTrack(track: TrackingTrack, timeUs: Long): Point2D? {
        val sorted = track.keyframes.sortedBy { it.timeUs }
        if (sorted.isEmpty()) return null
        if (sorted.size == 1 || timeUs <= sorted.first().timeUs) {
            return Point2D(sorted.first().x, sorted.first().y)
        }
        if (timeUs >= sorted.last().timeUs) {
            return Point2D(sorted.last().x, sorted.last().y)
        }

        val upperIdx = sorted.indexOfFirst { it.timeUs >= timeUs }.coerceAtLeast(1)
        val a = sorted[upperIdx - 1]
        val b = sorted[upperIdx]
        val span = (b.timeUs - a.timeUs).coerceAtLeast(1L)
        val t = ((timeUs - a.timeUs).toFloat() / span.toFloat()).coerceIn(0f, 1f)

        return Point2D(
            x = lerp(a.x, b.x, t),
            y = lerp(a.y, b.y, t),
        )
    }

    fun interpolateFace(frames: List<FaceFrameKey>, timeUs: Long): FaceFrameKey? {
        if (frames.isEmpty()) return null
        val sorted = frames.sortedBy { it.timeUs }
        if (sorted.size == 1 || timeUs <= sorted.first().timeUs) return sorted.first()
        if (timeUs >= sorted.last().timeUs) return sorted.last()

        val upperIdx = sorted.indexOfFirst { it.timeUs >= timeUs }.coerceAtLeast(1)
        val a = sorted[upperIdx - 1]
        val b = sorted[upperIdx]
        val span = (b.timeUs - a.timeUs).coerceAtLeast(1L)
        val t = ((timeUs - a.timeUs).toFloat() / span.toFloat()).coerceIn(0f, 1f)

        return FaceFrameKey(
            timeUs = timeUs,
            centerX = lerp(a.centerX, b.centerX, t),
            centerY = lerp(a.centerY, b.centerY, t),
            faceWidth = lerp(a.faceWidth, b.faceWidth, t),
            faceHeight = lerp(a.faceHeight, b.faceHeight, t),
            leftEye = lerpPoint(a.leftEye, b.leftEye, t),
            rightEye = lerpPoint(a.rightEye, b.rightEye, t),
            nose = lerpPoint(a.nose, b.nose, t),
            mouth = lerpPoint(a.mouth, b.mouth, t),
            leftCheek = lerpPoint(a.leftCheek, b.leftCheek, t),
            rightCheek = lerpPoint(a.rightCheek, b.rightCheek, t),
            smilingProb = lerp(a.smilingProb, b.smilingProb, t),
        )
    }

    fun lerpPoint(a: Point2D, b: Point2D, t: Float): Point2D = Point2D(
        x = lerp(a.x, b.x, t),
        y = lerp(a.y, b.y, t),
    )

    fun findNearestSegMask(entries: List<SegmentationFrameEntry>, timeUs: Long): SegmentationFrameEntry? {
        if (entries.isEmpty()) return null
        return entries.minByOrNull { abs(it.timeUs - timeUs) }
    }

    fun averageConfidence(track: TrackingTrack): Float {
        if (track.keyframes.isEmpty()) return 0f
        return track.keyframes.map { it.confidence }.average().toFloat().coerceIn(0f, 1f)
    }

    fun resolveCenterForLayer(
        mask: MaskDefinition?,
        track: TrackingTrack?,
        timeUs: Long,
    ): Point2D {
        val baseMask = mask?.let { interpolateMask(it, timeUs) }
        val baseCenter = Point2D(baseMask?.centerX ?: 0.5f, baseMask?.centerY ?: 0.5f)
        if (track == null || track.keyframes.isEmpty()) return baseCenter

        val trackedPoint = interpolateTrack(track, timeUs) ?: return baseCenter
        return Point2D(
            x = (if (track.followX) trackedPoint.x else baseCenter.x).coerceIn(0f, 1f),
            y = (if (track.followY) trackedPoint.y else baseCenter.y).coerceIn(0f, 1f),
        )
    }

    fun lerp(start: Float, end: Float, t: Float): Float = start + (end - start) * t

    fun lerpAngle(startDeg: Float, endDeg: Float, t: Float): Float {
        var delta = (endDeg - startDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return startDeg + delta * t
    }

    fun clampUv(value: Float): Float = value.coerceIn(0f, 1f)

    fun upsertMaskKeyframe(
        keyframes: List<MaskKeyframe>,
        newKeyframe: MaskKeyframe,
        toleranceUs: Long = 100_000L,
    ): List<MaskKeyframe> {
        val mutable = keyframes.toMutableList()
        val existing = mutable.indexOfFirst { abs(it.timeUs - newKeyframe.timeUs) <= toleranceUs }
        if (existing >= 0) {
            mutable[existing] = newKeyframe
        } else {
            mutable.add(newKeyframe)
        }
        return mutable.sortedBy { it.timeUs }
    }

    fun upsertTrackKeyframe(
        keyframes: List<TrackKeyframe>,
        newKeyframe: TrackKeyframe,
        toleranceUs: Long = 80_000L,
    ): List<TrackKeyframe> {
        val mutable = keyframes.toMutableList()
        val existing = mutable.indexOfFirst { abs(it.timeUs - newKeyframe.timeUs) <= toleranceUs }
        if (existing >= 0) {
            mutable[existing] = newKeyframe
        } else {
            mutable.add(newKeyframe)
        }
        return mutable.sortedBy { it.timeUs }
    }

    fun parseHexColorToRgb(hex: String, fallback: Triple<Float, Float, Float> = Triple(0.09f, 0.72f, 0.33f)): Triple<Float, Float, Float> {
        return try {
            val clean = hex.trim().removePrefix("#")
            val value = clean.toLong(16)
            val r = ((value shr 16) and 0xFF) / 255f
            val g = ((value shr 8) and 0xFF) / 255f
            val b = (value and 0xFF) / 255f
            Triple(r, g, b)
        } catch (_: Exception) {
            fallback
        }
    }
}
