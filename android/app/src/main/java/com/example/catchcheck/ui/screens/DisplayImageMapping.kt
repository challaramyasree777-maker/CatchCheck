package com.example.catchcheck.ui.screens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.example.catchcheck.measurement.RECTIFY_PX_PER_MM

/**
 * Pure display-pixel <-> rectified-image-pixel mapping for the measurement
 * overlays. No Android, no OpenCV, no dp — every size here is in raw pixels,
 * as reported by `Modifier.onSizeChanged` on the overlay node.
 *
 * Layout contract (both measurement screens):
 *  - A single Canvas (or Box with drawWithContent) sized `fillMaxWidth()` +
 *    `aspectRatio(imageWidth / imageHeight)` draws the rectified bitmap
 *    scaled to exactly the composable size. Because `aspectRatio` and the
 *    uniform bitmap-to-canvas scale enforce the same factor on both axes,
 *    one factor maps display pixels to image pixels:
 *
 *      scale = imageWidth / canvasWidth
 *
 *    and there is no letterbox inset to subtract.
 */

/**
 * The drawn size of an image shown with `ContentScale.FillWidth` inside a box
 * of [displaySize], or null when either size is unusable.
 */
fun fillWidthDrawnSize(displaySize: IntSize, imageSize: IntSize): IntSize? {
    if (displaySize.width <= 0 || displaySize.height <= 0) return null
    if (imageSize.width <= 0 || imageSize.height <= 0) return null
    val drawnHeight = (displaySize.width.toLong() * imageSize.height / imageSize.width)
        .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    return IntSize(displaySize.width, drawnHeight)
}

/**
 * Map a tap offset (raw pixels, relative to the top-left of the canvas)
 * to rectified-image pixels using the real canvas and image sizes.
 *
 * Returns null when either size is zero or negative (never divides by zero).
 * Coordinates outside the drawn image are clamped to the image bounds.
 */
fun displayToImagePoint(display: Offset, displaySize: IntSize, imageSize: IntSize): Offset? {
    if (displaySize.width <= 0 || displaySize.height <= 0) return null
    if (imageSize.width <= 0 || imageSize.height <= 0) return null
    val scale = imageSize.width.toFloat() / displaySize.width
    return Offset(
        (display.x * scale).coerceIn(0f, imageSize.width - 1f),
        (display.y * scale).coerceIn(0f, imageSize.height - 1f),
    )
}

/**
 * Map a rectified-image pixel to its on-screen position (raw pixels, relative
 * to the top-left of the canvas).
 *
 * Returns null when either size is zero or negative.
 */
fun imageToDisplayPoint(img: Offset, displaySize: IntSize, imageSize: IntSize): Offset? {
    if (displaySize.width <= 0 || displaySize.height <= 0) return null
    if (imageSize.width <= 0 || imageSize.height <= 0) return null
    val scale = displaySize.width.toFloat() / imageSize.width
    return Offset(img.x * scale, img.y * scale)
}

/**
 * Convert a rectified-image pixel offset to physical millimetres,
 * applying the anisotropic print-scale correction from calibration.
 *
 * This is the per-axis conversion: mm = imagePx * scale / RECTIFY_PX_PER_MM.
 * For a horizontal-only measurement use [scaleX]; for vertical, [scaleY].
 * The calibration homography supplies [scaleX] and [scaleY] — this function
 * does not use a hard-coded constant.
 *
 * @param imagePx  offset in rectified-image pixels.
 * @param scale    print-scale correction factor (physical mm per design mm).
 * @return physical millimetres.
 */
fun imagePxToMm(imagePx: Double, scale: Double): Double {
    if (imagePx < 0.0) return 0.0
    return imagePx * scale / RECTIFY_PX_PER_MM
}
