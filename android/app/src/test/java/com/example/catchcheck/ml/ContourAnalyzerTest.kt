package com.example.catchcheck.ml

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-JVM unit tests for [ContourAnalyzer.computePCA] (no OpenCV dependency).
 * The contour-extraction tests require OpenCV and go in instrumented tests.
 */
class ContourAnalyzerTest {

    // ------------------------------------------------------------------
    // computePCA — basic shapes
    // ------------------------------------------------------------------

    @Test
    fun `computePCA on horizontal rectangle returns horizontal axis`() {
        // 10×2 rectangle: longer along X.
        val points = listOf(
            ContourAnalyzer.PxPoint(0.0, 0.0), ContourAnalyzer.PxPoint(10.0, 0.0),
            ContourAnalyzer.PxPoint(10.0, 2.0), ContourAnalyzer.PxPoint(0.0, 2.0),
        )
        val pca = ContourAnalyzer.computePCA(points)!!
        // Axis should be nearly horizontal (angle close to 0).
        val angleDeg = Math.toDegrees(pca.angleRad.toDouble())
        assertTrue("expected angle near 0°, got $angleDeg", abs(angleDeg) < 10.0 || abs(angleDeg - 180.0) < 10.0)

        // First eigenvalue much larger than second (elongated).
        val ratio = pca.eigenvalues.second / pca.eigenvalues.first
        assertTrue("elongation ratio $ratio should be < 0.3 for a rectangle", ratio < 0.3)
    }

    @Test
    fun `computePCA on vertical rectangle returns vertical axis`() {
        // 2×10 rectangle: longer along Y.
        val points = listOf(
            ContourAnalyzer.PxPoint(0.0, 0.0), ContourAnalyzer.PxPoint(2.0, 0.0),
            ContourAnalyzer.PxPoint(2.0, 10.0), ContourAnalyzer.PxPoint(0.0, 10.0),
        )
        val pca = ContourAnalyzer.computePCA(points)!!
        // Axis should be nearly vertical (angle close to ±π/2).
        val angleDeg = Math.toDegrees(pca.angleRad.toDouble())
        val diffFrom90 = abs(abs(angleDeg) - 90.0)
        assertTrue("expected angle near ±90°, got $angleDeg (diff $diffFrom90)", diffFrom90 < 10.0)

        val ratio = pca.eigenvalues.second / pca.eigenvalues.first
        assertTrue("elongation ratio $ratio should be < 0.3", ratio < 0.3)
    }

    @Test
    fun `computePCA on diagonal line has strong first component`() {
        // Points along a 45° line.
        val points = (0..20).map { i ->
            ContourAnalyzer.PxPoint(i.toDouble(), i.toDouble())
        }
        val pca = ContourAnalyzer.computePCA(points)!!
        // Angle should be near 45° (π/4).
        val angleDeg = Math.toDegrees(pca.angleRad.toDouble()).let { a ->
            var na = a % 180.0
            if (na < 0) na += 180.0
            na
        }
        val diffFrom45 = abs(angleDeg - 45.0)
        assertTrue("expected angle near 45°, got $angleDeg", diffFrom45 < 5.0)

        // Very strong elongation.
        val ratio = pca.eigenvalues.second / pca.eigenvalues.first
        assertTrue("elongation ratio $ratio should be near 0", ratio < 0.001)
    }

    @Test
    fun `computePCA on circle has balanced eigenvalues`() {
        // Circle approximation: 36 points.
        val points = (0 until 36).map { i ->
            val a = 2.0 * PI * i / 36
            ContourAnalyzer.PxPoint(cos(a) * 5.0, sin(a) * 5.0)
        }
        val pca = ContourAnalyzer.computePCA(points)!!
        val ratio = pca.eigenvalues.second / pca.eigenvalues.first
        // For a circle, eigenvalues should be nearly equal.
        assertTrue("circle elongation ratio $ratio should be > 0.85", ratio > 0.85)
    }

    @Test
    fun `computePCA centroid is correct`() {
        val points = listOf(
            ContourAnalyzer.PxPoint(1.0, 2.0), ContourAnalyzer.PxPoint(3.0, 4.0),
            ContourAnalyzer.PxPoint(5.0, 6.0), ContourAnalyzer.PxPoint(7.0, 8.0),
        )
        val pca = ContourAnalyzer.computePCA(points)!!
        assertEquals(4.0, pca.centerX, 1e-9)
        assertEquals(5.0, pca.centerY, 1e-9)
    }

    // ------------------------------------------------------------------
    // Edge cases
    // ------------------------------------------------------------------

    @Test
    fun `computePCA returns null for empty list`() {
        assertNull(ContourAnalyzer.computePCA(emptyList()))
    }

    @Test
    fun `computePCA returns null for single point`() {
        assertNull(ContourAnalyzer.computePCA(listOf(ContourAnalyzer.PxPoint(3.0, 4.0))))
    }

    @Test
    fun `computePCA works for two points`() {
        val pca = ContourAnalyzer.computePCA(
            listOf(ContourAnalyzer.PxPoint(0.0, 0.0), ContourAnalyzer.PxPoint(6.0, 0.0))
        )!!
        assertEquals(3.0, pca.centerX, 1e-9)
        assertEquals(0.0, pca.centerY, 1e-9)
    }

    @Test
    fun `computePCA eigenvalues sum equals variance trace`() {
        val points = listOf(
            ContourAnalyzer.PxPoint(1.0, 0.0), ContourAnalyzer.PxPoint(4.0, 2.0),
            ContourAnalyzer.PxPoint(7.0, 1.0), ContourAnalyzer.PxPoint(2.0, 3.0),
            ContourAnalyzer.PxPoint(6.0, 4.0),
        )
        val pca = ContourAnalyzer.computePCA(points)!!

        val totalVar = pca.eigenvalues.first + pca.eigenvalues.second

        val cx = points.map { it.x }.average()
        val cy = points.map { it.y }.average()
        val varX = points.map { (it.x - cx) * (it.x - cx) }.average()
        val varY = points.map { (it.y - cy) * (it.y - cy) }.average()

        assertEquals(varX + varY, totalVar, 1e-9)
    }

    @Test
    fun `computePCA on shifted rectangle has same angle`() {
        val p1 = listOf(
            ContourAnalyzer.PxPoint(0.0, 0.0), ContourAnalyzer.PxPoint(10.0, 0.0),
            ContourAnalyzer.PxPoint(10.0, 2.0), ContourAnalyzer.PxPoint(0.0, 2.0),
        )
        val p2 = listOf(
            ContourAnalyzer.PxPoint(100.0, 200.0), ContourAnalyzer.PxPoint(110.0, 200.0),
            ContourAnalyzer.PxPoint(110.0, 202.0), ContourAnalyzer.PxPoint(100.0, 202.0),
        )
        val r1 = ContourAnalyzer.computePCA(p1)!!
        val r2 = ContourAnalyzer.computePCA(p2)!!
        assertEquals(r1.angleRad, r2.angleRad, 1e-9)
        assertEquals(r1.eigenvalues.first, r2.eigenvalues.first, 1e-9)
        assertEquals(r1.eigenvalues.second, r2.eigenvalues.second, 1e-9)
    }

    @Test
    fun `computePCA axis direction is consistent for mirrored shapes`() {
        val p1 = (0..10).map { i -> ContourAnalyzer.PxPoint(i.toDouble(), i.toDouble()) }
        val p2 = (0..10).map { i -> ContourAnalyzer.PxPoint(i.toDouble(), (-i).toDouble()) }
        val r1 = ContourAnalyzer.computePCA(p1)!!
        val r2 = ContourAnalyzer.computePCA(p2)!!
        val a1 = r1.angleRad
        val a2 = r2.angleRad
        assertTrue("expected symmetric angles, got $a1 and $a2", abs(abs(a1) - abs(a2)) < 1e-9)
    }

    // ------------------------------------------------------------------
    // Quality thresholds
    // ------------------------------------------------------------------

    @Test
    fun `MIN_CONTOUR_POINTS is a positive integer`() {
        assertTrue(ContourQuality.MIN_CONTOUR_POINTS > 0)
    }

    @Test
    fun `MAX_ELONGATION_RATIO is between 0 and 1`() {
        assertTrue(ContourQuality.MAX_ELONGATION_RATIO in 0.0..1.0)
    }

    @Test
    fun `MIN_FOREGROUND_PERCENT is between 0 and 100`() {
        assertTrue(ContourQuality.MIN_FOREGROUND_PERCENT in 0..100)
    }
}
