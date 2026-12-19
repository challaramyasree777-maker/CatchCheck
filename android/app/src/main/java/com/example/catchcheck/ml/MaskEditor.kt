package com.example.catchcheck.ml

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Local mask editing utilities for working with MagicTouch segmentation results.
 *
 * MagicTouch only supports POSITIVE brush strokes natively. This class provides
 * local mask-level editing so the user can add (positive brush) or remove
 * (negative/eraser brush) regions from the mask without going through the model.
 *
 * The mask is stored as an [IntArray] where each element is 0 (background) or 1
 * (foreground), at the same resolution the model returned.
 *
 * Thread safety: all methods are pure functions that operate on the provided
 * buffers. No internal mutable state.
 */
object MaskEditor {

    /** Brush modes for local mask editing. */
    enum class BrushMode(val label: String) {
        /** Paint foreground (add to mask). */
        POSITIVE("Add"),
        /** Paint background (remove from mask). */
        NEGATIVE("Erase"),
    }

    /**
     * Extracts a binary mask from a MagicTouch overlay bitmap.
     * Pixels matching [MagicTouchSegmenter.OVERLAY_COLOR] become 1, others 0.
     *
     * @param overlay The ARGB_8888 overlay bitmap from MagicTouch (may be null).
     * @param width Expected mask width.
     * @param height Expected mask height.
     * @return A binary mask array of size [width] * [height], all zeros if overlay is null.
     */
    fun overlayToMask(overlay: Bitmap?, width: Int, height: Int): IntArray {
        val size = width * height
        val mask = IntArray(size)
        if (overlay == null) return mask

        val pixels = IntArray(size)
        overlay.getPixels(pixels, 0, width, 0, 0, width, height)
        val overlayColor = MagicTouchSegmenter.OVERLAY_COLOR
        for (i in pixels.indices) {
            if (pixels[i] == overlayColor) mask[i] = 1
        }
        return mask
    }

    /**
     * Rebuilds an ARGB_8888 overlay bitmap from the binary mask.
     * Foreground pixels (mask == 1) are painted with [MagicTouchSegmenter.OVERLAY_COLOR];
     * background pixels (mask == 0) are transparent.
     */
    fun rebuildOverlay(mask: IntArray, width: Int, height: Int): Bitmap {
        val pixels = IntArray(width * height)
        val overlayColor = MagicTouchSegmenter.OVERLAY_COLOR
        for (i in pixels.indices) {
            pixels[i] = if (mask[i] == 1) overlayColor else Color.TRANSPARENT
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    /**
     * Applies a brush stroke (circle of radius [brushRadius]) to the mask.
     *
     * @param mask The binary mask to edit (modified in place).
     * @param maskWidth Width of the mask in pixels.
     * @param maskHeight Height of the mask in pixels.
     * @param cx Center x of the brush circle in mask coordinates.
     * @param cy Center y of the brush circle in mask coordinates.
     * @param brushRadius Radius of the brush in mask pixels (clamped to >= 1).
     * @param mode [BrushMode.POSITIVE] sets pixels to 1; [BrushMode.NEGATIVE] sets to 0.
     */
    fun applyBrushDot(
        mask: IntArray,
        maskWidth: Int,
        maskHeight: Int,
        cx: Int,
        cy: Int,
        brushRadius: Int,
        mode: BrushMode,
    ) {
        val r = brushRadius.coerceAtLeast(1)
        val targetValue = if (mode == BrushMode.POSITIVE) 1 else 0
        val r2 = r * r
        val yMin = (cy - r).coerceIn(0, maskHeight - 1)
        val yMax = (cy + r).coerceIn(0, maskHeight - 1)
        val xMin = (cx - r).coerceIn(0, maskWidth - 1)
        val xMax = (cx + r).coerceIn(0, maskWidth - 1)
        for (y in yMin..yMax) {
            val dy = y - cy
            val dy2 = dy * dy
            val rowStart = y * maskWidth
            for (x in xMin..xMax) {
                val dx = x - cx
                if (dx * dx + dy2 <= r2) {
                    mask[rowStart + x] = targetValue
                }
            }
        }
    }

    /**
     * Applies a brush stroke along a line segment between two points.
     * Interpolates linearly between (x0, y0) and (x1, y1), painting a
     * dot at each step so the stroke is continuous.
     *
     * @param mask The binary mask to edit (modified in place).
     * @param maskWidth Width of the mask in pixels.
     * @param maskHeight Height of the mask in pixels.
     * @param x0 Start x in mask coordinates.
     * @param y0 Start y in mask coordinates.
     * @param x1 End x in mask coordinates.
     * @param y1 End y in mask coordinates.
     * @param brushRadius Radius of the brush in mask pixels.
     * @param mode [BrushMode.POSITIVE] or [BrushMode.NEGATIVE].
     */
    fun applyBrushStroke(
        mask: IntArray,
        maskWidth: Int,
        maskHeight: Int,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        brushRadius: Int,
        mode: BrushMode,
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val dist = kotlin.math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
        if (dist < 0.5f) {
            applyBrushDot(mask, maskWidth, maskHeight, x0.toInt(), y0.toInt(), brushRadius, mode)
            return
        }
        // Walk at most one brush-radius per step so we don't leave gaps.
        val step = (brushRadius.coerceAtLeast(1) * 0.5f).coerceAtLeast(1f)
        val steps = (dist / step).toInt().coerceAtLeast(1)
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val px = (x0 + dx * t).toInt()
            val py = (y0 + dy * t).toInt()
            applyBrushDot(mask, maskWidth, maskHeight, px, py, brushRadius, mode)
        }
    }

    /**
     * Returns the percentage of mask pixels that are foreground (value == 1).
     * Result is in [0, 100].
     */
    fun foregroundPercent(mask: IntArray): Int {
        if (mask.isEmpty()) return 0
        val fg = mask.count { it == 1 }
        return fg * 100 / mask.size
    }

    /** True when the mask has no foreground pixels. */
    fun isEmpty(mask: IntArray): Boolean = mask.all { it == 0 }

    /**
     * Returns a deep copy of the mask.
     */
    fun copy(mask: IntArray): IntArray = mask.copyOf()
}
