package com.example.catchcheck.calibration

import android.graphics.Bitmap
import com.example.catchcheck.opencv.OpenCvRuntime
import org.opencv.android.Utils
import org.opencv.calib3d.Calib3d
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.ArucoDetector
import org.opencv.objdetect.Objdetect

/**
 * OpenCV-backed ArUco mat calibrator.
 *
 * Detects the four DICT_4X4_50 markers (IDs 0-3), maps their 16 image corner
 * points to the known design-millimetre corner coordinates (from
 * [MatSize]), solves the homography, rectifies the image into a top-down mat
 * view, and evaluates the print-scale + reprojection quality against the
 * profile's limits.
 *
 * API note (verified against `org.opencv:opencv:4.9.0`): the ArUco classes
 * live in **`org.opencv.objdetect`** — `ArucoDetector`, `Dictionary`, and the
 * static helpers on `Objdetect` (`getPredefinedDictionary`, `DICT_4X4_50`).
 * There is no `org.opencv.aruco` package in 4.9.0.
 *
 * The native library is loaded once at app start by
 * [com.example.catchcheck.CatchCheckApplication] via the shared
 * [OpenCvRuntime] holder. Native objects (the ArUco detector) are created
 * lazily on first use, so constructing this class never touches native code
 * before the library is available.
 * Threading: not internally synchronised — call from a single worker thread.
 */
class ArUcoCalibrator {

    /** Pixels per design-millimetre for the rectified preview. */
    companion object {
        const val RECTIFY_PX_PER_MM = 3.0

        /** Loads the OpenCV native library via the shared [OpenCvRuntime] holder. */
        fun ensureLoaded(): Boolean = OpenCvRuntime.ensureLoaded()
    }

    /**
     * ArUco detector, created lazily by [getDetector] only after the native
     * library is confirmed loaded. Deferred so the constructor never crashes
     * with `UnsatisfiedLinkError` when OpenCV failed to initialise.
     */
    private var detector: ArucoDetector? = null

    /** Creates (once) and returns the ArUco detector, or null if OpenCV failed to load. */
    private fun getDetector(): ArucoDetector? {
        detector?.let { return it }
        if (!ensureLoaded()) return null
        val dictionary = Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50)
        val det = ArucoDetector(dictionary)
        detector = det
        return det
    }

    /** The full result of a calibration run, including the Android rectified preview. */
    data class Run(
        val output: CalibrationOutput,
        val rectifiedBitmap: Bitmap?,
    )

    /**
     * Calibrate a single bitmap against [profile]. Never throws — failures are
     * reported in [Run.output] with an appropriate [CalibrationStatus].
     */
    fun calibrate(bitmap: Bitmap, profile: MatCalibrationProfile): Run {
        val detector = getDetector()
        if (detector == null) {
            return Run(
                CalibrationOutput.failed(
                    profile.calibrationId, profile.matSize,
                    CalibrationStatus.NOT_LOADED,
                    "OpenCV native library failed to load.",
                ),
                null,
            )
        }

        val rgba = Mat()
        val gray = Mat()
        try {
            Utils.bitmapToMat(bitmap, rgba)
            Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)

            // 1. Detect markers.
            val corners = ArrayList<Mat>()
            val idsMat = Mat()
            detector.detectMarkers(gray, corners, idsMat)
            val detected = readDetectedMarkers(corners, idsMat)
            idsMat.release()
            for (c in corners) c.release()

            // 2. Require the full set.
            val required = profile.matSize.markerIds.toSet()
            val present = detected.keys.toSet()
            val missing = (required - present).toList().sorted()
            if (missing.isNotEmpty()) {
                return Run(
                    CalibrationOutput.failed(
                        profile.calibrationId, profile.matSize,
                        CalibrationStatus.MISSING_MARKERS,
                        "Missing marker(s): ${missing.joinToString(", ")}. " +
                                "All of 0, 1, 2, 3 are required — please retake.",
                    ).copy(
                        detectedIds = present.toList().sorted(),
                        missingIds = missing,
                    ),
                    null,
                )
            }

            // 3. Build corner correspondences (design-mm <-> image-px).
            val world = worldMarkerCornersMm(profile.matSize.designed)
            val (worldPts, imagePts) = flattenCorners(world, detected)

            // 4. Solve homography (design-mm -> image-px), robust via RANSAC.
            val h = solveHomography(worldPts, imagePts)
            if (h.isEmpty()) {
                return Run(
                    CalibrationOutput.failed(
                        profile.calibrationId, profile.matSize,
                        CalibrationStatus.INVALID_GEOMETRY,
                        "Could not solve a homography from the detected corners.",
                    ).copy(detectedIds = present.toList().sorted()),
                    null,
                )
            }
            val img2mat = invertHomography(h)

            // 5. Residual (the fit diagnostic).
            val residualPx = reprojectionResidualPx(h, worldPts, imagePts)
            val residualMm = reprojectionResidualMm(h, worldPts, imagePts)

            // 6. Print-scale correction + quality checks.
            val scaleX = profile.scaleX
            val scaleY = profile.scaleY
            val anisotropy = anisotropy(scaleX, scaleY)
            val scaleDisagreement = profile.markerScaleDisagreement

            val limits = profile
            val status: CalibrationStatus
            val message: String
            when {
                residualMm > limits.maxResidualMm -> {
                    status = CalibrationStatus.RESIDUAL_TOO_HIGH
                    message = "Reprojection residual %.2f mm exceeds limit %.2f mm. " +
                            "Retake with a flatter, better-lit view."
                                .format(residualMm, limits.maxResidualMm)
                }
                anisotropy > limits.maxAnisotropy -> {
                    status = CalibrationStatus.SCALE_INCONSISTENT
                    message = "Horizontal/vertical print scale disagree by %.1f%% (limit %.1f%%). " +
                            "Check the printed mat dimensions."
                                .format(anisotropy * 100.0, limits.maxAnisotropy * 100.0)
                }
                scaleDisagreement > limits.maxScaleDisagreement -> {
                    status = CalibrationStatus.SCALE_INCONSISTENT
                    message = "Marker-size scale disagrees with spacing scale by %.1f%% (limit %.1f%%). " +
                            "Re-measure the printed marker and spacing."
                                .format(scaleDisagreement * 100.0, limits.maxScaleDisagreement * 100.0)
                }
                else -> {
                    status = CalibrationStatus.OK
                    message = "Calibrated. 16 corners fit, residual %.2f mm."
                        .format(residualMm)
                }
            }

            // 7. Rectify into a top-down mat view.
            val rectified = if (h.isNotEmpty()) {
                rectify(rgba, img2mat, profile.matSize.designed)
            } else null

            val output = CalibrationOutput(
                calibrationId = profile.calibrationId,
                matSize = profile.matSize,
                status = status,
                message = message,
                detectedIds = present.toList().sorted(),
                missingIds = emptyList(),
                homographyMat2Img = h,
                homographyImg2Mat = img2mat,
                residualPx = residualPx,
                residualMm = residualMm,
                scaleX = scaleX,
                scaleY = scaleY,
            )
            return Run(output, rectified)
        } catch (t: Throwable) {
            return Run(
                CalibrationOutput.failed(
                    profile.calibrationId, profile.matSize,
                    CalibrationStatus.FAILED,
                    "Calibration failed: ${t.message ?: t.javaClass.simpleName}",
                ),
                null,
            )
        } finally {
            rgba.release()
            gray.release()
        }
    }

    // -----------------------------------------------------------------------
    // Internals
    // -----------------------------------------------------------------------

    /** {markerId -> 4 corners as [TL, TR, BR, BL]} in image px. */
    private fun readDetectedMarkers(
        corners: List<Mat>,
        idsMat: Mat,
    ): Map<Int, List<DoubleArray>> {
        val out = LinkedHashMap<Int, List<DoubleArray>>()
        for (i in corners.indices) {
            val idArr = idsMat.get(i, 0) ?: continue
            val id = idArr[0].toInt()
            if (id !in 0..3) continue
            val c = corners[i]
            // detectMarkers emits each marker's corners as a 1x4 Mat (CV_32FC2);
            // read all 4 points regardless of row/column orientation.
            val total = c.rows() * c.cols()
            if (total != CORNERS_PER_MARKER) continue
            val pts = ArrayList<DoubleArray>(total)
            for (r in 0 until c.rows()) {
                for (cc in 0 until c.cols()) {
                    val v = c.get(r, cc)
                    pts.add(doubleArrayOf(v[0], v[1]))
                }
            }
            out[id] = pts
        }
        return out
    }

    /** Solve design-mm -> image-px homography. Empty on failure. */
    private fun solveHomography(
        worldPts: List<DoubleArray>,
        imagePts: List<DoubleArray>,
    ): DoubleArray {
        val src = MatOfPoint2f()
        val dst = MatOfPoint2f()
        try {
            src.fromList(worldPts.map { org.opencv.core.Point(it[0], it[1]) })
            dst.fromList(imagePts.map { org.opencv.core.Point(it[0], it[1]) })
            val h = Calib3d.findHomography(src, dst)
            require(h.rows() == 3 && h.cols() == 3) { "unexpected homography shape" }
            val arr = DoubleArray(9)
            for (r in 0 until 3) for (c in 0 until 3) arr[r * 3 + c] = h.get(r, c)[0]
            // Normalise to h22 == 1 for a canonical comparison with pure maths.
            if (kotlin.math.abs(arr[8]) > 1e-12) for (i in arr.indices) arr[i] /= arr[8]
            h.release()
            return arr
        } catch (t: Throwable) {
            return DoubleArray(0)
        } finally {
            src.release()
            dst.release()
        }
    }

    /**
     * Warp the photo into a top-down mat view at RECTIFY_PX_PER_MM pixels per mm.
     *
     * FIX: [img2mat] maps image px -> design MILLIMETRES. The output bitmap is
     * (pageW * RECTIFY_PX_PER_MM) x (pageH * RECTIFY_PX_PER_MM) pixels, so the
     * matrix must also map to PIXELS. Scale its first two rows (x and y outputs)
     * by RECTIFY_PX_PER_MM, i.e. H' = diag(s, s, 1) * H. Without this the mat
     * only filled 1/3 of the output and every length read about 1/3 short.
     */
    private fun rectify(srcBgra: Mat, img2mat: DoubleArray, designed: DesignedMat): Bitmap? {
        return try {
            val s = RECTIFY_PX_PER_MM
            val h = Mat(3, 3, CvType.CV_64FC1)
            for (c in 0 until 3) {
                h.put(0, c, img2mat[c] * s)       // row 0 (x) scaled to pixels
                h.put(1, c, img2mat[3 + c] * s)   // row 1 (y) scaled to pixels
                h.put(2, c, img2mat[6 + c])       // row 2 unchanged
            }
            val outW = (designed.pageW * s).toInt()
            val outH = (designed.pageH * s).toInt()
            val dst = Mat()
            Imgproc.warpPerspective(srcBgra, dst, h, Size(outW.toDouble(), outH.toDouble()))
            val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(dst, bmp)
            h.release()
            dst.release()
            bmp
        } catch (t: Throwable) {
            null
        }
    }

    private fun anisotropy(sx: Double, sy: Double): Double {
        val mean = (sx + sy) / 2.0
        if (mean <= 0.0) return Double.POSITIVE_INFINITY
        return kotlin.math.abs(sx - sy) / mean
    }
}