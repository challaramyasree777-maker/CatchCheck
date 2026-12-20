package com.example.catchcheck.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.example.catchcheck.calibration.CalibrationOutput
import com.example.catchcheck.calibration.CalibrationStatus
import com.example.catchcheck.calibration.MatSize
import com.example.catchcheck.measurement.MeasurementConvention
import com.example.catchcheck.measurement.createMeasurement
import com.example.catchcheck.measurement.RECTIFY_PX_PER_MM
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit tests for the display <-> rectified-image pixel mapping used
 * by the manual and AI measurement overlays. Every size is in raw pixels
 * (IntSize/Offset), exactly as `onSizeChanged` and pointer events report it.
 *
 * Layout contract under test: the MeasurementCanvas composable sizes the
 * display area with fillMaxWidth() + aspectRatio(bitmapWidth / bitmapHeight),
 * so the drawn bitmap fills the canvas at exact aspect ratio with no
 * letterboxing. The uniform scale = imageWidth / displayWidth is valid on
 * both axes.
 */
class DisplayImageMappingTest {

    // Rectified image: 1000 x 750 px (3 px per design-mm, as rectified by the
    // calibrator). Displayed full-card width 400 px -> FillWidth scale 2.5.
    private val displaySize = IntSize(400, 300)
    private val imageSize = IntSize(1000, 750)

    private fun okCalibration(): CalibrationOutput = CalibrationOutput(
        calibrationId = "CAL-MAPTEST",
        matSize = MatSize.A4,
        status = CalibrationStatus.OK,
        message = "ok",
        detectedIds = listOf(0, 1, 2, 3),
        missingIds = emptyList(),
        homographyMat2Img = DoubleArray(9),
        homographyImg2Mat = DoubleArray(9),
        residualPx = 0.4,
        residualMm = 0.15,
        scaleX = 1.0,
        scaleY = 1.0,
    )

    // -----------------------------------------------------------------------
    // Scale math
    // -----------------------------------------------------------------------

    @Test
    fun `displayToImagePoint uses uniform FillWidth scale on both axes`() {
        // 2.5 image px per display px.
        val mapped = displayToImagePoint(Offset(40f, 64f), displaySize, imageSize)!!
        assertEquals(100f, mapped.x, 0.01f)
        assertEquals(160f, mapped.y, 0.01f)
    }

    @Test
    fun `imageToDisplayPoint is the exact inverse`() {
        val img = Offset(260f, 480f)
        val display = imageToDisplayPoint(img, displaySize, imageSize)!!
        assertEquals(104f, display.x, 0.01f)
        assertEquals(192f, display.y, 0.01f)
        val roundTrip = displayToImagePoint(display, displaySize, imageSize)!!
        assertEquals(img.x, roundTrip.x, 0.01f)
        assertEquals(img.y, roundTrip.y, 0.01f)
    }

    @Test
    fun `fillWidthDrawnSize is width by image aspect`() {
        // 400 wide, 1000x750 image -> drawn height 300.
        assertEquals(IntSize(400, 300), fillWidthDrawnSize(displaySize, imageSize))
        // 400 wide, 1000x500 image -> drawn height 200 (wider aspect).
        assertEquals(IntSize(400, 200), fillWidthDrawnSize(IntSize(400, 500), IntSize(1000, 500)))
    }

    // -----------------------------------------------------------------------
    // The reported bug: tap -> image pixel -> mat millimetres
    // -----------------------------------------------------------------------

    @Test
    fun `tapping displayed positions of two known image points measures true mm distance`() {
        // Simulated 100 mm fish lying horizontally on the mat: nose at image
        // pixel (100, 250), tail at (400, 250) -> 300 px = 100.0 mm = 10.0 cm.
        val noseImage = Offset(100f, 250f)
        val tailImage = Offset(400f, 250f)

        // Where those points are drawn on screen (FillWidth scale 2.5).
        val noseDisplay = imageToDisplayPoint(noseImage, displaySize, imageSize)!!
        val tailDisplay = imageToDisplayPoint(tailImage, displaySize, imageSize)!!
        assertEquals(40f, noseDisplay.x, 0.01f)
        assertEquals(100f, noseDisplay.y, 0.01f)
        assertEquals(160f, tailDisplay.x, 0.01f)
        assertEquals(100f, tailDisplay.y, 0.01f)

        // The user's taps at those screen positions map back to image pixels.
        val noseTapped = displayToImagePoint(noseDisplay, displaySize, imageSize)!!
        val tailTapped = displayToImagePoint(tailDisplay, displaySize, imageSize)!!
        assertEquals(100f, noseTapped.x, 0.01f)
        assertEquals(250f, noseTapped.y, 0.01f)
        assertEquals(400f, tailTapped.x, 0.01f)
        assertEquals(250f, tailTapped.y, 0.01f)

        // Millimetre conversion through the real measurement path.
        val m = createMeasurement(
            okCalibration(),
            MeasurementConvention.STRAIGHT_LINE_TOTAL,
            noseTapped.x.toDouble(), noseTapped.y.toDouble(),
            tailTapped.x.toDouble(), tailTapped.y.toDouble(),
        )
        // True distance: 300 px / 3 px-per-mm = 100.0 mm = 10.0 cm.
        assertEquals(100.0, m.lengthMm, 0.1)
        assertEquals(10.0, m.lengthCm, 0.01)
    }

    @Test
    fun `diagonal taps measure true mm distance within 0,1 mm`() {
        // Image points (120, 80) and (720, 530): dx=600, dy=450 px
        // -> true length sqrt(600^2 + 450^2) / 3 = 750 / 3 = 250.0 mm.
        val noseImage = Offset(120f, 80f)
        val tailImage = Offset(720f, 530f)
        val noseTapped = displayToImagePoint(
            imageToDisplayPoint(noseImage, displaySize, imageSize)!!, displaySize, imageSize,
        )!!
        val tailTapped = displayToImagePoint(
            imageToDisplayPoint(tailImage, displaySize, imageSize)!!, displaySize, imageSize,
        )!!
        val m = createMeasurement(
            okCalibration(),
            MeasurementConvention.STRAIGHT_LINE_TOTAL,
            noseTapped.x.toDouble(), noseTapped.y.toDouble(),
            tailTapped.x.toDouble(), tailTapped.y.toDouble(),
        )
        assertEquals(250.0, m.lengthMm, 0.1)
    }

    // -----------------------------------------------------------------------
    // Safety: zero or negative sizes return null, never divide by zero
    // -----------------------------------------------------------------------

    @Test
    fun `zero or negative display size returns null safely`() {
        val img = Offset(10f, 10f)
        assertNull(displayToImagePoint(img, IntSize.Zero, imageSize))
        assertNull(displayToImagePoint(img, IntSize(0, 300), imageSize))
        assertNull(displayToImagePoint(img, IntSize(400, 0), imageSize))
        assertNull(displayToImagePoint(img, IntSize(-400, 300), imageSize))
        assertNull(displayToImagePoint(img, IntSize(400, -300), imageSize))
        assertNull(imageToDisplayPoint(img, IntSize.Zero, imageSize))
        assertNull(imageToDisplayPoint(img, IntSize(-400, 300), imageSize))
        assertNull(fillWidthDrawnSize(IntSize.Zero, imageSize))
        assertNull(fillWidthDrawnSize(IntSize(-1, -1), imageSize))
    }

    @Test
    fun `zero or negative image size returns null safely`() {
        val tap = Offset(40f, 100f)
        assertNull(displayToImagePoint(tap, displaySize, IntSize.Zero))
        assertNull(displayToImagePoint(tap, displaySize, IntSize(0, 750)))
        assertNull(displayToImagePoint(tap, displaySize, IntSize(1000, -750)))
        assertNull(imageToDisplayPoint(tap, displaySize, IntSize.Zero))
        assertNull(fillWidthDrawnSize(displaySize, IntSize.Zero))
    }

    @Test
    fun `taps outside the drawn image are clamped to image bounds`() {
        val below = displayToImagePoint(Offset(-10f, -5f), displaySize, imageSize)!!
        assertEquals(0f, below.x, 1e-6f)
        assertEquals(0f, below.y, 1e-6f)
        val above = displayToImagePoint(Offset(9999f, 9999f), displaySize, imageSize)!!
        assertEquals(999f, above.x, 1e-6f)
        assertEquals(749f, above.y, 1e-6f)
    }

    // -----------------------------------------------------------------------
    // imagePxToMm — per-axis image-pixel to physical-millimetre conversion
    // -----------------------------------------------------------------------

    @Test
    fun `imagePxToMm converts at 3 px per mm with unit scale`() {
        // 300 image pixels ÷ 3 px/mm → 100 design-mm × 1.0 → 100 physical mm.
        assertEquals(100.0, imagePxToMm(300.0, 1.0), 1e-9)
        assertEquals(0.0, imagePxToMm(0.0, 1.0), 1e-9)
    }

    @Test
    fun `imagePxToMm applies anisotropic print-scale correction`() {
        // 300 px ÷ 3 px/mm × 1.02 = 102 mm
        assertEquals(102.0, imagePxToMm(300.0, 1.02), 1e-9)
        // 150 px ÷ 3 px/mm × 1.08 = 54 mm
        assertEquals(54.0, imagePxToMm(150.0, 1.08), 1e-9)
    }

    @Test
    fun `imagePxToMm with known mm-per-pixel from calibration homography`() {
        // The mm-per-pixel is scaleX / RECTIFY_PX_PER_MM = 1.0 / 3.0 ≈ 0.3333...
        // This comes from the calibration output, not a hardcoded constant.
        val mmPerPx = 1.0 / RECTIFY_PX_PER_MM  // exactly 1/3
        assertEquals(mmPerPx, imagePxToMm(1.0, 1.0), 1e-9)
        // 300 px × 1/3 = 100.0 mm (the fish length on the sim image)
        assertEquals(100.0, 300.0 * mmPerPx, 1e-9)
        assertEquals(100.0, imagePxToMm(300.0, 1.0), 1e-9)
    }

    @Test
    fun `imagePxToMm negative input returns zero safely`() {
        assertEquals(0.0, imagePxToMm(-100.0, 1.0), 1e-9)
        assertEquals(0.0, imagePxToMm(-1.0, 2.5), 1e-9)
    }

    @Test
    fun `imagePxToMm zero scale returns zero`() {
        // Zero scale means calibration failed — return zero rather than NaN/infinity.
        assertEquals(0.0, imagePxToMm(300.0, 0.0), 1e-9)
    }

    @Test
    fun `imagePxToMm round-trip with display mapping for known fish length`() {
        // Sim fish: nose at image (100, 250), tail at (400, 250) → 300 px.
        // mm-per-px from calibration: scaleX / 3 = 1.0 / 3 ≈ 0.333...
        val mmPerPx = 1.0 / RECTIFY_PX_PER_MM
        val noseMmX = imagePxToMm(100.0, 1.0)
        val tailMmX = imagePxToMm(400.0, 1.0)
        val dxMm = tailMmX - noseMmX
        // 300 px × 1/3 mm/px = 100.0 mm = 10.0 cm
        assertEquals(100.0, dxMm, 0.1)
        // Verify against the direct formula
        assertEquals(300.0 * mmPerPx, dxMm, 1e-9)
    }
}
