package com.example.catchcheck.measurement

import com.example.catchcheck.calibration.CalibrationOutput
import com.example.catchcheck.calibration.CalibrationStatus
import com.example.catchcheck.calibration.MatSize
import org.junit.Assert.*
import org.junit.Test

/**
 * Pure-JVM unit tests for the measurement engine. No Android, no OpenCV.
 */
class MeasurementEngineTest {

    // -----------------------------------------------------------------------
    // Coordinate conversion
    // -----------------------------------------------------------------------

    @Test
    fun `rectifiedPxToPhysicalMm converts with unit scales`() {
        val (px, py) = rectifiedPxToPhysicalMm(300.0, 150.0, 1.0, 1.0)
        assertEquals(100.0, px, 1e-9)  // 300 px / 3 px/mm = 100 mm
        assertEquals(50.0, py, 1e-9)   // 150 px / 3 px/mm =  50 mm
    }

    @Test
    fun `rectifiedPxToPhysicalMm applies anisotropic scale`() {
        val (px, py) = rectifiedPxToPhysicalMm(300.0, 150.0, 1.02, 1.08)
        assertEquals(102.0, px, 1e-9)   // 300/3 * 1.02 = 100 * 1.02 = 102
        assertEquals(54.0, py, 1e-9)    // 150/3 * 1.08 =  50 * 1.08 =  54
    }

    @Test
    fun `rectifiedPxToPhysicalMm origin is zero`() {
        val (px, py) = rectifiedPxToPhysicalMm(0.0, 0.0, 1.5, 2.0)
        assertEquals(0.0, px, 1e-9)
        assertEquals(0.0, py, 1e-9)
    }

    // -----------------------------------------------------------------------
    // Length computation — known distances
    // -----------------------------------------------------------------------

    @Test
    fun `computeLengthMm horizontal distance with unit scales`() {
        // 300 px horizontal = 100 design-mm = 100 physical-mm
        val len = computeLengthMm(100.0, 100.0, 400.0, 100.0, 1.0, 1.0)
        assertEquals(100.0, len, 1e-9)
    }

    @Test
    fun `computeLengthMm vertical distance with unit scales`() {
        // 210 px vertical = 70 design-mm = 70 physical-mm
        val len = computeLengthMm(100.0, 100.0, 100.0, 310.0, 1.0, 1.0)
        assertEquals(70.0, len, 1e-9)
    }

    @Test
    fun `computeLengthMm diagonal distance`() {
        // 300 px horizontal, 210 px vertical
        // physical: 100 mm horizontal, 70 mm vertical
        // length = sqrt(100^2 + 70^2) = sqrt(10000 + 4900) = sqrt(14900) ≈ 122.065...
        val len = computeLengthMm(100.0, 100.0, 400.0, 310.0, 1.0, 1.0)
        assertEquals(122.06555, len, 1e-4)
    }

    @Test
    fun `computeLengthMm with anisotropic scale horizontal`() {
        val len = computeLengthMm(100.0, 100.0, 400.0, 100.0, 1.02, 1.08)
        // dx = 300 px → 300 * 1.02 / 3 = 102 mm, dy = 0
        assertEquals(102.0, len, 1e-9)
    }

    @Test
    fun `computeLengthMm with anisotropic scale vertical`() {
        val len = computeLengthMm(100.0, 100.0, 100.0, 310.0, 1.02, 1.08)
        // dx = 0, dy = 210 px → 210 * 1.08 / 3 = 75.6 mm
        assertEquals(75.6, len, 1e-9)
    }

    @Test
    fun `computeLengthMm is symmetric`() {
        val a = computeLengthMm(100.0, 200.0, 400.0, 350.0, 1.0, 1.0)
        val b = computeLengthMm(400.0, 350.0, 100.0, 200.0, 1.0, 1.0)
        assertEquals(a, b, 1e-9)
    }

    @Test
    fun `computeLengthMm zero length`() {
        val len = computeLengthMm(150.0, 150.0, 150.0, 150.0, 1.0, 1.0)
        assertEquals(0.0, len, 1e-9)
    }

    // -----------------------------------------------------------------------
    // Rotated endpoints (same distance, different orientation)
    // -----------------------------------------------------------------------

    @Test
    fun `computeLengthMm rotation invariant with isotropic scale`() {
        // A 100-mm segment measured at 0° (horizontal).
        val horizontal = computeLengthMm(100.0, 100.0, 400.0, 100.0, 1.0, 1.0)
        // Same length rotated (3-4-5 triangle in design pixels: 180 px H, 240 px V).
        // Design: 180/3=60mm H, 240/3=80mm V → sqrt(60^2+80^2)=100mm.
        val rotated = computeLengthMm(100.0, 100.0, 280.0, 340.0, 1.0, 1.0)
        assertEquals(horizontal, rotated, 1e-9)
        assertEquals(100.0, rotated, 1e-9)
    }

    // -----------------------------------------------------------------------
    // Invalid calibration rejection
    // -----------------------------------------------------------------------

    private fun makeOutput(status: CalibrationStatus): CalibrationOutput =
        CalibrationOutput.failed("CAL-TEST", MatSize.A4, status, "test")

    @Test
    fun `isCalibrationValidForMeasurement true for OK status`() {
        // Build a minimal OK output.
        val ok = CalibrationOutput(
            calibrationId = "CAL-TEST",
            matSize = MatSize.A4,
            status = CalibrationStatus.OK,
            message = "ok",
            detectedIds = listOf(0, 1, 2, 3),
            missingIds = emptyList(),
            homographyMat2Img = DoubleArray(9),
            homographyImg2Mat = DoubleArray(9),
            residualPx = 0.5,
            residualMm = 0.2,
            scaleX = 1.0,
            scaleY = 1.0,
        )
        assertTrue(isCalibrationValidForMeasurement(ok))
    }

    @Test
    fun `isCalibrationValidForMeasurement false for MISSING_MARKERS`() {
        assertFalse(isCalibrationValidForMeasurement(makeOutput(CalibrationStatus.MISSING_MARKERS)))
    }

    @Test
    fun `isCalibrationValidForMeasurement false for INVALID_GEOMETRY`() {
        assertFalse(isCalibrationValidForMeasurement(makeOutput(CalibrationStatus.INVALID_GEOMETRY)))
    }

    @Test
    fun `isCalibrationValidForMeasurement false for RESIDUAL_TOO_HIGH`() {
        assertFalse(isCalibrationValidForMeasurement(makeOutput(CalibrationStatus.RESIDUAL_TOO_HIGH)))
    }

    @Test
    fun `isCalibrationValidForMeasurement false for SCALE_INCONSISTENT`() {
        assertFalse(isCalibrationValidForMeasurement(makeOutput(CalibrationStatus.SCALE_INCONSISTENT)))
    }

    @Test
    fun `isCalibrationValidForMeasurement false for NOT_LOADED`() {
        assertFalse(isCalibrationValidForMeasurement(makeOutput(CalibrationStatus.NOT_LOADED)))
    }

    @Test
    fun `isCalibrationValidForMeasurement false for FAILED`() {
        assertFalse(isCalibrationValidForMeasurement(makeOutput(CalibrationStatus.FAILED)))
    }

    // -----------------------------------------------------------------------
    // Endpoint adjustment: changing one endpoint changes length
    // -----------------------------------------------------------------------

    @Test
    fun `moving nose changes length`() {
        val original = computeLengthMm(100.0, 100.0, 400.0, 100.0, 1.0, 1.0) // 100 mm
        val moved = computeLengthMm(130.0, 100.0, 400.0, 100.0, 1.0, 1.0)    // 90 mm
        assertEquals(100.0, original, 1e-9)
        assertEquals(90.0, moved, 1e-9)
        assertNotEquals(original, moved, 1e-9)
    }

    @Test
    fun `moving tail changes length`() {
        val original = computeLengthMm(100.0, 100.0, 400.0, 100.0, 1.0, 1.0) // 100 mm
        val moved = computeLengthMm(100.0, 100.0, 430.0, 100.0, 1.0, 1.0)    // 110 mm
        assertEquals(100.0, original, 1e-9)
        assertEquals(110.0, moved, 1e-9)
        assertNotEquals(original, moved, 1e-9)
    }

    @Test
    fun `moving both endpoints preserves or changes length predictably`() {
        val original = computeLengthMm(100.0, 100.0, 400.0, 100.0, 1.0, 1.0) // 100 mm
        // Shift both by same amount → same length.
        val shifted = computeLengthMm(150.0, 150.0, 450.0, 150.0, 1.0, 1.0)
        assertEquals(original, shifted, 1e-9)
    }

    // -----------------------------------------------------------------------
    // Unit conversions
    // -----------------------------------------------------------------------

    @Test
    fun `mmToCm converts correctly`() {
        assertEquals(0.0, mmToCm(0.0), 1e-9)
        assertEquals(1.0, mmToCm(10.0), 1e-9)
        assertEquals(12.345, mmToCm(123.45), 1e-9)
    }

    // -----------------------------------------------------------------------
    // createMeasurement validates calibration
    // -----------------------------------------------------------------------

    @Test(expected = IllegalArgumentException::class)
    fun `createMeasurement throws for invalid calibration`() {
        val bad = makeOutput(CalibrationStatus.MISSING_MARKERS)
        createMeasurement(bad, MeasurementConvention.DEFAULT, 100.0, 100.0, 400.0, 100.0)
    }

    @Test
    fun `createMeasurement succeeds for valid calibration`() {
        val ok = CalibrationOutput(
            calibrationId = "CAL-TEST01",
            matSize = MatSize.A4,
            status = CalibrationStatus.OK,
            message = "ok",
            detectedIds = listOf(0, 1, 2, 3),
            missingIds = emptyList(),
            homographyMat2Img = DoubleArray(9),
            homographyImg2Mat = DoubleArray(9),
            residualPx = 0.5,
            residualMm = 0.176,
            scaleX = 1.02,
            scaleY = 1.02,
        )
        val m = createMeasurement(ok, MeasurementConvention.DEFAULT, 100.0, 100.0, 400.0, 100.0)
        assertEquals("CAL-TEST01", m.calibrationId)
        assertEquals("A4", m.matSizeLabel)
        assertEquals(MeasurementConvention.STRAIGHT_LINE_TOTAL, m.convention)
        // 300 px / 3 px-per-mm * 1.02 = 102 mm
        assertEquals(102.0, m.lengthMm, 1e-9)
        assertEquals(10.2, m.lengthCm, 1e-9)
        assertEquals(1.02, m.scaleX, 1e-9)
        assertEquals(1.02, m.scaleY, 1e-9)
        assertEquals(0.176, m.calibrationResidualMm, 1e-9)
        assertTrue(m.measurementId.startsWith("MEA-"))
    }

    // -----------------------------------------------------------------------
    // Labels
    // -----------------------------------------------------------------------

    @Test
    fun `experimental measurement label is exact`() {
        assertEquals(
            "Experimental measurement, not yet validated against tape measurements.",
            EXPERIMENTAL_MEASUREMENT_LABEL,
        )
    }
}
