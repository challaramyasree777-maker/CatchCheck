package com.example.catchcheck.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.components.containers.NormalizedKeypoint
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.interactivesegmenter.InteractiveSegmenter
import com.google.mediapipe.tasks.vision.interactivesegmenter.InteractiveSegmenterOptions
import com.google.mediapipe.tasks.vision.interactivesegmenter.Stroke

/**
 * Thin wrapper around MediaPipe's [InteractiveSegmenter] running the bundled
 * MagicTouch v2 model (interactive_segmenter_v2 / int8) on the CPU delegate.
 *
 * Threading contract: this class is not internally synchronized — call
 * [load], [setInputImage] and [segmentAtPoint] from a single worker thread
 * (e.g. `Dispatchers.Default`). Every failure throws an exception with a
 * readable message; callers are responsible for catching and surfacing it.
 */
class MagicTouchSegmenter(private val context: Context) {

    companion object {
        /** Asset name inside app/src/main/assets. */
        const val MODEL_ASSET = "interactive_segmentation.task"

        /** Mask confidence above which a pixel counts as the selected object. */
        private const val FOREGROUND_THRESHOLD = 0.5f

        /** Teal overlay color with ~53% alpha, matching the app accent. */
        @JvmStatic
        val OVERLAY_COLOR: Int = Color.argb(135, 0, 185, 220)

        /** Any NaN/Inf tap coordinate is clamped to a sane range by the caller. */
        fun sanitize(norm: Float): Float = norm.coerceIn(0f, 1f)
    }

    private var segmenter: InteractiveSegmenter? = null

    val isLoaded: Boolean
        get() = segmenter != null

    /** Duration of the last successful [load] call, in milliseconds. */
    @Volatile
    var loadTimeMs: Long = 0L
        private set

    /**
     * Loads the bundled MagicTouch model with the CPU delegate.
     * Delegates are not assumed to be faster on GPU — CPU first.
     *
     * @throws MediaPipeException-ish (any Exception) with a readable message if
     * the asset is missing, corrupt, or the native runtime fails to initialise.
     */
    fun load() {
        close() // drop any previous instance before creating a new one
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath(MODEL_ASSET)
            .setDelegate(Delegate.CPU)
            .build()
        val options = InteractiveSegmenterOptions.builder()
            .setBaseOptions(baseOptions)
            .build()
        val startedAt = SystemClock.uptimeMillis()
        segmenter = InteractiveSegmenter.createFromOptions(context, options)
        loadTimeMs = SystemClock.uptimeMillis() - startedAt
    }

    /**
     * Binds the given bitmap as the image for subsequent [segmentAtPoint] calls.
     * The bitmap is copied to ARGB_8888 if needed (source bitmap is not mutated).
     */
    fun setInputImage(bitmap: Bitmap) {
        val active = segmenter ?: throw IllegalStateException("Segmenter not loaded")
        val argb = if (bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        }
        try {
            val mpImage = BitmapImageBuilder(argb).build()
            try {
                active.setImage(mpImage)
            } finally {
                mpImage.close()
            }
        } finally {
            if (argb !== bitmap) argb.recycle()
        }
    }

    data class SegmentResult(
        val overlayBitmap: Bitmap?,
        val maskWidth: Int,
        val maskHeight: Int,
        val foregroundPercent: Int,
        val inferenceTimeMs: Long,
    )

    /**
     * Runs one interactive segmentation pass at the given normalized point
     * (0f..1f on each axis, relative to the image bound via [setInputImage]).
     *
     * The returned [SegmentResult.overlayBitmap] is a translucent (ARGB) bitmap
     * the same size as the input image; non-selected pixels are fully transparent.
     * It is `null` when the model selected nothing above the confidence threshold.
     */
    fun segmentAtPoint(normX: Float, normY: Float): SegmentResult {
        val active = segmenter ?: throw IllegalStateException("Segmenter not loaded")

        val stroke = Stroke.builder()
            .setBrushMode(Stroke.BrushMode.POSITIVE)
            .setPoints(
                listOf(
                    NormalizedKeypoint.create(
                        sanitize(normX),
                        sanitize(normY)
                    )
                )
            )
            .setCompleted(true)
            .build()

        val startedAt = SystemClock.uptimeMillis()
        val resultImage: MPImage = active.segment(listOf(stroke))
        val inferenceTimeMs = SystemClock.uptimeMillis() - startedAt

        try {
            val width = resultImage.width
            val height = resultImage.height
            val pixelCount = width * height
            val floatMask = ByteBufferExtractor.extract(resultImage).asFloatBuffer()
            // The model can emit a strided layout; derive the channel stride from capacity.
            val channels =
                if (pixelCount > 0) (floatMask.capacity() / pixelCount).coerceAtLeast(1) else 1

            val pixels = IntArray(pixelCount)
            var selected = 0
            for (i in 0 until pixelCount) {
                val raw = floatMask.get(i * channels)
                val confidence = if (raw.isFinite()) raw else 0f
                if (confidence > FOREGROUND_THRESHOLD) {
                    selected++
                    pixels[i] = OVERLAY_COLOR
                } else {
                    pixels[i] = Color.TRANSPARENT
                }
            }

            val overlay = if (selected > 0) {
                Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
            } else {
                null
            }
            return SegmentResult(
                overlayBitmap = overlay,
                maskWidth = width,
                maskHeight = height,
                foregroundPercent = if (pixelCount > 0) selected * 100 / pixelCount else 0,
                inferenceTimeMs = inferenceTimeMs,
            )
        } finally {
            resultImage.close()
        }
    }

    /** Releases the native model and image resources. Safe to call repeatedly. */
    fun close() {
        segmenter?.close()
        segmenter = null
    }
}
