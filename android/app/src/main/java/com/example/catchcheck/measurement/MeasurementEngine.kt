package com.example.catchcheck.measurement

import com.example.catchcheck.calibration.CalibrationOutput
import com.example.catchcheck.calibration.CalibrationStatus
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Pure measurement maths: no OpenCV, no Android, no native code.
 *
 * Converts rectified-image pixel coordinates to physical millimetres on the mat
 * using the rectification scale (3 px per design-mm) and the anisotropic
 * print-scale correction from the calibration profile.
 */

/** Pixels per design-mm in the rectified image, matching [ArUcoCalibrator.RECTIFY_PX_PER_MM]. */
const val RECTIFY_PX_PER_MM = 3.0

/** Millimetres per centimetre. */
const val MM_PER_CM = 10.0

/**
 * Exact warning label required when displaying any experimental measurement.
 */
const val EXPERIMENTAL_MEASUREMENT_LABEL =
    "Experimental measurement, not yet validated against tape measurements."

/**
 * Convert a point in rectified-image pixels to physical millimetres on the mat,
 * applying the anisotropic print-scale correction.
 *
 * @param pxX  X coordinate in rectified-image pixels.
 * @param pxY  Y coordinate in rectified-image pixels.
 * @param scaleX  Horizontal print-scale correction (physical mm per design mm).
 * @param scaleY  Vertical print-scale correction (physical mm per design mm).
 * @return (physicalX, physicalY) in mm.
 */
fun rectifiedPxToPhysicalMm(
    pxX: Double,
    pxY: Double,
    scaleX: Double,
    scaleY: Double,
): Pair<Double, Double> {
    val designMmX = pxX / RECTIFY_PX_PER_MM
    val designMmY = pxY / RECTIFY_PX_PER_MM
    return designMmX * scaleX to designMmY * scaleY
}

/**
 * Euclidean distance between two points in physical millimetres.
 */
fun physicalLengthMm(aMm: Pair<Double, Double>, bMm: Pair<Double, Double>): Double {
    val dx = aMm.first - bMm.first
    val dy = aMm.second - bMm.second
    return hypot(dx, dy)
}

/**
 * Compute the physical length in millimetres directly from rectified-image
 * pixel endpoints, applying the anisotropic print-scale correction.
 *
 * This is the primary computation path: tap endpoints on the rectified image
 * → pixels, scale-corrected difference → physical mm.
 */
fun computeLengthMm(
    nosePxX: Double,
    nosePxY: Double,
    tailPxX: Double,
    tailPxY: Double,
    scaleX: Double,
    scaleY: Double,
): Double {
    val dxPx = tailPxX - nosePxX
    val dyPx = tailPxY - nosePxY
    // The rectification maps design-mm to pixels at RECTIFY_PX_PER_MM px/mm.
    // Print-scale correction maps design-mm to physical-mm.
    val physicalDxMm = dxPx * scaleX / RECTIFY_PX_PER_MM
    val physicalDyMm = dyPx * scaleY / RECTIFY_PX_PER_MM
    return hypot(physicalDxMm, physicalDyMm)
}

/**
 * Convert mm to cm.
 */
fun mmToCm(mm: Double): Double = mm / MM_PER_CM

/**
 * A calibration result is valid for measurement only when the status is OK.
 */
fun isCalibrationValidForMeasurement(output: CalibrationOutput): Boolean =
    output.status == CalibrationStatus.OK

/**
 * Create a [FishMeasurement] from raw endpoint pixel coordinates and a valid
 * calibration output.
 *
 * @throws IllegalArgumentException if the calibration is not valid.
 */
fun createMeasurement(
    calibrationOutput: CalibrationOutput,
    convention: MeasurementConvention,
    nosePxX: Double,
    nosePxY: Double,
    tailPxX: Double,
    tailPxY: Double,
): FishMeasurement {
    require(isCalibrationValidForMeasurement(calibrationOutput)) {
        "Cannot create a measurement from an invalid calibration (status=${calibrationOutput.status})"
    }
    val lengthMm = computeLengthMm(
        nosePxX, nosePxY, tailPxX, tailPxY,
        calibrationOutput.scaleX, calibrationOutput.scaleY,
    )
    return FishMeasurement(
        calibrationId = calibrationOutput.calibrationId,
        matSizeLabel = calibrationOutput.matSize.name,
        convention = convention,
        nosePxX = nosePxX,
        nosePxY = nosePxY,
        tailPxX = tailPxX,
        tailPxY = tailPxY,
        lengthMm = lengthMm,
        lengthCm = mmToCm(lengthMm),
        scaleX = calibrationOutput.scaleX,
        scaleY = calibrationOutput.scaleY,
        calibrationResidualMm = calibrationOutput.residualMm,
    )
}
