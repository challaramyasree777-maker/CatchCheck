package com.example.catchcheck.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * A measurement canvas that replaces the Image + separate overlay Box pattern.
 *
 * One node handles sizing (fillMaxWidth + aspectRatio), bitmap drawing,
 * mask overlay, endpoint markers, measurement line, and touch input.
 *
 * Sizing contract:
 *  - Width: fills the parent (Modifier.fillMaxWidth()).
 *  - Height: `width * imageHeight / imageWidth` via `aspectRatio`, so the
 *    bitmap is drawn exactly at the composable size with no letterboxing.
 *  - All coordinates (taps, drags, endpoints) are in raw pixels relative to
 *    the top-left of this composable, matching the [IntSize] reported by
 *    [onCanvasSizeChanged].
 */
@Composable
fun MeasurementCanvas(
    rectifiedBitmap: Bitmap,
    overlayBitmap: Bitmap? = null,
    noseDisplay: Offset? = null,
    tailDisplay: Offset? = null,
    isProcessing: Boolean = false,
    onTap: (Offset) -> Unit,
    onDrag: ((Offset, Offset) -> Unit)? = null,
    onCanvasSizeChanged: (IntSize) -> Unit,
    testTag: String = "measurement_image",
    modifier: Modifier = Modifier,
) {
    val bitmapWidth = rectifiedBitmap.width
    val bitmapHeight = rectifiedBitmap.height
    val aspectRatio = if (bitmapWidth > 0 && bitmapHeight > 0)
        bitmapWidth.toFloat() / bitmapHeight.toFloat() else 1f

    val textMeasurer = rememberTextMeasurer()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .onSizeChanged { size -> onCanvasSizeChanged(size) }
            .semantics { contentDescription = testTag }
            .testTag(testTag)
    ) {
        // Single Canvas draws the bitmap, overlay, endpoints, line, and labels.
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset -> onTap(offset) }
                }
                .then(
                    if (onDrag != null) {
                        Modifier.pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val current = change.position
                                onDrag(current - dragAmount, current)
                            }
                        }
                    } else Modifier
                )
        ) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            if (canvasWidth <= 0f || canvasHeight <= 0f) return@Canvas

            // 1. Draw rectified bitmap, scaled to exactly the canvas size.
            drawImage(
                image = rectifiedBitmap.asImageBitmap(),
                dstSize = IntSize(canvasWidth.roundToInt(), canvasHeight.roundToInt()),
            )

            // 2. Draw mask overlay (AI-assisted measurement only).
            overlayBitmap?.let {
                drawImage(
                    image = it.asImageBitmap(),
                    dstSize = IntSize(canvasWidth.roundToInt(), canvasHeight.roundToInt()),
                )
            }

            // 3. Draw measurement line between endpoints.
            val n = noseDisplay
            val t = tailDisplay
            if (n != null && t != null) {
                drawLine(
                    color = Color(0xFF48CAE4),
                    start = n,
                    end = t,
                    strokeWidth = 3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                )
            }

            // 4. Draw endpoint circles.
            val radiusPx = 14.dp.toPx()
            listOf(
                Triple(n, Color(0xFF00B4D8), "NOSE"),
                Triple(t, Color(0xFF00B4D8), "TAIL"),
            ).forEach { (pt, color, label) ->
                if (pt != null) {
                    // Outer ring
                    drawCircle(
                        color = color,
                        radius = radiusPx + 4.dp.toPx(),
                        center = pt,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                    // Filled inner circle
                    drawCircle(
                        color = Color(0xFF48CAE4).copy(alpha = 0.6f),
                        radius = radiusPx,
                        center = pt,
                    )
                    // Label text
                    val labelLayout = textMeasurer.measure(
                        text = label,
                        style = TextStyle(
                            color = Color.White,
                            fontSize = 11.sp,
                        ),
                    )
                    val labelX = pt.x - labelLayout.size.width / 2f
                    val labelY = pt.y - radiusPx - 28.dp.toPx() - labelLayout.size.height
                    // Background pill behind the label
                    drawRoundRect(
                        color = Color(0x99000000),
                        topLeft = Offset(labelX - 4f, labelY - 2f),
                        size = androidx.compose.ui.geometry.Size(
                            labelLayout.size.width + 8f,
                            labelLayout.size.height + 4f,
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f),
                    )
                    drawText(
                        textLayoutResult = labelLayout,
                        topLeft = Offset(labelX, labelY),
                    )
                }
            }
        }

        // Loading/progress indicator overlaid at center.
        if (isProcessing) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp),
                color = Color(0xFF48CAE4),
                strokeWidth = 4.dp,
            )
        }
    }
}
