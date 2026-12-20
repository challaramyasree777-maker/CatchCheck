package com.example.catchcheck.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.catchcheck.calibration.ArUcoCalibrator
import com.example.catchcheck.calibration.CalibrationOutput
import com.example.catchcheck.calibration.CalibrationStatus
import com.example.catchcheck.calibration.MatCalibrationProfile
import com.example.catchcheck.calibration.MatSize
import com.example.catchcheck.calibration.RESIDUAL_DIAGNOSTIC_LABEL
import com.example.catchcheck.opencv.OpenCvRuntime
import com.example.catchcheck.ui.components.rememberGalleryImagePicker
import com.example.catchcheck.ui.theme.MeasurementValue
import com.example.catchcheck.ui.theme.Navy800
import com.example.catchcheck.ui.theme.OnSurface
import com.example.catchcheck.ui.theme.OnSurfaceVariant
import com.example.catchcheck.ui.theme.StatusBelow
import com.example.catchcheck.ui.theme.StatusBorderline
import com.example.catchcheck.ui.theme.StatusCompliant
import com.example.catchcheck.ui.theme.SurfaceContainer
import com.example.catchcheck.ui.theme.Teal300
import com.example.catchcheck.ui.theme.Teal400
import com.example.catchcheck.ui.theme.Teal500
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt
import java.io.File

private const val MAX_IMAGE_DIM = 1920

/**
 * Camera capture screen using [ActivityResultContracts.TakePicture] with an
 * app-owned content URI. After capture (or gallery pick), the image is
 * automatically calibrated against the printed reference mat.
 *
 * The user sees:
 *  1. What went wrong (markers missing, poor geometry, etc.)
 *  2. Processing duration (ms)
 *  3. Rectified preview when calibration succeeds
 */
@Composable
fun CaptureScreen(
    onNavigateBack: () -> Unit,
    onNavigateToMeasurement: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // State
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rectifiedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var calibrationOutput by remember { mutableStateOf<CalibrationOutput?>(null) }
    var statusText by remember { mutableStateOf("Take a photo or pick from gallery.") }
    var isStatusError by remember { mutableStateOf(false) }
    var isRunning by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableStateOf(0L) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }

    // ---- Calibration ----
    fun runCalibration(bmp: Bitmap) {
        if (!OpenCvRuntime.isLoaded) {
            statusText = "OpenCV native library is not loaded. Please restart the app."
            isStatusError = true
            return
        }
        if (isRunning) return
        isRunning = true
        rectifiedBitmap = null
        calibrationOutput = null
        elapsedMs = 0

        scope.launch {
            try {
                val start = System.currentTimeMillis()
                val run = withContext(Dispatchers.Default) {
                    ArUcoCalibrator().calibrate(bmp, MatCalibrationProfile(matSize = MatSize.A4))
                }
                elapsedMs = System.currentTimeMillis() - start

                calibrationOutput = run.output
                rectifiedBitmap = run.rectifiedBitmap
                statusText = buildResultMessage(run.output, elapsedMs)
                isStatusError = run.output.status != CalibrationStatus.OK
            } catch (t: Throwable) {
                elapsedMs = 0
                statusText = "Calibration error: ${t.message ?: t.javaClass.simpleName}"
                isStatusError = true
            } finally {
                isRunning = false
            }
        }
    }

    // ---- Camera launcher (TakePicture) ----
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = photoUri
        if (success && uri != null) {
            scope.launch {
                try {
                    val bmp = withContext(Dispatchers.Default) {
                        decodeDownsampledBitmap(context, uri, MAX_IMAGE_DIM)
                    }
                    capturedBitmap = bmp
                    statusText = "Photo captured (${bmp.width}\u00D7${bmp.height}). Running calibration\u2026"
                    isStatusError = false
                    runCalibration(bmp)
                } catch (t: Throwable) {
                    statusText = "Failed to load photo: ${t.message ?: t.javaClass.simpleName}"
                    isStatusError = true
                }
            }
        } else {
            statusText = "Photo capture cancelled or failed."
            isStatusError = true
        }
    }

    /** Create an app-owned content URI for the camera to write to. */
    fun createPhotoUri(): Uri {
        val capturesDir = File(context.cacheDir, "captures")
        if (!capturesDir.exists()) capturesDir.mkdirs()
        val file = File(capturesDir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun takePhoto() {
        statusText = "Launching camera\u2026"
        isStatusError = false
        val uri = createPhotoUri()
        photoUri = uri
        cameraLauncher.launch(uri)
    }

    // ---- Gallery picker (kept as fallback) ----
    val pickImage = rememberGalleryImagePicker { uri ->
        if (uri == null) return@rememberGalleryImagePicker
        scope.launch {
            try {
                val bmp = withContext(Dispatchers.Default) {
                    decodeDownsampledBitmap(context, uri, MAX_IMAGE_DIM)
                }
                capturedBitmap = bmp
                statusText = "Gallery image loaded (${bmp.width}\u00D7${bmp.height}). Running calibration\u2026"
                isStatusError = false
                runCalibration(bmp)
            } catch (t: Throwable) {
                statusText = "Failed to load image: ${t.message ?: t.javaClass.simpleName}"
                isStatusError = true
            }
        }
    }

    // ---- UI ----
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 24.dp)
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.Default.ArrowBack, "Back", tint = OnSurface)
            }
            Text("Capture", style = MaterialTheme.typography.headlineMedium, color = OnSurface)
        }

        // Photo preview area
        val bmp = capturedBitmap
        if (bmp != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.large,
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Captured photo",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            // Placeholder
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.large,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.CameraAlt, null,
                            tint = Teal500.copy(alpha = 0.4f),
                            modifier = Modifier.size(64.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "No photo captured",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Status
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when {
                        isRunning -> {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Teal400, strokeWidth = 3.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Processing\u2026", style = MaterialTheme.typography.bodyMedium, color = Teal300)
                        }
                        calibrationOutput?.status == CalibrationStatus.OK -> {
                            Icon(Icons.Default.CheckCircle, null, tint = StatusCompliant, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(statusText, style = MaterialTheme.typography.bodyMedium, color = StatusCompliant)
                        }
                        isStatusError || calibrationOutput != null -> {
                            Icon(Icons.Default.ErrorOutline, null, tint = StatusBelow, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(statusText, style = MaterialTheme.typography.bodyMedium, color = StatusBelow)
                        }
                        else -> {
                            Text(statusText, style = MaterialTheme.typography.bodyMedium, color = OnSurfaceVariant)
                        }
                    }
                }

                // Processing time
                if (elapsedMs > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Processing time: ${elapsedMs} ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceVariant,
                    )
                }

                // Result detail
                calibrationOutput?.let { out ->
                    if (out.status == CalibrationStatus.OK && out.residualMm.isFinite()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Residual: ${"%.2f".format(out.residualMm)} mm — $RESIDUAL_DIAGNOSTIC_LABEL",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceVariant,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Profile: ${out.calibrationId} · Mat: ${out.matSize.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Rectified preview
        val rect = rectifiedBitmap
        if (rect != null && calibrationOutput?.status == CalibrationStatus.OK) {
            Spacer(Modifier.height(16.dp))
            Text(
                "Rectified mat (calibrated)",
                style = MaterialTheme.typography.labelLarge,
                color = OnSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Navy800),
                shape = MaterialTheme.shapes.medium,
            ) {
                Image(
                    bitmap = rect.asImageBitmap(),
                    contentDescription = "Rectified mat",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Take Photo
            Button(
                onClick = ::takePhoto,
                modifier = Modifier.weight(1f).height(56.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(containerColor = Teal500, contentColor = Navy800),
                enabled = !isRunning,
            ) {
                Icon(Icons.Default.Camera, null, Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Take Photo", style = MaterialTheme.typography.labelLarge)
            }

            // Pick from Gallery
            OutlinedButton(
                onClick = pickImage,
                modifier = Modifier.weight(1f).height(56.dp),
                shape = MaterialTheme.shapes.large,
                enabled = !isRunning,
            ) {
                Icon(Icons.Default.PhotoLibrary, null, Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Gallery", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Navigate to measurement
        if (calibrationOutput?.status == CalibrationStatus.OK) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onNavigateToMeasurement?.invoke() },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = StatusCompliant, contentColor = Navy800),
            ) {
                Text("Proceed to Measurement", style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(Modifier.height(16.dp))

        // Error guidance
        if (calibrationOutput?.status != null && calibrationOutput?.status != CalibrationStatus.OK) {
            CalibrationErrorCard(calibrationOutput!!)
        }

        Spacer(Modifier.height(16.dp))

        // Alignment guidance
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
            shape = MaterialTheme.shapes.medium,
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Default.CameraAlt, null, tint = Teal400, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Capture Tips", style = MaterialTheme.typography.labelLarge, color = OnSurface)
                    Text(
                        "Position the fish on the printed mat with all four ArUco markers (0\u20133) visible. " +
                            "Avoid glare, shadows, and tilted views.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Error guidance
// ---------------------------------------------------------------------------

@Composable
private fun CalibrationErrorCard(out: CalibrationOutput) {
    val (title, detail) = when (out.status) {
        CalibrationStatus.MISSING_MARKERS -> {
            val present = out.detectedIds.ifEmpty { listOf("none") }
            val missing = out.missingIds.ifEmpty { listOf("unknown") }
            "Missing markers" to
                "Detected: ${present.joinToString(", ")}. Missing: ${missing.joinToString(", ")}. " +
                "Make sure all four corner markers (0, 1, 2, 3) are visible and unobstructed."
        }
        CalibrationStatus.INVALID_GEOMETRY ->
            "Invalid geometry" to
                "The marker layout could not be matched to a known mat geometry. " +
                "Check that the mat is flat, the photo is reasonably straight, " +
                "and marker IDs 0, 1, 2, 3 are correctly arranged."
        CalibrationStatus.RESIDUAL_TOO_HIGH ->
            "Poor fit" to
                "The marker positions do not fit the reference geometry well enough. " +
                "Retake with better lighting, avoid reflections, and keep the mat flat."
        CalibrationStatus.SCALE_INCONSISTENT ->
            "Print scale mismatch" to
                "The printed mat dimensions do not match the expected scale. " +
                "Verify the mat was printed at 100% (no scaling or fit-to-page)."
        CalibrationStatus.NOT_LOADED ->
            "OpenCV not available" to
                "The OpenCV native library could not be loaded. " +
                "Please restart the app. If the problem persists, reinstall."
        CalibrationStatus.FAILED ->
            "Calibration failed" to
                "An unexpected error occurred: ${out.message}. Please retry."
        else -> "" to ""
    }

    if (title.isNotEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = StatusBelow.copy(alpha = 0.12f)),
            shape = MaterialTheme.shapes.medium,
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Default.Warning, null, tint = StatusBelow, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = StatusBelow)
                    Spacer(Modifier.height(4.dp))
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

private fun buildResultMessage(out: CalibrationOutput, elapsedMs: Long): String {
    return when (out.status) {
        CalibrationStatus.OK ->
            "Calibration OK · ${out.detectedIds.size}/4 markers · ${elapsedMs} ms"
        CalibrationStatus.MISSING_MARKERS ->
            "Missing marker(s): ${out.missingIds.joinToString(", ")}. All four markers (0\u20133) required. (${elapsedMs} ms)"
        CalibrationStatus.INVALID_GEOMETRY ->
            "Could not solve geometry from detected markers. (${elapsedMs} ms)"
        CalibrationStatus.RESIDUAL_TOO_HIGH ->
            "Fit residual too high (${elapsedMs} ms)"
        CalibrationStatus.SCALE_INCONSISTENT ->
            "Print scale inconsistent (${elapsedMs} ms)"
        CalibrationStatus.NOT_LOADED ->
            "OpenCV not loaded"
        CalibrationStatus.FAILED ->
            "Calibration failed: ${out.message}"
    }
}

private fun decodeDownsampledBitmap(context: android.content.Context, uri: Uri, maxDim: Int): Bitmap {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        val largest = max(width, height)
        if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest
            decoder.setTargetSize((width * scale).roundToInt(), (height * scale).roundToInt())
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}
