package com.example.catchcheck.calibration

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.Utils
import org.opencv.calib3d.Calib3d
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.Dictionary
import org.opencv.objdetect.Objdetect
import kotlin.math.roundToInt

/**
 * On-device instrumented tests for the OpenCV native ArUco calibration path.
 *
 * These build synthetic mat images at runtime (no external assets) and drive
 * the real `ArUcoCalibrator` against them. They validate that the OpenCV
 * native library loads, ArUco detects the four markers, and the homography +
 * rectification + residual maths run correctly on the device.
 *
 * These are synthetic results and are NOT real-world accuracy claims.
 */
@RunWith(AndroidJUnit4::class)
class ArUcoCalibratorInstrumentedTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun loadNative() {
            assertTrue("OpenCV native library must load", ArUcoCalibrator.ensureLoaded())
        }
    }

    private val dictionary: Dictionary = Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50)

    // -------------------------------------------------------------------------
    // 1. Native library present
    // -------------------------------------------------------------------------

    @Test
    fun openCV_nativeLibrary_loads() {
        assertTrue(ArUcoCalibrator.ensureLoaded())
    }

    // -------------------------------------------------------------------------
    // 2. Positive: full mat, warped through a known homography
    // -------------------------------------------------------------------------

    @Test
    fun calibrate_detectsAllFourMarkers_underPerspectiveWarp() {
        val designed = MatSize.A4.designed
        val pxPerMm = 4.0
        val canvas = buildMatCanvas(designed, pxPerMm)

        println("ArUcoInst: canvas ${canvas.cols()}x${canvas.rows()}")

        // Warp the top-down canvas into a smaller, rotated, slightly
        // perspective-distorted "photo" using a known homography.
        val outW = 1280
        val outH = 960
        val src = MatOfPoint2f(
            Point(0.0, 0.0),
            Point(canvas.cols().toDouble(), 0.0),
            Point(canvas.cols().toDouble(), canvas.rows().toDouble()),
            Point(0.0, canvas.rows().toDouble()),
        )
        // A plausible camera viewpoint: off-centre, rotated, mildly key-stoned.
        val dst = MatOfPoint2f(
            Point(140.0, 90.0),
            Point(1160.0, 130.0),
            Point(1120.0, 850.0),
            Point(200.0, 810.0),
        )
        val hWorldCanvas2Img = Calib3d.findHomography(src, dst)
        val warped = Mat()
        Imgproc.warpPerspective(
            canvas, warped, hWorldCanvas2Img, Size(outW.toDouble(), outH.toDouble()),
            Imgproc.INTER_LINEAR, Core.BORDER_CONSTANT, Scalar(64.0, 64.0, 64.0),
        )
        val bitmap = matToRgbBitmap(warped)

        val profile = MatCalibrationProfile(matSize = MatSize.A4)
        val run = ArUcoCalibrator().calibrate(bitmap, profile)
        val output = run.output

        assertEquals(CalibrationStatus.OK, output.status)
        assertEquals(listOf(0, 1, 2, 3), output.detectedIds)
        assertEquals(emptyList<Int>(), output.missingIds)
        assertNotNull("rectified preview should be produced", run.rectifiedBitmap)
        assertEquals(9, output.homographyMat2Img.size)

        // Residual must be tiny for a noise-free synthetic mat.
        assertTrue(
            "residual ${output.residualMm} mm should be < 1 mm",
            output.residualMm < 1.0,
        )
        // Default profile: actual == designed, so scale is unity.
        assertEquals(1.0, output.scaleX, 1e-6)
        assertEquals(1.0, output.scaleY, 1e-6)

        // Independent check: the recovered mm->image homography must map a known
        // design-mm corner to (close to) its known warped image position.
        val cornerMm = designed.markerCentreMm[0]!!   // (40.0, 40.0) mm
        val canvasPx = Point(cornerMm.first * pxPerMm, cornerMm.second * pxPerMm)
        val expected = applyH(hWorldCanvas2Img, canvasPx)
        val actual = com.example.catchcheck.calibration.applyHomographyToPoint(
            output.homographyMat2Img, cornerMm.first, cornerMm.second,
        )
        val err = kotlin.math.hypot(actual[0] - expected.x, actual[1] - expected.y)
        assertTrue("homography corner error ${err}px should be < 5px", err < 5.0)

        bitmap.recycle()
        canvas.release(); warped.release(); src.release(); dst.release()
        hWorldCanvas2Img.release()
        run.rectifiedBitmap?.recycle()
    }

    // -------------------------------------------------------------------------
    // 3. Negative: a required marker is missing
    // -------------------------------------------------------------------------

    @Test
    fun calibrate_rejectsWhenMarkerMissing() {
        val designed = MatSize.A4.designed
        val canvas = buildMatCanvas(designed, 4.0, skipIds = setOf(2))
        val bitmap = matToRgbBitmap(canvas)

        val run = ArUcoCalibrator().calibrate(bitmap, MatCalibrationProfile(matSize = MatSize.A4))
        val output = run.output

        assertEquals(CalibrationStatus.MISSING_MARKERS, output.status)
        assertEquals(listOf(2), output.missingIds)
        assertTrue(output.detectedIds.containsAll(listOf(0, 1, 3)))

        bitmap.recycle()
        canvas.release()
    }

    // -------------------------------------------------------------------------
    // 4. Quality limit: anisotropic print-scale is rejected
    // -------------------------------------------------------------------------

    @Test
    fun calibrate_rejectsAnisotropicPrintScale() {
        val designed = MatSize.A4.designed
        val canvas = buildMatCanvas(designed, 4.0)
        val bitmap = matToRgbBitmap(canvas)

        // Deliberately inconsistent user-entered print measurements
        // (vertical spacing claimed 5% longer than the marker implies).
        val profile = MatCalibrationProfile(
            matSize = MatSize.A4,
            actualHSpacingMm = 217.0,
            actualVSpacingMm = 136.5,   // 130 * 1.05
        )
        val run = ArUcoCalibrator().calibrate(bitmap, profile)
        assertEquals(CalibrationStatus.SCALE_INCONSISTENT, run.output.status)

        bitmap.recycle()
        canvas.release()
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /** Draw the four (or subset) markers at their design positions with quiet zones. */
    private fun buildMatCanvas(
        designed: DesignedMat,
        pxPerMm: Double,
        skipIds: Set<Int> = emptySet(),
    ): Mat {
        val w = (designed.pageW * pxPerMm).roundToInt()
        val h = (designed.pageH * pxPerMm).roundToInt()
        val canvas = Mat(h, w, CvType.CV_8UC3, Scalar(232.0, 232.0, 232.0))
        val markerPx = (designed.markerMm * pxPerMm).roundToInt()
        val qzPx = (designed.quietZoneMm * pxPerMm).roundToInt()

        for (id in 0..3) {
            if (id in skipIds) continue
            val tl = designed.markerTopLeftMm[id]!!
            val x0 = (tl.first * pxPerMm).roundToInt()
            val y0 = (tl.second * pxPerMm).roundToInt()

            // 10 mm white quiet zone.
            Imgproc.rectangle(
                canvas,
                Point((x0 - qzPx).toDouble(), (y0 - qzPx).toDouble()),
                Point((x0 + markerPx + qzPx).toDouble(), (y0 + markerPx + qzPx).toDouble()),
                Scalar.all(255.0),
                -1,
            )

            // Marker (black on white, 1 border bit).
            val marker = Mat(markerPx, markerPx, CvType.CV_8UC1)
            Objdetect.generateImageMarker(dictionary, id, markerPx, marker, 1)
            val markerBgr = Mat()
            Imgproc.cvtColor(marker, markerBgr, Imgproc.COLOR_GRAY2BGR)
            val roi = canvas.submat(y0, y0 + markerPx, x0, x0 + markerPx)
            markerBgr.copyTo(roi)
            marker.release(); markerBgr.release(); roi.release()
        }
        return canvas
    }

    private fun matToRgbBitmap(mat: Mat): Bitmap {
        val bmp = Bitmap.createBitmap(mat.cols(), mat.rows(), Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(mat, bmp)
        return bmp
    }

    private fun applyH(h: Mat, p: Point): Point {
        val x = p.x; val y = p.y
        val w = h.get(2, 0)[0] * x + h.get(2, 1)[0] * y + h.get(2, 2)[0]
        val u = (h.get(0, 0)[0] * x + h.get(0, 1)[0] * y + h.get(0, 2)[0]) / w
        val v = (h.get(1, 0)[0] * x + h.get(1, 1)[0] * y + h.get(1, 2)[0]) / w
        return Point(u, v)
    }
}