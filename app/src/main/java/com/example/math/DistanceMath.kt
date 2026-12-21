package com.example.math

import com.example.model.MeasurePoint
import com.example.model.MeasurementSummary
import com.example.model.SegmentMeasurement
import java.util.Locale
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

object DistanceMath {
    // Mean Earth radius in meters (IUGG / WGS-84 arithmetic mean)
    private const val EARTH_RADIUS_METERS = 6_371_008.8

    /**
     * Computes curved-earth horizontal distance between two lat/lng coordinates
     * using the Haversine formula.
     */
    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val sinHalfLat = sin(dLat / 2.0)
        val sinHalfLon = sin(dLon / 2.0)
        val a = sinHalfLat * sinHalfLat +
            cos(rLat1) * cos(rLat2) * sinHalfLon * sinHalfLon
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Computes 3D slope distance using Pythagorean theorem:
     * sqrt(horizontalDistance^2 + deltaElevation^2).
     */
    fun slopeDistanceMeters(
        horizontalMeters: Double,
        deltaElevationMeters: Double,
    ): Double = hypot(horizontalMeters, deltaElevationMeters)

    /**
     * Summarizes all segments across ordered measurement points.
     */
    fun summarize(
        points: List<MeasurePoint>,
        manualSlopeHeightMeters: Double = 0.0,
    ): MeasurementSummary {
        if (points.size < 2) {
            return MeasurementSummary(
                manualSlopeHeightMeters = manualSlopeHeightMeters,
                hasElevationDifference = abs(manualSlopeHeightMeters) >= 0.05,
            )
        }

        val segments = mutableListOf<SegmentMeasurement>()
        var totalFlat = 0.0
        var totalSlope = 0.0
        var totalGain = 0.0
        var totalLoss = 0.0
        var maxSlopePercent = 0.0
        var hasElevationDiff = abs(manualSlopeHeightMeters) >= 0.05

        for (i in 0 until points.lastIndex) {
            val from = points[i]
            val to = points[i + 1]
            val flat = haversineMeters(from.latitude, from.longitude, to.latitude, to.longitude)
            val deltaH = to.elevationMeters - from.elevationMeters
            val slope = slopeDistanceMeters(flat, deltaH)
            val angleDeg = if (flat > 0.001) {
                Math.toDegrees(atan2(deltaH, flat))
            } else {
                0.0
            }
            val gradePct = if (flat > 0.001) {
                (deltaH / flat) * 100.0
            } else {
                0.0
            }

            if (abs(deltaH) >= 0.05) {
                hasElevationDiff = true
            }
            if (deltaH > 0.0) {
                totalGain += deltaH
            } else if (deltaH < 0.0) {
                totalLoss += abs(deltaH)
            }
            if (abs(gradePct) > abs(maxSlopePercent)) {
                maxSlopePercent = gradePct
            }

            totalFlat += flat
            totalSlope += slope

            segments += SegmentMeasurement(
                from = from,
                to = to,
                horizontalMeters = flat,
                deltaElevationMeters = deltaH,
                slopeMeters = slope,
                slopeAngleDegrees = angleDeg,
                slopeGradePercent = gradePct,
            )
        }

        // Apply extra manual slope height (e.g. building top floor height +30m) using Pythagoras
        val effectiveDeltaH = (points.last().elevationMeters - points.first().elevationMeters) + manualSlopeHeightMeters
        val combinedSlopeTotal = if (abs(manualSlopeHeightMeters) >= 0.05) {
            slopeDistanceMeters(totalFlat, effectiveDeltaH)
        } else {
            totalSlope
        }

        val effectiveGain = if (manualSlopeHeightMeters > 0.0) {
            totalGain + manualSlopeHeightMeters
        } else {
            totalGain
        }
        val effectiveLoss = if (manualSlopeHeightMeters < 0.0) {
            totalLoss + abs(manualSlopeHeightMeters)
        } else {
            totalLoss
        }

        val avgSlopePct = if (totalFlat > 0.001) {
            if (abs(manualSlopeHeightMeters) >= 0.05) {
                (abs(effectiveDeltaH) / totalFlat) * 100.0
            } else {
                ((effectiveGain + effectiveLoss) / totalFlat) * 100.0
            }
        } else {
            0.0
        }

        return MeasurementSummary(
            totalHorizontalMeters = totalFlat,
            totalSlopeMeters = combinedSlopeTotal,
            totalElevationGainMeters = effectiveGain,
            totalElevationLossMeters = effectiveLoss,
            maxSlopePercent = maxSlopePercent,
            averageSlopePercent = avgSlopePct,
            manualSlopeHeightMeters = manualSlopeHeightMeters,
            hasElevationDifference = hasElevationDiff,
            segments = segments,
        )
    }

    /**
     * Generates alphabetical labels A, B, C, ..., Z, AA, AB, ...
     */
    fun pointLabelForIndex(index: Int): String {
        var n = index
        val sb = StringBuilder()
        do {
            val rem = n % 26
            sb.append(('A'.code + rem).toChar())
            n = (n / 26) - 1
        } while (n >= 0)
        return sb.reverse().toString()
    }

    /**
     * Formats distance concisely in Indonesian units ("15.4 Meter" or "1.25 Kilometer").
     */
    fun formatDistanceValue(meters: Double): Pair<String, String> {
        return if (meters >= 1000.0) {
            val km = meters / 1000.0
            val formatted = if (km >= 100.0) {
                String.format(Locale.US, "%.1f", km)
            } else {
                String.format(Locale.US, "%.2f", km)
            }
            formatted to "Kilometer"
        } else {
            val formatted = if (meters >= 100.0) {
                String.format(Locale.US, "%.1f", meters)
            } else {
                String.format(Locale.US, "%.2f", meters)
            }
            formatted to "Meter"
        }
    }

    fun formatDistanceInline(meters: Double): String {
        val (num, unit) = formatDistanceValue(meters)
        val shortUnit = if (unit == "Kilometer") "km" else "m"
        return "$num $shortUnit"
    }

    fun formatElevation(meters: Double): String {
        return String.format(Locale.US, "%.1f", meters)
    }

    fun formatSignedElevation(meters: Double): String {
        val sign = if (meters > 0.005) "+" else ""
        return sign + String.format(Locale.US, "%.1f", meters)
    }

    fun formatCoord(value: Double, isLat: Boolean): String {
        val dir = if (isLat) {
            if (value >= 0) "U" else "S"
        } else {
            if (value >= 0) "T" else "B"
        }
        return String.format(Locale.US, "%.5f° %s", abs(value), dir)
    }
}
