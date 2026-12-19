package com.example.catchcheck.calibration

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Pure-geometry calibration maths: no OpenCV, no Android, no native code.
 *
 * Everything here runs as an ordinary JVM unit test. It shares the exact same
 * conventions as `tools/make_mat.py` (marker corner order) and as the OpenCV
 * `ArucoDetector` corner order, so the native pipeline and the pure maths stay
 * interchangeable.
 *
 * A 3x3 homography is represented as a 9-element [DoubleArray] in row-major
 * order (h00, h01, h02, h10, h11, h12, h20, h21, h22), matching OpenCV's
 * `Mat` layout so matrices round-trip unchanged.
 */

/** Marker-corner order shared with make_mat.py: top-left, top-right, bottom-right, bottom-left. */
const val CORNERS_PER_MARKER = 4

/** Number of ArUco markers on the mat. */
const val MARKER_COUNT = 4

/** Total corner correspondences used by the homography. */
const val TOTAL_CORNERS = CORNERS_PER_MARKER * MARKER_COUNT

/**
 * The four corners of every marker in DESIGN millimetres, keyed by marker id,
 * each ordered [top-left, top-right, bottom-right, bottom-left] — the same
 * order `ArucoDetector.detectMarkers` emits.
 *
 * Design mm uses a top-left origin with +x right and +y down, exactly the
 * coordinate frame of `make_mat.py`.
 */
fun worldMarkerCornersMm(designed: DesignedMat): Map<Int, List<DoubleArray>> {
    return designed.markerTopLeftMm.mapValues { (_, tl) ->
        val (x, y) = tl
        val s = designed.markerMm
        listOf(
            doubleArrayOf(x, y),
            doubleArrayOf(x + s, y),
            doubleArrayOf(x + s, y + s),
            doubleArrayOf(x, y + s),
        )
    }
}

/**
 * Flatten corner map into a paired list, preserving id order and inner corner
 * order, so `world[i]` corresponds to `image[i]`.
 */
fun flattenCorners(
    world: Map<Int, List<DoubleArray>>,
    image: Map<Int, List<DoubleArray>>,
): Pair<List<DoubleArray>, List<DoubleArray>> {
    val w = ArrayList<DoubleArray>(TOTAL_CORNERS)
    val im = ArrayList<DoubleArray>(TOTAL_CORNERS)
    val ids = world.keys.sorted()
    for (id in ids) {
        val wc = world[id] ?: continue
        val ic = image[id] ?: continue
        require(wc.size == CORNERS_PER_MARKER && ic.size == CORNERS_PER_MARKER)
        for (k in 0 until CORNERS_PER_MARKER) {
            w.add(wc[k])
            im.add(ic[k])
        }
    }
    return w to im
}

/** Apply a 3x3 homography to a single (x, y) point, normalising by w. */
fun applyHomographyToPoint(h: DoubleArray, x: Double, y: Double): DoubleArray {
    val w = h[6] * x + h[7] * y + h[8]
    require(w != 0.0) { "Homography maps point to infinity (w == 0)" }
    return doubleArrayOf((h[0] * x + h[1] * y + h[2]) / w, (h[3] * x + h[4] * y + h[5]) / w)
}

/** Apply a 3x3 homography to a list of (x, y) points. */
fun applyHomography(h: DoubleArray, points: List<DoubleArray>): List<DoubleArray> =
    points.map { applyHomographyToPoint(h, it[0], it[1]) }

/**
 * Solve the 3x3 homography mapping [src] -> [dst] using the normalised
 * Direct Linear Transform (least-squares). Requires at least 4 point
 * correspondences; more give a least-squares fit (this is the reference
 * implementation used to validate the OpenCV `findHomography` result).
 *
 * The returned matrix maps a homogeneous [src] point to a homogeneous [dst]
 * point (dst ~ H * src), with h22 normalised to 1.
 */
fun solveHomographyDlt(src: List<DoubleArray>, dst: List<DoubleArray>): DoubleArray {
    require(src.size == dst.size) { "point count mismatch" }
    require(src.size >= 4) { "need at least 4 correspondences" }

    // Normalise both point sets for numerical stability (Hartley normalisation).
    val s = normalise(src)
    val d = normalise(dst)

    // Build the 2n x 8 (and 2n x 9) system.
    val n = src.size
    val a = Array(2 * n) { DoubleArray(9) }
    for (i in 0 until n) {
        val x = s.pts[i][0]; val y = s.pts[i][1]
        val u = d.pts[i][0]; val v = d.pts[i][1]
        a[2 * i] = doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y, -u)
        a[2 * i + 1] = doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y, -v)
    }

    // Solve A^T A h = 0: the null vector is the eigenvector of the smallest
    // eigenvalue of A^T A, found by inverse iteration on (A^T A + eps I)^-1.
    val ata = multiplyAtA(a)
    var h = smallestEigenvector(ata) // 9-vector, h22 should be ~1 after denormalise

    // Denormalise: H = T_dst^-1 * H * T_src
    h = denormalise(h, s.centroid, s.scale, d.centroid, d.scale)

    // Normalise so h22 == 1.
    if (abs(h[8]) > 1e-12) {
        for (i in h.indices) h[i] /= h[8]
    }
    return h
}

/** Invert a 3x3 homography. */
fun invertHomography(h: DoubleArray): DoubleArray {
    val m = Array(3) { r -> DoubleArray(3) { c -> h[r * 3 + c] } }
    val det = m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1]) -
              m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0]) +
              m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0])
    require(abs(det) > 1e-18) { "Homography is not invertible" }
    val inv = Array(3) { DoubleArray(3) }
    inv[0][0] = (m[1][1] * m[2][2] - m[1][2] * m[2][1]) / det
    inv[0][1] = (m[0][2] * m[2][1] - m[0][1] * m[2][2]) / det
    inv[0][2] = (m[0][1] * m[1][2] - m[0][2] * m[1][1]) / det
    inv[1][0] = (m[1][2] * m[2][0] - m[1][0] * m[2][2]) / det
    inv[1][1] = (m[0][0] * m[2][2] - m[0][2] * m[2][0]) / det
    inv[1][2] = (m[0][2] * m[1][0] - m[0][0] * m[1][2]) / det
    inv[2][0] = (m[1][0] * m[2][1] - m[1][1] * m[2][0]) / det
    inv[2][1] = (m[0][1] * m[2][0] - m[0][0] * m[2][1]) / det
    inv[2][2] = (m[0][0] * m[1][1] - m[0][1] * m[1][0]) / det
    return DoubleArray(9) { r -> inv[r / 3][r % 3] }
}

/**
 * Reprojection residual: for each world-mm corner, map it through [mat2img]
 * (design-mm -> image-px) and measure the distance to the detected image
 * corner. Returns the RMS error in image pixels.
 */
fun reprojectionResidualPx(
    mat2img: DoubleArray,
    worldMm: List<DoubleArray>,
    imagePx: List<DoubleArray>,
): Double {
    require(worldMm.size == imagePx.size)
    if (worldMm.isEmpty()) return Double.NaN
    var sumSq = 0.0
    for (i in worldMm.indices) {
        val p = applyHomographyToPoint(mat2img, worldMm[i][0], worldMm[i][1])
        val dx = p[0] - imagePx[i][0]
        val dy = p[1] - imagePx[i][1]
        sumSq += dx * dx + dy * dy
    }
    return sqrt(sumSq / worldMm.size)
}

/**
 * Reprojection residual expressed in millimetres, by mapping the residual
 * back into metric space with the inverse homography. This is the value the
 * UI reports as "Calibration-fit diagnostic, not measurement accuracy."
 */
fun reprojectionResidualMm(
    mat2img: DoubleArray,
    worldMm: List<DoubleArray>,
    imagePx: List<DoubleArray>,
): Double {
    if (worldMm.isEmpty()) return Double.NaN
    val img2mat = invertHomography(mat2img)
    var sumSq = 0.0
    for (i in worldMm.indices) {
        val p = applyHomographyToPoint(mat2img, worldMm[i][0], worldMm[i][1])
        val residualPx = doubleArrayOf(
            p[0] - imagePx[i][0],
            p[1] - imagePx[i][1],
        )
        // Map the residual vector back through the image->mat homography.
        val q1 = applyHomographyToPoint(img2mat, imagePx[i][0], imagePx[i][1])
        val q2 = applyHomographyToPoint(img2mat, p[0], p[1])
        val dx = q2[0] - q1[0]
        val dy = q2[1] - q1[1]
        sumSq += dx * dx + dy * dy
    }
    return sqrt(sumSq / worldMm.size)
}

/**
 * Map a pair of design-mm points to physical mm using the anisotropic print
 * scale factors (sx horizontal, sy vertical), then return their Euclidean
 * distance in physical millimetres.
 */
fun physicalLengthMm(
    aDesignMm: DoubleArray,
    bDesignMm: DoubleArray,
    scaleX: Double,
    scaleY: Double,
): Double {
    val dx = (aDesignMm[0] - bDesignMm[0]) * scaleX
    val dy = (aDesignMm[1] - bDesignMm[1]) * scaleY
    return hypot(dx, dy)
}

// ---------------------------------------------------------------------------
// Internal linear-algebra helpers
// ---------------------------------------------------------------------------

private class Normalised(val centroid: DoubleArray, val scale: Double, val pts: List<DoubleArray>)

private fun normalise(points: List<DoubleArray>): Normalised {
    var cx = 0.0
    var cy = 0.0
    for (p in points) { cx += p[0]; cy += p[1] }
    cx /= points.size
    cy /= points.size

    var meanDist = 0.0
    for (p in points) meanDist += hypot(p[0] - cx, p[1] - cy)
    meanDist /= points.size
    val s = if (meanDist > 1e-12) sqrt(2.0) / meanDist else 1.0

    val normalised = points.map { p -> doubleArrayOf((p[0] - cx) * s, (p[1] - cy) * s) }
    return Normalised(doubleArrayOf(cx, cy), s, normalised)
}

private fun multiplyAtA(a: Array<DoubleArray>): Array<DoubleArray> {
    val m = a.size
    val ata = Array(9) { DoubleArray(9) }
    for (k in 0 until m) {
        val row = a[k]
        for (i in 0 until 9) {
            val av = row[i]
            if (av == 0.0) continue
            for (j in 0 until 9) {
                ata[i][j] += av * row[j]
            }
        }
    }
    return ata
}

/** Smallest eigenvector of a symmetric matrix via inverse iteration. */
private fun smallestEigenvector(a: Array<DoubleArray>): DoubleArray {
    val n = a.size
    // Add a small regulariser and invert once.
    val m = Array(n) { r -> a[r].copyOf() }
    for (i in 0 until n) m[i][i] += 1e-10
    val inv = invert3x3(n, m)

    // Start from a random-ish vector and iterate to convergence.
    var v = DoubleArray(n) { i -> ((i * 2654435761L) and 0xFFFF).toDouble() / 65535.0 + 1.0 }
    var norm = sqrt(v.sumOf { it * it })
    for (i in v.indices) v[i] /= norm

    repeat(64) {
        val w = DoubleArray(n)
        for (i in 0 until n) {
            var acc = 0.0
            for (j in 0 until n) acc += inv[i][j] * v[j]
            w[i] = acc
        }
        norm = sqrt(w.sumOf { it * it })
        if (norm < 1e-14) return@repeat
        for (i in 0 until n) w[i] /= norm
        v = w
    }
    return v
}

private fun invert3x3(n: Int, a: Array<DoubleArray>): Array<DoubleArray> {
    // Gaussian elimination with partial pivoting.
    val m = Array(n) { r -> a[r].copyOf() }
    val inv = Array(n) { r -> DoubleArray(n) { c -> if (r == c) 1.0 else 0.0 } }
    for (col in 0 until n) {
        var piv = col
        for (r in col + 1 until n) if (abs(m[r][col]) > abs(m[piv][col])) piv = r
        val tmp = m[col]; m[col] = m[piv]; m[piv] = tmp
        val tmp2 = inv[col]; inv[col] = inv[piv]; inv[piv] = tmp2
        val d = m[col][col]
        require(abs(d) > 1e-15) { "singular matrix" }
        for (c in 0 until n) { m[col][c] /= d; inv[col][c] /= d }
        for (r in 0 until n) {
            if (r == col) continue
            val f = m[r][col]
            if (f == 0.0) continue
            for (c in 0 until n) { m[r][c] -= f * m[col][c]; inv[r][c] -= f * inv[col][c] }
        }
    }
    return inv
}

private fun denormalise(
    h: DoubleArray,
    srcCentroid: DoubleArray,
    srcScale: Double,
    dstCentroid: DoubleArray,
    dstScale: Double,
): DoubleArray {
    val ts = Array(3) { DoubleArray(3) }
    ts[0][0] = srcScale; ts[0][2] = -srcScale * srcCentroid[0]
    ts[1][1] = srcScale; ts[1][2] = -srcScale * srcCentroid[1]
    ts[2][2] = 1.0

    val tdInv = Array(3) { DoubleArray(3) }
    tdInv[0][0] = 1.0 / dstScale; tdInv[0][2] = dstCentroid[0]
    tdInv[1][1] = 1.0 / dstScale; tdInv[1][2] = dstCentroid[1]
    tdInv[2][2] = 1.0

    val hs = Array(3) { r -> DoubleArray(3) { c -> h[r * 3 + c] } }
    // H = T_dst^-1 * H_s * T_src
    val hsTs = mul3x3(hs, ts)
    val result = mul3x3(tdInv, hsTs)
    return DoubleArray(9) { r -> result[r / 3][r % 3] }
}

private fun mul3x3(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> {
    val out = Array(3) { DoubleArray(3) }
    for (i in 0 until 3) for (j in 0 until 3) {
        var acc = 0.0
        for (k in 0 until 3) acc += a[i][k] * b[k][j]
        out[i][j] = acc
    }
    return out
}

/** Largest absolute-magnitude deviation between two homographies (for tests). */
fun homographyMaxAbsDiff(a: DoubleArray, b: DoubleArray): Double {
    require(a.size == 9 && b.size == 9)
    var m = 0.0
    for (i in 0 until 9) m = max(m, abs(a[i] - b[i]))
    return m
}