package com.example.catchcheck.calibration

import com.example.catchcheck.calibration.CalibrationStatus.FAILED
import com.example.catchcheck.calibration.CalibrationStatus.MISSING_MARKERS
import com.example.catchcheck.calibration.CalibrationStatus.OK
import com.example.catchcheck.calibration.CalibrationStatus.SCALE_INCONSISTENT
import com.example.catchcheck.calibration.CalibrationStatus.RESIDUAL_TOO_HIGH

/**
 * The exact diagnostic label required for the reprojection value.
 * The residual is a measure of geometric FIT of the 16 marker corners —
 * it does NOT bound the accuracy of any fish measurement made afterwards.
 */
const val RESIDUAL_DIAGNOSTIC_LABEL =
    "Calibration-fit diagnostic, not measurement accuracy."

/** Result status of one calibration attempt. */
enum class CalibrationStatus {
    /** All four markers found, homography solved, and every limit passed. */
    OK,

    /** One or more of markers 0-3 were not detected — retake requested. */
    MISSING_MARKERS,

    /** Markers were found but the correspondence/geometry is not usable. */
    INVALID_GEOMETRY,

    /** Reprojection residual in mm exceeds the profile limit. */
    RESIDUAL_TOO_HIGH,

    /** Print-scale cross-check failed (anisotropy or marker/spacing mismatch). */
    SCALE_INCONSISTENT,

    /** OpenCV native library is not loaded. */
    NOT_LOADED,

    /** Unexpected error during calibration. */
    FAILED,
}

/**
 * Pure (Android-free) result of one calibration attempt. Carries the
 * calibration profile ID so every downstream image and result can be
 * tagged with exactly the profile that calibrated it.
 */
data class CalibrationOutput(
    val calibrationId: String,

    /** Mat size family used for this run. */
    val matSize: MatSize,

    val status: CalibrationStatus,

    /** Human-readable explanation of the status / rejection reason. */
    val message: String,

    /** Marker IDs detected among the required set {0,1,2,3}. */
    val detectedIds: List<Int>,

    /** Required marker IDs that were missing or rejected. */
    val missingIds: List<Int>,

    /** Design-mm -> image-px homography (9 elements, row-major). Empty if failed. */
    val homographyMat2Img: DoubleArray,

    /** Image-px -> design-mm homography (9 elements, row-major). Empty if failed. */
    val homographyImg2Mat: DoubleArray,

    /** RMS reprojection residual across all 16 corners, in image pixels. */
    val residualPx: Double,

    /** RMS reprojection residual in millimetres — see [RESIDUAL_DIAGNOSTIC_LABEL]. */
    val residualMm: Double,

    /** Applied print-scale correction (physical mm per design mm), X axis. */
    val scaleX: Double,

    /** Applied print-scale correction (physical mm per design mm), Y axis. */
    val scaleY: Double,
) {
    companion object {
        /** A failed run with no usable geometry. */
        fun failed(
            calibrationId: String,
            matSize: MatSize,
            status: CalibrationStatus,
            message: String,
        ): CalibrationOutput = CalibrationOutput(
            calibrationId = calibrationId,
            matSize = matSize,
            status = status,
            message = message,
            detectedIds = emptyList(),
            missingIds = emptyList(),
            homographyMat2Img = DoubleArray(0),
            homographyImg2Mat = DoubleArray(0),
            residualPx = Double.NaN,
            residualMm = Double.NaN,
            scaleX = Double.NaN,
            scaleY = Double.NaN,
        )
    }
}
