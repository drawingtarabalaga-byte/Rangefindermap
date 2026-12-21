package com.example

import com.example.math.DistanceMath
import com.example.model.MeasurePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class DistanceMathTest {

    @Test
    fun `haversine calculates one degree latitude near 111 km`() {
        val meters = DistanceMath.haversineMeters(0.0, 107.0, 1.0, 107.0)
        assertEquals(111_195.0, meters, 50.0)
    }

    @Test
    fun `slope distance applies pythagorean theorem accurately`() {
        // User example 1: flat 50m, A = 1m, B = 30m -> delta = 29m -> sqrt(50^2 + 29^2) = 57.80m
        val actual1 = DistanceMath.slopeDistanceMeters(50.0, 29.0)
        assertEquals(sqrt(50.0 * 50.0 + 29.0 * 29.0), actual1, 0.0001)
        assertEquals(57.80, actual1, 0.01)

        // User example 2: device to building flat = 80m, top floor height = 30m -> 85.44m
        val actual2 = DistanceMath.slopeDistanceMeters(80.0, 30.0)
        assertEquals(85.44, actual2, 0.01)
    }

    @Test
    fun `summarize computes elevation gain loss and slope distance`() {
        val a = MeasurePoint(1L, "A", -6.91750, 107.61910, elevationMeters = 1.0)
        val b = MeasurePoint(2L, "B", -6.91750, 107.61946, elevationMeters = 30.0)
        val summary = DistanceMath.summarize(listOf(a, b))

        assertTrue(summary.hasElevationDifference)
        assertEquals(29.0, summary.totalElevationGainMeters, 0.001)
        assertEquals(0.0, summary.totalElevationLossMeters, 0.001)
        assertTrue(summary.totalSlopeMeters > summary.totalHorizontalMeters)
        val expectedHypot = DistanceMath.slopeDistanceMeters(summary.totalHorizontalMeters, 29.0)
        assertEquals(expectedHypot, summary.totalSlopeMeters, 0.001)
    }

    @Test
    fun `summarize adds manual slope height onto flat points`() {
        val a = MeasurePoint(1L, "A", -6.91750, 107.61910, elevationMeters = 100.0)
        val b = MeasurePoint(2L, "B", -6.91750, 107.61982, elevationMeters = 100.0)
        val summary = DistanceMath.summarize(listOf(a, b), manualSlopeHeightMeters = 30.0)

        assertTrue(summary.hasElevationDifference)
        assertEquals(30.0, summary.manualSlopeHeightMeters, 0.001)
        val expectedSlope = DistanceMath.slopeDistanceMeters(summary.totalHorizontalMeters, 30.0)
        assertEquals(expectedSlope, summary.totalSlopeMeters, 0.001)
        assertTrue(summary.totalSlopeMeters > summary.totalHorizontalMeters)
    }

    @Test
    fun `formatDistanceValue switches between Meter and Kilometer`() {
        val (mNum, mUnit) = DistanceMath.formatDistanceValue(15.4)
        assertEquals("15.40", mNum)
        assertEquals("Meter", mUnit)

        val (kmNum, kmUnit) = DistanceMath.formatDistanceValue(1250.0)
        assertEquals("1.25", kmNum)
        assertEquals("Kilometer", kmUnit)
    }

    @Test
    fun `pointLabelForIndex handles beyond Z`() {
        assertEquals("A", DistanceMath.pointLabelForIndex(0))
        assertEquals("Z", DistanceMath.pointLabelForIndex(25))
        assertEquals("AA", DistanceMath.pointLabelForIndex(26))
    }
}
