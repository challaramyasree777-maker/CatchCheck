package com.example.catchcheck.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.catchcheck.ml.MagicTouchSegmenter
import com.example.catchcheck.ui.components.rememberGalleryImagePicker
import com.example.catchcheck.ui.theme.Navy800
import com.example.catchcheck.ui.theme.OnSurface
import com.example.catchcheck.ui.theme.OnSurfaceVariant
import com.example.catchcheck.ui.theme.StatusBelow
import com.example.catchcheck.ui.theme.StatusCompliant
import com.example.catchcheck.ui.theme.SurfaceContainer
import com.example.catchcheck.ui.theme.Teal300
import com.example.catchcheck.ui.theme.Teal400
import com.example.catchcheck.ui.theme.Teal500
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Inference images are downsampled to at most this many pixels on the longest side. */
private const val MAX_IMAGE_DIM = 1024

private sealed interface ModelState {
    data object Loading : ModelState
    data class Loaded(val loadTimeMs: Long) : ModelState
    data class Failed(val message: String) : ModelState
}

/**
 * TEMPORARY smoke-test screen for MediaPipe MagicTouch interactive segmentation.
 * Not part of the production flow — used only to verify model load + tap-to-segment
 * on a real device. Will be removed once the real capture flow is built.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AISmokeTestScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val segmenter = remember { MagicTouchSegmenter(context.applicationContext) }
    val scope = rememberCoroutineScope()

    var modelState by remember { mutableStateOf<ModelState>(ModelState.Loading) }
    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var overlayBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var tapPoint by remember { mutableStateOf<Offset?>(null) }
    var imageAreaSize by remember { mutableStateOf(IntSize.Zero) }
    var isSegmenting by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Pick an image, then tap an object to segment it.") }
    var isStatusError by remember { mutableStateOf(false) }

    fun loadModel() {
        scope.launch {
            modelState = ModelState.Loading
            try {
                withContext(Dispatchers.Default) { segmenter.load() }
                modelState = ModelState.Loaded(segmenter.loadTimeMs)
                statusText = "Model ready. Pick an image, then tap an object to segment it."
                isStatusError = false
            } catch (t: Throwable) {
                val message = t.message ?: t.javaClass.simpleName
                modelState = ModelState.Failed(message)
                statusText = "Model load failed: $message"
                isStatusError = true
            }
        }
    }

    LaunchedEffect(Unit) { loadModel() }

    DisposableEffect(Unit) {
        onDispose { segmenter.close() }
    }

    val pickImage = rememberGalleryImagePicker { uri ->
        if (uri == null) return@rememberGalleryImagePicker // user cancelled
        scope.launch {
            try {
                val bitmap = withContext(Dispatchers.Default) {
                    decodeDownsampledBitmap(context, uri, MAX_IMAGE_DIM)
                }
                baseBitmap = bitmap
                overlayBitmap = null
                tapPoint = null
                statusText = "Image loaded (${bitmap.width}\u00D7${bitmap.height}). " +
                    if (segmenter.isLoaded)
                        "Tap the object you want to segment."
                    else
                        "Waiting for the model to finish loading."
                isStatusError = false
            } catch (t: Throwable) {
                val message = t.message ?: t.javaClass.simpleName
                statusText = "Could not load image: $message"
                isStatusError = true
            }
        }
    }

    fun handleTap(position: Offset) {
        val bitmap = baseBitmap
        if (bitmap == null) {
            statusText = "Pick an image first."
            isStatusError = true
            return
        }
        if (!segmenter.isLoaded) {
            statusText = "Model is not loaded yet — wait for it or retry the model load."
            isStatusError = true
            return
        }
        if (isSegmenting) return

        val rect = fittedImageRect(
            container = imageAreaSize,
            image = IntSize(bitmap.width, bitmap.height)
        ) ?: return
        if (!rect.contains(position)) {
            statusText = "Tap inside the image."
            isStatusError = true
            return
        }

        val normX = ((position.x - rect.left) / rect.width).coerceIn(0f, 1f)
        val normY = ((position.y - rect.top) / rect.height).coerceIn(0f, 1f)
        tapPoint = position
        overlayBitmap = null
        isSegmenting = true
        statusText = "Segmenting\u2026"
        isStatusError = false

        scope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    segmenter.setInputImage(bitmap)
                    segmenter.segmentAtPoint(normX, normY)
                }
                overlayBitmap = result.overlayBitmap
                statusText = if (result.overlayBitmap != null) {
                    "Mask: ${result.maskWidth}\u00D7${result.maskHeight} \u00B7 " +
                        "foreground ~${result.foregroundPercent}% \u00B7 " +
                        "inference ${result.inferenceTimeMs} ms"
                } else {
                    "No object selected at that point (empty mask). " +
                        "Tap the middle of the fish and try again."
                }
                isStatusError = result.overlayBitmap == null
            } catch (t: Throwable) {
                overlayBitmap = null
                val message = t.message ?: t.javaClass.simpleName
                statusText = "Segmentation failed: $message"
                isStatusError = true
            } finally {
                isSegmenting = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Screen header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = OnSurface
                )
            }
            Column {
                Text(
                    text = "AI Smoke Test",
                    style = MaterialTheme.typography.headlineMedium,
                    color = OnSurface
                )
                Text(
                    text = "MediaPipe MagicTouch \u00B7 CPU delegate \u00B7 TEST ONLY",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant
                )
            }
        }

        // Model status card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
            shape = MaterialTheme.shapes.medium
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when (modelState) {
                        is ModelState.Loading -> Icons.Default.HourglassEmpty
                        is ModelState.Loaded -> Icons.Default.CheckCircle
                        is ModelState.Failed -> Icons.Default.ErrorOutline
                    },
                    contentDescription = null,
                    tint = when (modelState) {
                        is ModelState.Loading -> OnSurfaceVariant
                        is ModelState.Loaded -> StatusCompliant
                        is ModelState.Failed -> StatusBelow
                    },
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Segmentation model",
                        style = MaterialTheme.typography.labelLarge,
                        color = OnSurface
                    )
                    Text(
                        text = when (val state = modelState) {
                            is ModelState.Loading -> "Loading MagicTouch v2 (int8) on CPU\u2026"
                            is ModelState.Loaded ->
                                "Loaded in ${state.loadTimeMs} ms \u00B7 " +
                                    "${MagicTouchSegmenter.MODEL_ASSET} \u00B7 CPU delegate"
                            is ModelState.Failed -> "Load failed: ${state.message}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = when (modelState) {
                            is ModelState.Failed -> StatusBelow
                            else -> OnSurfaceVariant
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = pickImage,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pick Image", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = {
                    overlayBitmap = null
                    tapPoint = null
                    statusText = "Mask cleared. Tap the image to segment again."
                    isStatusError = false
                },
                enabled = overlayBitmap != null,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Clear Mask", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (modelState is ModelState.Failed) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = ::loadModel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Teal500,
                    contentColor = Navy800
                )
            ) {
                Text("Retry Model Load", style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Image display area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onSizeChanged { imageAreaSize = it }
                .pointerInput(baseBitmap) {
                    detectTapGestures(onTap = ::handleTap)
                }
        ) {
            val bitmap = baseBitmap
            if (bitmap == null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = OnSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No image selected",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceVariant
                    )
                }
            } else {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Selected image",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                overlayBitmap?.let { mask ->
                    Image(
                        bitmap = mask.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (isSegmenting) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(40.dp),
                    color = Teal400,
                    strokeWidth = 4.dp
                )
            }

            tapPoint?.let { point ->
                val markerHalfPx = with(density) { 6.dp.toPx() }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (point.x - markerHalfPx).roundToInt(),
                                (point.y - markerHalfPx).roundToInt()
                            )
                        }
                        .size(12.dp)
                        .background(color = Teal300, shape = CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Inference status line
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isStatusError) StatusBelow else Teal300,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = SurfaceContainer.copy(alpha = 0.6f)
            ),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(
                text = "Temporary smoke-test screen \u2014 not part of the measurement flow. " +
                    "Inference runs on CPU with the image downsampled to \u2264${MAX_IMAGE_DIM} px " +
                    "on the longest side.",
                style = MaterialTheme.typography.bodySmall,
                color = OnSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

/** Fit an image inside a container (ContentScale.Fit), returning the displayed rect. */
private fun fittedImageRect(container: IntSize, image: IntSize): Rect? {
    if (container.width <= 0 || container.height <= 0 ||
        image.width <= 0 || image.height <= 0
    ) {
        return null
    }
    val scale = min(
        container.width.toFloat() / image.width,
        container.height.toFloat() / image.height
    )
    val displayWidth = image.width * scale
    val displayHeight = image.height * scale
    val left = (container.width - displayWidth) / 2f
    val top = (container.height - displayHeight) / 2f
    return Rect(left, top, left + displayWidth, top + displayHeight)
}

/**
 * Decodes the image at [uri], downsampling so the longest side is at most [maxDim]
 * pixels. Uses [ImageDecoder] so EXIF orientation is applied automatically.
 */
private fun decodeDownsampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        val largest = max(width, height)
        if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest
            decoder.setTargetSize(
                (width * scale).roundToInt(),
                (height * scale).roundToInt()
            )
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}