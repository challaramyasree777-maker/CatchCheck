package com.example.catchcheck.measurement

import java.util.UUID

/**
 * A single manual fish measurement, anchored to a calibration profile.
 *
 * Endpoints are stored in rectified-image pixel coordinates (at 3 px/mm).
 * The physical length is computed from those endpoints using the calibration's
 * anisotropic print-scale correction.
 */
data class FishMeasurement(
    /** Stable unique identifier for this measurement. */
    val measurementId: String = "MEA-" + UUID.randomUUID().toString().take(8).uppercase(),

    /** Calibration profile ID this measurement was produced with. */
    val calibrationId: String,

    /** Mat size family the calibration used. */
    val matSizeLabel: String,

    /** Measurement convention used (e.g., straight-line total length). */
    val convention: MeasurementConvention,

    /** Nose-tip endpoint in rectified-image pixel coordinates. */
    val nosePxX: Double,
    val nosePxY: Double,

    /** Tail-tip endpoint in rectified-image pixel coordinates. */
    val tailPxX: Double,
    val tailPxY: Double,

    /** Computed physical length in millimetres. */
    val lengthMm: Double,

    /** Computed physical length in centimetres. */
    val lengthCm: Double,

    /** Horizontal print-scale correction applied (physical / design). */
    val scaleX: Double,

    /** Vertical print-scale correction applied (physical / design). */
    val scaleY: Double,

    /** Calibration reprojection residual in mm (for diagnostic context). */
    val calibrationResidualMm: Double,

    /** UTC epoch-millis when the measurement was recorded. */
    val timestamp: Long = System.currentTimeMillis(),
) {
    /** Pair accessor for the nose endpoint in image-px coordinates. */
    val nosePx: Pair<Double, Double> get() = nosePxX to nosePxY

    /** Pair accessor for the tail endpoint in image-px coordinates. */
    val tailPx: Pair<Double, Double> get() = tailPxX to tailPxY
}
