package com.example.catchcheck.ml

import org.junit.Assert.*
import org.junit.Test

/**
 * Pure-JVM unit tests for [MaskEditor] IntArray-based operations.
 * Bitmap-wrapping methods (overlayToMask with non-null bitmap, rebuildOverlay)
 * are verified via on-device instrumented tests since the JVM unit test
 * runner does not provide a real `android.graphics.Bitmap`.
 */
class MaskEditorTest {

    // ------------------------------------------------------------------
    // overlayToMask — null / edge cases
    // ------------------------------------------------------------------

    @Test
    fun `overlayToMask returns all zeros for null overlay`() {
        val mask = MaskEditor.overlayToMask(null, 10, 10)
        assertEquals(100, mask.size)
        mask.forEach { assertEquals(0, it) }
    }

    @Test
    fun `overlayToMask dimension matches request`() {
        val mask = MaskEditor.overlayToMask(null, 7, 3)
        assertEquals(21, mask.size)
    }

    // ------------------------------------------------------------------
    // applyBrushDot
    // ------------------------------------------------------------------

    @Test
    fun `applyBrushDot paints a circle`() {
        val w = 10; val h = 10
        val mask = IntArray(w * h)
        MaskEditor.applyBrushDot(mask, w, h, 5, 5, 3, MaskEditor.BrushMode.POSITIVE)
        assertEquals(1, mask[5 * w + 5])
        assertEquals(0, mask[0])
        val count = mask.count { it == 1 }
        assertTrue("expected at least 20 painted pixels, got $count", count >= 20)
        assertTrue("expected at most 40 painted pixels, got $count", count <= 40)
    }

    @Test
    fun `applyBrushDot negative mode clears pixels`() {
        val w = 10; val h = 10
        val mask = IntArray(w * h) { 1 }
        MaskEditor.applyBrushDot(mask, w, h, 5, 5, 3, MaskEditor.BrushMode.NEGATIVE)
        assertEquals(0, mask[5 * w + 5])
        assertEquals(1, mask[0])
    }

    @Test
    fun `applyBrushDot clamps to bounds`() {
        val w = 8; val h = 8
        val mask = IntArray(w * h)
        MaskEditor.applyBrushDot(mask, w, h, 0, 0, 100, MaskEditor.BrushMode.POSITIVE)
        mask.forEach { assertEquals(1, it) }
    }

    @Test
    fun `applyBrushDot with radius 0 coerces to at least 1`() {
        val w = 5; val h = 5
        val mask = IntArray(w * h)
        MaskEditor.applyBrushDot(mask, w, h, 2, 2, 0, MaskEditor.BrushMode.POSITIVE)
        // Radius is coerced to 1, so centre + cross pattern gets painted (~5 px).
        assertEquals(1, mask[2 * w + 2])
        assertTrue("expected >= 4 painted pixels, got ${mask.count { it == 1 }}", mask.count { it == 1 } >= 4)
    }

    @Test
    fun `applyBrushDot edge of mask`() {
        val w = 8; val h = 8
        val mask = IntArray(w * h)
        MaskEditor.applyBrushDot(mask, w, h, 0, 0, 2, MaskEditor.BrushMode.POSITIVE)
        // Only top-left quadrant should be painted — should NOT crash.
        assertTrue(mask[0] == 1)
        assertTrue(mask.count { it == 1 } > 0)
    }

    // ------------------------------------------------------------------
    // applyBrushStroke
    // ------------------------------------------------------------------

    @Test
    fun `applyBrushStroke paints a line`() {
        val w = 20; val h = 5
        val mask = IntArray(w * h)
        MaskEditor.applyBrushStroke(mask, w, h, 2f, 2f, 17f, 2f, 2, MaskEditor.BrushMode.POSITIVE)
        // All pixels along y=2 from x~0 to x~19 should be painted
        for (x in 0 until w) {
            assertEquals("pixel at x=$x", 1, mask[2 * w + x])
        }
        assertEquals(0, mask[0])
    }

    @Test
    fun `applyBrushStroke zero length paints a dot`() {
        val w = 8; val h = 8
        val mask = IntArray(w * h)
        MaskEditor.applyBrushStroke(mask, w, h, 4f, 4f, 4f, 4f, 2, MaskEditor.BrushMode.POSITIVE)
        assertEquals(1, mask[4 * w + 4])
        assertTrue(mask.count { it == 1 } > 0)
    }

    @Test
    fun `applyBrushStroke negative mode erases along line`() {
        val w = 20; val h = 5
        val mask = IntArray(w * h) { 1 }
        MaskEditor.applyBrushStroke(mask, w, h, 2f, 2f, 17f, 2f, 2, MaskEditor.BrushMode.NEGATIVE)
        // Centre of line should be cleared
        assertEquals(0, mask[2 * w + 10])
        // Corner unaffected
        assertEquals(1, mask[0])
    }

    // ------------------------------------------------------------------
    // foregroundPercent / isEmpty / copy
    // ------------------------------------------------------------------

    @Test
    fun `foregroundPercent returns correct percentage`() {
        val mask = IntArray(100) { if (it < 25) 1 else 0 }
        assertEquals(25, MaskEditor.foregroundPercent(mask))
    }

    @Test
    fun `foregroundPercent empty mask returns 0`() {
        assertEquals(0, MaskEditor.foregroundPercent(IntArray(36)))
    }

    @Test
    fun `foregroundPercent full mask returns 100`() {
        assertEquals(100, MaskEditor.foregroundPercent(IntArray(64) { 1 }))
    }

    @Test
    fun `foregroundPercent single pixel`() {
        val mask = IntArray(100)
        mask[42] = 1
        assertEquals(1, MaskEditor.foregroundPercent(mask))
    }

    @Test
    fun `isEmpty returns true for all zeros`() {
        assertTrue(MaskEditor.isEmpty(IntArray(25)))
    }

    @Test
    fun `isEmpty returns false when any foreground`() {
        val mask = IntArray(25); mask[12] = 1
        assertFalse(MaskEditor.isEmpty(mask))
    }

    @Test
    fun `copy produces independent array`() {
        val mask = IntArray(16) { it % 2 }
        val copy = MaskEditor.copy(mask)
        assertArrayEquals(mask, copy)
        copy[0] = 99
        assertEquals(0, mask[0])
    }
}
