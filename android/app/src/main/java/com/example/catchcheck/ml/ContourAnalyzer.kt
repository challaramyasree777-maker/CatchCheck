package com.example.catchcheck.ml

import org.opencv.android.OpenCVLoader
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.imgproc.Imgproc
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Result of analyzing a binary mask to locate the principal axis and
 * propose measurement endpoints.
 *
 * All coordinates are in the mask's pixel coordinate space.
 */
data class AxisAnalysis(
    /** The largest contour found in the mask. */
    val contour: List<Point>,

    /** Center of mass of the contour points. */
    val centerX: Double,
    val centerY: Double,

    /** Angle of the longitudinal (principal) axis in radians from +X. */
    val axisAngleRad: Double,

    /** Proposed nose endpoint in mask-pixel coordinates (one end of the axis). */
    val proposedNoseX: Double,
    val proposedNoseY: Double,

    /** Proposed tail endpoint in mask-pixel coordinates (the other end). */
    val proposedTailX: Double,
    val proposedTailY: Double,

    /**
     * Approximate length along the axis in mask pixels. This is the distance
     * between the two extreme projections — not a cm measurement.
     */
    val axisLengthPx: Double,

    /**
     * Contour quality metric: ratio of second to first eigenvalue.
     * Values near 0 mean the object is very elongated (good for axis estimation);
     * values near 1 mean it is roughly circular (axis is arbitrary).
     */
    val elongationRatio: Double,
)

/**
 * Mask quality thresholds used by [ContourAnalyzer].
 */
object ContourQuality {
    /** Reject masks with fewer contour points than this. */
    const val MIN_CONTOUR_POINTS = 30

    /** Reject masks whose foreground percentage is below this. */
    const val MIN_FOREGROUND_PERCENT = 1

    /**
     * Maximum elongation ratio (second/first eigenvalue) to accept the axis.
     * Above this the object is too circular to define a reliable axis.
     */
    const val MAX_ELONGATION_RATIO = 0.85
}

/**
 * Pure-Kotlin contour analysis backed by OpenCV.
 *
 * Takes a binary mask (IntArray, 0 = background, 1 = foreground), extracts the
 * largest contour, estimates the longitudinal axis via PCA, and proposes
 * nose/tail endpoints.
 *
 * OpenCV must be initialised before calling any method — [isOpenCvAvailable]
 * checks this.
 *
 * Never references species; never claims measurement accuracy.
 */
object ContourAnalyzer {

    /** Checks whether the OpenCV native library is loaded. */
    var openCvAvailable: Boolean = false
        private set

    /** One-shot init — no-op if already initialised. */
    fun initOpenCv(): Boolean {
        if (openCvAvailable) return true
        if (OpenCVLoader.initLocal()) {
            openCvAvailable = true
            return true
        }
        return false
    }

    /**
     * Extracts the largest contour from a binary mask.
     *
     * @param mask Binary mask IntArray (0 = bg, 1 = fg).
     * @param maskWidth Width of the mask in pixels.
     * @param maskHeight Height of the mask in pixels.
     * @return The largest contour as a list of [Point], or empty list if none found.
     */
    fun extractLargestContour(mask: IntArray, maskWidth: Int, maskHeight: Int): List<Point> {
        if (!openCvAvailable) return emptyList()

        // Build a single-channel 8-bit Mat from the mask.
        val mat = Mat(maskHeight, maskWidth, CvType.CV_8UC1)
        val buffer = ByteArray(maskWidth * maskHeight)
        for (i in mask.indices) {
            buffer[i] = (if (mask[i] != 0) 255 else 0).toByte()
        }
        mat.put(0, 0, buffer)

        try {
            val contours = mutableListOf<MatOfPoint>()
            val hierarchy = Mat()
            Imgproc.findContours(
                mat,
                contours,
                hierarchy,
                Imgproc.RETR_EXTERNAL,
                Imgproc.CHAIN_APPROX_SIMPLE,
            )
            hierarchy.release()

            if (contours.isEmpty()) return emptyList()

            // Find the largest contour by point count.
            var largest: MatOfPoint = contours[0]
            for (c in contours) {
                if (c.rows() > largest.rows()) {
                    largest.release()
                    largest = c
                } else {
                    c.release()
                }
            }
            // Keep only the largest; clean up any others we already released but not the largest ref.
            val result = largest.toList()
            largest.release()
            return result
        } finally {
            mat.release()
        }
    }

    /**
     * Full axis analysis: extract contour → PCA → propose endpoints.
     *
     * @param mask Binary mask IntArray.
     * @param maskWidth Mask width in pixels.
     * @param maskHeight Mask height in pixels.
     * @return [AxisAnalysis] if the mask passes quality gates; null otherwise.
     */
    fun analyzeMask(mask: IntArray, maskWidth: Int, maskHeight: Int): AxisAnalysis? {
        val contour = extractLargestContour(mask, maskWidth, maskHeight)
        if (contour.size < ContourQuality.MIN_CONTOUR_POINTS) return null

        val pxPoints = contour.map { PxPoint(it.x, it.y) }
        val pca = computePCA(pxPoints) ?: return null

        // Elongation check — reject near-circular contours.
        val (ev1, ev2) = pca.eigenvalues
        if (ev1 <= 0.0) return null
        val elongationRatio = ev2 / ev1
        if (elongationRatio > ContourQuality.MAX_ELONGATION_RATIO) return null

        val (centerX, centerY, angle) = Triple(pca.centerX, pca.centerY, pca.angleRad)

        // Project all contour points onto the principal axis to find extremes.
        val axisDx = cos(angle)
        val axisDy = sin(angle)
        var minProj = Double.MAX_VALUE
        var maxProj = -Double.MAX_VALUE
        for (pt in contour) {
            val dx = pt.x - centerX
            val dy = pt.y - centerY
            val proj = dx * axisDx + dy * axisDy
            if (proj < minProj) minProj = proj
            if (proj > maxProj) maxProj = proj
        }

        val noseX = centerX + minProj * axisDx
        val noseY = centerY + minProj * axisDy
        val tailX = centerX + maxProj * axisDx
        val tailY = centerY + maxProj * axisDy
        val axisLen = hypot(tailX - noseX, tailY - noseY)

        return AxisAnalysis(
            contour = contour,
            centerX = centerX,
            centerY = centerY,
            axisAngleRad = angle,
            proposedNoseX = noseX,
            proposedNoseY = noseY,
            proposedTailX = tailX,
            proposedTailY = tailY,
            axisLengthPx = axisLen,
            elongationRatio = elongationRatio,
        )
    }

    // ------------------------------------------------------------------
    // PCA on 2D points — closed-form eigen decomposition of covariance
    // ------------------------------------------------------------------

    data class PCAResult(
        val centerX: Double,
        val centerY: Double,
        val angleRad: Double,
        /** First (larger) eigenvalue, then second. */
        val eigenvalues: Pair<Double, Double>,
    )

    /**
     * Internal lightweight 2D point so PCA logic does not depend on OpenCV
     * classes at the Java level (enables pure-JVM unit tests).
     */
    data class PxPoint(val x: Double, val y: Double)

    /**
     * Computes PCA on a list of [PxPoint]s. Returns null if the points have
     * zero variance (degenerate contour).
     */
    fun computePCA(points: List<PxPoint>): PCAResult? {
        val n = points.size
        if (n < 2) return null

        // Centroid
        var cx = 0.0
        var cy = 0.0
        for (p in points) {
            cx += p.x
            cy += p.y
        }
        cx /= n
        cy /= n

        // Covariance matrix (2×2 symmetric): [[Cxx, Cxy], [Cxy, Cyy]]
        var cxx = 0.0
        var cxy = 0.0
        var cyy = 0.0
        for (p in points) {
            val dx = p.x - cx
            val dy = p.y - cy
            cxx += dx * dx
            cxy += dx * dy
            cyy += dy * dy
        }
        cxx /= n
        cxy /= n
        cyy /= n

        // Eigenvalues of [[cxx, cxy], [cxy, cyy]]
        // λ = (trace ± sqrt(trace² - 4·det)) / 2
        val trace = cxx + cyy
        val det = cxx * cyy - cxy * cxy
        val disc = trace * trace - 4.0 * det
        // Tolerate tiny negative values from floating-point error on a PSD matrix.
        if (disc < 0.0 && disc > -1e-9) {
            val sqrtDisc = 0.0
            val lambda1 = trace / 2.0
            val lambda2 = trace / 2.0
            return PCAResult(
                centerX = cx, centerY = cy, angleRad = 0.0,
                eigenvalues = Pair(lambda1, lambda2),
            )
        }
        if (disc < 0.0) return null // genuinely degenerate
        val sqrtDisc = sqrt(disc)
        val lambda1 = (trace + sqrtDisc) / 2.0 // larger eigenvalue
        val lambda2 = (trace - sqrtDisc) / 2.0

        // Eigenvector for λ1 (larger) — the longitudinal axis direction.
        // For matrix [[cxx, cxy], [cxy, cyy]], two non-trivial candidates:
        //   v₁ = (cxy, λ-cxx)    from (a-λ)x + b·y = 0
        //   v₂ = (λ-cyy, cxy)    from b·x + (c-λ)y = 0
        // Pick the one whose first component is larger to avoid the zero-vector case.
        val d1 = lambda1 - cxx  // = λ - a
        val d2 = lambda1 - cyy  // = λ - c
        val vx: Double
        val vy: Double
        if (kotlin.math.abs(cxy) >= kotlin.math.abs(d1)) {
            // Use v₂ = (λ-cyy, cxy)
            vx = d2
            vy = cxy
        } else {
            // Use v₁ = (cxy, λ-cxx)
            vx = cxy
            vy = d1
        }
        val norm = hypot(vx, vy)
        val angle = if (norm < 1e-12) 0.0 else atan2(vy, vx)

        return PCAResult(
            centerX = cx,
            centerY = cy,
            angleRad = angle,
            eigenvalues = Pair(lambda1, lambda2),
        )
    }
}
