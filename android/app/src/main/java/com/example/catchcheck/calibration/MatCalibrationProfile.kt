package com.example.catchcheck.calibration

import java.util.UUID

/**
 * An editable calibration profile describing one physical reference mat.
 *
 * The profile stores BOTH the designed geometry (what the PDF generator laid
 * out) and the ACTUAL printed geometry (what the user measured on the printed
 * mat with a ruler). The actual/designed ratios are the print-scale correction.
 *
 * All lengths are in millimetres. The physical mat may be distorted
 * differently in X and Y (a stretched printer feed), so horizontal and
 * vertical spacing are kept as independent values.
 */
data class MatCalibrationProfile(
    /** Stable identifier attached to every capture and result produced with this profile. */
    val calibrationId: String = "CAL-" + UUID.randomUUID().toString().take(8).uppercase(),

    /** Mat size family that selects the designed geometry (A3 or A4). */
    val matSize: MatSize = MatSize.A4,

    // ---- Designed geometry (from tools/make_mat.py) -------------------------

    /** Designed marker square side length, mm. */
    val designedMarkerMm: Double = matSize.designed.markerMm,

    /** Designed distance between opposite marker centres, horizontally, mm. */
    val designedHSpacingMm: Double = matSize.designed.hSpacingMm,

    /** Designed distance between opposite marker centres, vertically, mm. */
    val designedVSpacingMm: Double = matSize.designed.vSpacingMm,

    // ---- Actual printed geometry (user-measured on the printout) -------------

    /** Measured marker square side length on the printed mat, mm. */
    val actualMarkerMm: Double = designedMarkerMm,

    /** Measured horizontal centre-to-centre spacing on the printed mat, mm. */
    val actualHSpacingMm: Double = designedHSpacingMm,

    /** Measured vertical centre-to-centre spacing on the printed mat, mm. */
    val actualVSpacingMm: Double = designedVSpacingMm,

    // ---- Quality limits (all configurable) -----------------------------------

    /** Maximum accepted reprojection residual, mm. See [CalibrationLimits]. */
    val maxResidualMm: Double = CalibrationLimits.DEFAULT_MAX_RESIDUAL_MM,

    /** Maximum accepted |scaleX - scaleY| as a fraction of their mean. */
    val maxAnisotropy: Double = CalibrationLimits.DEFAULT_MAX_ANISOTROPY,

    /** Maximum accepted disagreement between spacing scale and marker scale. */
    val maxScaleDisagreement: Double = CalibrationLimits.DEFAULT_MAX_SCALE_DISAGREEMENT,
) {
    /** Horizontal print-scale correction: physical mm per designed mm, X axis. */
    val scaleX: Double
        get() = actualHSpacingMm / designedHSpacingMm

    /** Vertical print-scale correction: physical mm per designed mm, Y axis. */
    val scaleY: Double
        get() = actualVSpacingMm / designedVSpacingMm

    /** Isotropic scale implied by the marker dimensions alone, for cross-checking. */
    val markerScale: Double
        get() = actualMarkerMm / designedMarkerMm

    /**
     * Fractional disagreement between the marker-derived scale and the mean of
     * the spacing-derived scales. 0 means perfect agreement.
     */
    val markerScaleDisagreement: Double
        get() {
            val mean = (scaleX + scaleY) / 2.0
            if (mean <= 0.0) return Double.POSITIVE_INFINITY
            return kotlin.math.abs(markerScale - mean) / mean
        }
}

/** Supported reference mat families and their designed geometry. */
enum class MatSize(val label: String, val designed: DesignedMat) {
    A3("A3 \u00B7 420\u00D7297 mm", DesignedMat(
        pageW = 420.0, pageH = 297.0, markerMm = 60.0,
        hSpacingMm = 320.0, vSpacingMm = 197.0,
        marginMm = 20.0, quietZoneMm = 10.0,
    )),
    A4("A4 \u00B7 297\u00D7210 mm", DesignedMat(
        pageW = 297.0, pageH = 210.0, markerMm = 50.0,
        hSpacingMm = 217.0, vSpacingMm = 130.0,
        marginMm = 15.0, quietZoneMm = 10.0,
    ));

    /** Names of the 4 required markers, in layout order. */
    val markerIds: List<Int> get() = listOf(0, 1, 2, 3)
}

/**
 * Designed geometry of one mat family, identical to the layout produced by
 * `tools/make_mat.py` (origin = top-left of the page).
 *
 * Marker positions (centres, mm):
 *   ID 0 — top-left, ID 1 — top-right, ID 2 — bottom-right, ID 3 — bottom-left.
 */
data class DesignedMat(
    val pageW: Double,
    val pageH: Double,
    val markerMm: Double,
    val hSpacingMm: Double,
    val vSpacingMm: Double,
    val marginMm: Double,
    val quietZoneMm: Double,
) {
    /** Marker top-left corners in design mm: {id -> (x, y)}. */
    val markerTopLeftMm: Map<Int, Pair<Double, Double>> =
        mapOf(
            0 to (marginMm to marginMm),
            1 to (pageW - marginMm - markerMm to marginMm),
            2 to (pageW - marginMm - markerMm to pageH - marginMm - markerMm),
            3 to (marginMm to pageH - marginMm - markerMm),
        )

    /** Marker centre points in design mm: {id -> (x, y)}. */
    val markerCentreMm: Map<Int, Pair<Double, Double>> =
        markerTopLeftMm.mapValues { (_, tl) ->
            tl.first + markerMm / 2.0 to tl.second + markerMm / 2.0
        }

    init {
        require(markerMm > 0.0) { "markerMm must be positive" }
        require(hSpacingMm > 0.0 && vSpacingMm > 0.0) { "spacings must be positive" }
        // Designed spacings must equal the layout they describe.
        val cornersX = markerCentreMm.values.map { it.first }
        val cornersY = markerCentreMm.values.map { it.second }
        require(kotlin.math.abs((cornersX.max() - cornersX.min()) - hSpacingMm) < 1e-9) {
            "hSpacingMm does not match marker layout"
        }
        require(kotlin.math.abs((cornersY.max() - cornersY.min()) - vSpacingMm) < 1e-9) {
            "vSpacingMm does not match marker layout"
        }
    }
}

/** Default, configuration-independent quality limits. */
object CalibrationLimits {
    /** Reprojection residual above this (mm) rejects the calibration. */
    const val DEFAULT_MAX_RESIDUAL_MM = 2.0

    /** |scaleX - scaleY| / mean beyond this rejects the calibration. */
    const val DEFAULT_MAX_ANISOTROPY = 0.01

    /** Marker scale vs spacing scale disagreement beyond this rejects the calibration. */
    const val DEFAULT_MAX_SCALE_DISAGREEMENT = 0.02
}
