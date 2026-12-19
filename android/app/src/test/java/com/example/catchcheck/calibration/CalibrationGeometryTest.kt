package com.example.catchcheck.calibration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * Pure-geometry unit tests for the calibration maths. No OpenCV, no Android —
 * these assert the world/homography/residual/scale conventions match
 * `tools/make_mat.py`.
 */
class CalibrationGeometryTest {

    // --- Designed mat geometry matches make_mat.py README --------------------

    @Test
    fun a4_designed_geometry_matches_makeMat() {
        val d = MatSize.A4.designed
        assertEquals(297.0, d.pageW, 1e-9)
        assertEquals(210.0, d.pageH, 1e-9)
        assertEquals(50.0, d.markerMm, 1e-9)
        assertEquals(217.0, d.hSpacingMm, 1e-9)
        assertEquals(130.0, d.vSpacingMm, 1e-9)

        // Centre positions from the README table: ID0 (40,40), ID1 (257,40),
        // ID2 (257,170), ID3 (40,170).
        val c = d.markerCentreMm
        assertEquals(40.0, c[0]!!.first, 1e-9); assertEquals(40.0, c[0]!!.second, 1e-9)
        assertEquals(257.0, c[1]!!.first, 1e-9); assertEquals(40.0, c[1]!!.second, 1e-9)
        assertEquals(257.0, c[2]!!.first, 1e-9); assertEquals(170.0, c[2]!!.second, 1e-9)
        assertEquals(40.0, c[3]!!.first, 1e-9); assertEquals(170.0, c[3]!!.second, 1e-9)
    }

    @Test
    fun a3_designed_geometry_matches_makeMat() {
        val d = MatSize.A3.designed
        assertEquals(420.0, d.pageW, 1e-9)
        assertEquals(297.0, d.pageH, 1e-9)
        assertEquals(60.0, d.markerMm, 1e-9)
        assertEquals(320.0, d.hSpacingMm, 1e-9)
        assertEquals(197.0, d.vSpacingMm, 1e-9)

        val c = d.markerCentreMm
        assertEquals(50.0, c[0]!!.first, 1e-9); assertEquals(50.0, c[0]!!.second, 1e-9)
        assertEquals(370.0, c[1]!!.first, 1e-9); assertEquals(50.0, c[1]!!.second, 1e-9)
        assertEquals(370.0, c[2]!!.first, 1e-9); assertEquals(247.0, c[2]!!.second, 1e-9)
        assertEquals(50.0, c[3]!!.first, 1e-9); assertEquals(247.0, c[3]!!.second, 1e-9)
    }

    // --- World corner generation ----------------------------------------------

    @Test
    fun worldCorners_are_4x4_in_tlTrBrBl_order() {
        for (size in MatSize.entries) {
            val corners = worldMarkerCornersMm(size.designed)
            assertEquals(4, corners.size)
            for (id in 0..3) {
                val c = corners[id]!!
                assertEquals(4, c.size)
                val s = size.designed.markerMm
                // TL, TR, BR, BL of a square: each successive corner differs
                // in exactly one coordinate by the marker size.
                assertEquals(c[0][0] + s, c[1][0], 1e-9); assertEquals(c[0][1], c[1][1], 1e-9)
                assertEquals(c[1][0], c[2][0], 1e-9); assertEquals(c[1][1] + s, c[2][1], 1e-9)
                assertEquals(c[0][0], c[3][0], 1e-9); assertEquals(c[0][1] + s, c[3][1], 1e-9)
            }
        }
    }

    // --- Homography solve / apply round trip ----------------------------------

    @Test
    fun homography_solve_and_apply_roundTrips_randomMatrices() {
        val rng = Random(1234)
        // Build random design-mm source points (16 points).
        val src = List(16) {
            doubleArrayOf(rng.nextDouble() * 400.0, rng.nextDouble() * 300.0)
        }
        // A random perspective homography (well-conditioned).
        val trueH = doubleArrayOf(
            1.0, 0.1, 50.0,
            -0.05, 1.0, 30.0,
            0.0001, -0.0002, 1.0,
        )
        val dst = applyHomography(trueH, src)

        val solved = solveHomographyDlt(src, dst)
        // Re-apply solved H to src; should recover dst up to scale.
        val recovered = applyHomography(solved, src)
        for (i in src.indices) {
            assertEquals(dst[i][0], recovered[i][0], 1e-3)
            assertEquals(dst[i][1], recovered[i][1], 1e-3)
        }
        // Element-wise closeness to a scaled version of trueH.
        assertTrue(homographyMaxAbsDiff(normalised(trueH), normalised(solved)) < 1e-2)
    }

    @Test
    fun invertHomography_roundTrips() {
        val h = doubleArrayOf(
            1.2, 0.0, 40.0,
            0.0, 0.9, 12.0,
            0.00005, 0.0, 1.0,
        )
        val inv = invertHomography(h)
        val p = doubleArrayOf(123.0, 77.0)
        val q = applyHomographyToPoint(h, p[0], p[1])
        val r = applyHomographyToPoint(inv, q[0], q[1])
        assertEquals(p[0], r[0], 1e-6)
        assertEquals(p[1], r[1], 1e-6)
    }

    // --- Reprojection residual -------------------------------------------------

    @Test
    fun reprojectionResidual_isZero_forExactFit() {
        // Use the real A4 world corners and a known homography.
        val size = MatSize.A4
        val world = worldMarkerCornersMm(size.designed)
        val (worldPts, _) = flattenCorners(world, world) // image == world for a trivial H
        val identity = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        assertEquals(0.0, reprojectionResidualPx(identity, worldPts, worldPts), 1e-9)
        assertEquals(0.0, reprojectionResidualMm(identity, worldPts, worldPts), 1e-9)
    }

    @Test
    fun reprojectionResidualMm_scalesWithCornerOffset() {
        val size = MatSize.A4
        val world = worldMarkerCornersMm(size.designed)
        val (worldPts, _) = flattenCorners(world, world)
        val identity = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
        // Shift every "detected" corner by 3 px in x; with identity the residual
        // in mm equals the shift (since scale is 1 mm/px for identity).
        val offset = worldPts.map { doubleArrayOf(it[0] + 3.0, it[1]) }
        assertEquals(3.0, reprojectionResidualPx(identity, worldPts, offset), 1e-6)
        assertEquals(3.0, reprojectionResidualMm(identity, worldPts, offset), 1e-6)
    }

    // --- Print-scale correction -------------------------------------------------

    @Test
    fun scaleFactors_fromActualVsDesigned() {
        val p = MatCalibrationProfile(
            matSize = MatSize.A4,
            actualMarkerMm = 51.0,
            actualHSpacingMm = 221.34,   // 217 * 1.02
            actualVSpacingMm = 132.6,    // 130 * 1.02
        )
        assertEquals(1.02, p.scaleX, 1e-9)
        assertEquals(1.02, p.scaleY, 1e-9)
        assertEquals(1.02, p.markerScale, 1e-9)
        assertEquals(0.0, p.markerScaleDisagreement, 1e-9)
    }

    @Test
    fun anisotropicPrint_keepsSeparateScales() {
        val p = MatCalibrationProfile(
            matSize = MatSize.A4,
            actualHSpacingMm = 217.0,    // no horizontal stretch
            actualVSpacingMm = 140.4,    // 130 * 1.08 vertical stretch
        )
        assertEquals(1.0, p.scaleX, 1e-9)
        assertEquals(1.08, p.scaleY, 1e-9)
    }

    @Test
    fun physicalLengthMm_appliesAnisotropicScale() {
        val a = doubleArrayOf(0.0, 0.0)
        val b = doubleArrayOf(100.0, 0.0) // horizontal
        assertEquals(100.0, physicalLengthMm(a, b, 1.0, 1.0), 1e-9)
        assertEquals(102.0, physicalLengthMm(a, b, 1.02, 1.0), 1e-9)
        val c = doubleArrayOf(0.0, 100.0) // vertical
        assertEquals(108.0, physicalLengthMm(a, c, 1.02, 1.08), 1e-9)
    }

    // --- Profile validation ------------------------------------------------------

    @Test(expected = IllegalArgumentException::class)
    fun designedMat_rejects_mismatchedSpacing() {
        DesignedMat(
            pageW = 297.0, pageH = 210.0, markerMm = 50.0,
            hSpacingMm = 999.0, vSpacingMm = 130.0, marginMm = 15.0, quietZoneMm = 10.0,
        )
    }

    @Test
    fun profileId_isStableAndPrefixed() {
        val p1 = MatCalibrationProfile()
        val p2 = MatCalibrationProfile()
        assertTrue(p1.calibrationId.startsWith("CAL-"))
        assertTrue(p1.calibrationId != p2.calibrationId)
    }

    private fun normalised(h: DoubleArray): DoubleArray {
        val out = h.copyOf()
        if (abs(out[8]) > 1e-12) for (i in out.indices) out[i] /= out[8]
        return out
    }
}