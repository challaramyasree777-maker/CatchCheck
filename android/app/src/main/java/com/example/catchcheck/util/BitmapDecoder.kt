package com.example.catchcheck.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Shared image-decoding utility used by every screen that loads a photo
 * from the camera or gallery picker.
 *
 * Decodes the image at [uri] via [ImageDecoder] (which applies EXIF
 * orientation automatically on API 28+), downsampling the longest side to
 * at most [maxDim] pixels. Uses software allocation to avoid GPU memory
 * pressure on large images.
 *
 * Previously duplicated in CaptureScreen, MeasurementScreen,
 * AIMeasurementScreen, and CalibrationScreen.
 */
fun decodeDownsampledBitmap(context: Context, uri: Uri, maxDim: Int = MAX_IMAGE_DIM): Bitmap {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        val largest = max(width, height)
        if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest
            decoder.setTargetSize(
                (width * scale).roundToInt(),
                (height * scale).roundToInt(),
            )
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}

/** Maximum dimension in pixels for decoded bitmaps (longest side). */
const val MAX_IMAGE_DIM = 1920
