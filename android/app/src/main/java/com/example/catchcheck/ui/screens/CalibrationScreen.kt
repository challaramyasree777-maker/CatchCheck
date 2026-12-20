package com.example.catchcheck.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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

/** Calibration images are downsampled to at most this many pixels on the longest side. */
private const val MAX_IMAGE_DIM = 1920

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var matSize by remember { mutableStateOf(MatSize.A4) }
    var actualMarker by remember { mutableStateOf(matSize.designed.markerMm.toTextBox()) }
    var actualH by remember { mutableStateOf(matSize.designed.hSpacingMm.toTextBox()) }
    var actualV by remember { mutableStateOf(matSize.designed.vSpacingMm.toTextBox()) }
    var maxResidual by remember { mutableStateOf("2.0") }
    var maxAnisotropy by remember { mutableStateOf("1.0") }        // percent
    var maxDisagreement by remember { mutableStateOf("2.0") }      // percent

    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rectifiedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var result by remember { mutableStateOf<CalibrationOutput?>(null) }
    var statusText by remember { mutableStateOf("Pick a mat photo, then calibrate.") }
    var isStatusError by remember { mutableStateOf(false) }
    var isRunning by remember { mutableStateOf(false) }

    fun onMatSizeChanged(next: MatSize) {
        matSize = next
        actualMarker = next.designed.markerMm.toTextBox()
        actualH = next.designed.hSpacingMm.toTextBox()
        actualV = next.designed.vSpacingMm.toTextBox()
        result = null
        rectifiedBitmap = null
    }

    fun buildProfileOrNull(): MatCalibrationProfile? {
        val am = actualMarker.toDoubleOrNull()
        val ah = actualH.toDoubleOrNull()
        val av = actualV.toDoubleOrNull()
        val mr = maxResidual.toDoubleOrNull()
        val ma = maxAnisotropy.toDoubleOrNull()
        val md = maxDisagreement.toDoubleOrNull()
        if (am == null || ah == null || av == null || mr == null || ma == null || md == null) {
            statusText = "Enter valid numbers for all measured dimensions and limits."
            isStatusError = true
            return null
        }
        if (am <= 0 || ah <= 0 || av <= 0 || mr <= 0 || ma <= 0 || md <= 0) {
            statusText = "Measured dimensions and limits must be positive."
            isStatusError = true
            return null
        }
        return MatCalibrationProfile(
            matSize = matSize,
            actualMarkerMm = am,
            actualHSpacingMm = ah,
            actualVSpacingMm = av,
            maxResidualMm = mr,
            maxAnisotropy = ma / 100.0,
            maxScaleDisagreement = md / 100.0,
        )
    }

    val pickImage = rememberGalleryImagePicker { uri ->
        if (uri == null) return@rememberGalleryImagePicker
        scope.launch {
            try {
                val bmp = withContext(Dispatchers.Default) {
                    decodeDownsampledBitmap(context, uri, MAX_IMAGE_DIM)
                }
                baseBitmap = bmp
                rectifiedBitmap = null
                result = null
                statusText = "Image loaded (${bmp.width}\u00D7${bmp.height}). " +
                    "Ready to calibrate."
                isStatusError = false
            } catch (t: Throwable) {
                statusText = "Could not load image: ${t.message ?: t.javaClass.simpleName}"
                isStatusError = true
            }
        }
    }

    fun calibrate() {
        if (!OpenCvRuntime.isLoaded) {
            statusText = "OpenCV native library is not loaded. Please restart the app."
            isStatusError = true
            return
        }
        val bmp = baseBitmap
        if (bmp == null) {
            statusText = "Pick a mat photo first."
            isStatusError = true
            return
        }
        val profile = buildProfileOrNull() ?: return
        if (isRunning) return
        isRunning = true
        rectifiedBitmap = null
        result = null
        statusText = "Detecting markers\u2026"
        isStatusError = false

        scope.launch {
            try {
                val run = withContext(Dispatchers.Default) {
                    ArUcoCalibrator().calibrate(bmp, profile)
                }
                result = run.output
                rectifiedBitmap = run.rectifiedBitmap
                statusText = run.output.message
                isStatusError = run.output.status != CalibrationStatus.OK
            } catch (t: Throwable) {
                statusText = "Calibration failed: ${t.message ?: t.javaClass.simpleName}"
                isStatusError = true
            } finally {
                isRunning = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = OnSurface)
            }
            Column {
                Text("Mat Calibration", style = MaterialTheme.typography.headlineMedium, color = OnSurface)
                Text(
                    "ArUco DICT_4X4_50 \u00B7 markers 0\u20133",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Profile card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Calibration profile", style = MaterialTheme.typography.titleMedium, color = OnSurface)
                Spacer(Modifier.height(8.dp))

                Text("Mat size", style = MaterialTheme.typography.labelLarge, color = OnSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MatSize.entries.forEach { size ->
                        FilterChip(
                            selected = matSize == size,
                            onClick = { onMatSizeChanged(size) },
                            label = { Text(size.name) },
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Designed (read-only) values for the selected mat.
                Text(
                    "Designed: marker ${matSize.designed.markerMm.fmt()} mm \u00B7 " +
                        "H ${matSize.designed.hSpacingMm.fmt()} mm \u00B7 " +
                        "V ${matSize.designed.vSpacingMm.fmt()} mm",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant,
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    "Actual printed measurements (mm) \u2014 measure with a ruler",
                    style = MaterialTheme.typography.labelLarge,
                    color = OnSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("Marker", actualMarker, { actualMarker = it }, Modifier.weight(1f))
                    NumberField("H spacing", actualH, { actualH = it }, Modifier.weight(1f))
                    NumberField("V spacing", actualV, { actualV = it }, Modifier.weight(1f))
                }

                Spacer(Modifier.height(12.dp))
                Text("Quality limits", style = MaterialTheme.typography.labelLarge, color = OnSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("Max residual (mm)", maxResidual, { maxResidual = it }, Modifier.weight(1f))
                    NumberField("Max anisotropy (%)", maxAnisotropy, { maxAnisotropy = it }, Modifier.weight(1f))
                    NumberField("Max scale diff (%)", maxDisagreement, { maxDisagreement = it }, Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = pickImage,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Default.PhotoLibrary, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Pick Image", style = MaterialTheme.typography.labelLarge)
            }
            Button(
                onClick = ::calibrate,
                enabled = baseBitmap != null && !isRunning,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = Teal500, contentColor = Navy800),
            ) {
                Text("Calibrate", style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(Modifier.height(12.dp))

        // Status line
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isRunning) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Teal400, strokeWidth = 3.dp)
                Spacer(Modifier.width(10.dp))
            } else {
                val icon = when (result?.status) {
                    CalibrationStatus.OK -> Icons.Default.CheckCircle
                    null -> null
                    else -> Icons.Default.ErrorOutline
                }
                icon?.let {
                    Icon(
                        it, null,
                        tint = if (result?.status == CalibrationStatus.OK) StatusCompliant else StatusBelow,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                }
            }
            Text(
                statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    isRunning -> Teal300
                    isStatusError -> StatusBelow
                    else -> OnSurface
                },
            )
        }

        // Result detail card
        result?.let { out ->
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            when (out.status) {
                                CalibrationStatus.OK -> Icons.Default.CheckCircle
                                else -> if (out.status == CalibrationStatus.SCALE_INCONSISTENT)
                                    Icons.Default.Warning else Icons.Default.ErrorOutline
                            },
                            null,
                            tint = when (out.status) {
                                CalibrationStatus.OK -> StatusCompliant
                                CalibrationStatus.SCALE_INCONSISTENT -> StatusBorderline
                                else -> StatusBelow
                            },
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Marker detection: ${out.detectedIds.size}/4" +
                                (if (out.missingIds.isNotEmpty())
                                    " \u00B7 missing ${out.missingIds.joinToString(", ")}" else ""),
                            style = MaterialTheme.typography.titleSmall,
                            color = OnSurface,
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    DetailRow("Profile ID", out.calibrationId)
                    DetailRow("Mat", out.matSize.name)
                    DetailRow("Scale X", "\u00D7${"%.4f".format(out.scaleX)}")
                    DetailRow("Scale Y", "\u00D7${"%.4f".format(out.scaleY)}")

                    Spacer(Modifier.height(8.dp))
                    if (out.residualMm.isFinite()) {
                        Text(
                            "Reprojection residual: ${"%.2f".format(out.residualMm)} mm",
                            style = MaterialTheme.typography.titleSmall,
                            color = MeasurementValue,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            RESIDUAL_DIAGNOSTIC_LABEL,
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Rectified preview
        val rect = rectifiedBitmap
        if (rect != null) {
            Spacer(Modifier.height(12.dp))
            Text("Rectified preview", style = MaterialTheme.typography.labelLarge, color = OnSurfaceVariant)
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

        Spacer(Modifier.height(24.dp))

        // Limitations note
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = StatusBorderline.copy(alpha = 0.15f)),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(
                "The mat calibrates the table plane. A fish's raised body can introduce " +
                    "parallax and bias the measured length, especially when the fish is away " +
                    "from the photo centre. This must be assessed using tape-measure comparisons.",
                style = MaterialTheme.typography.bodySmall,
                color = OnSurfaceVariant,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant, modifier = Modifier.width(120.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = OnSurface)
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

private fun Double.fmt(): String = if (this == kotlin.math.floor(this) && !isInfinite())
    this.toInt().toString() else this.toString()

private fun Double.toTextBox(): String =
    if (this == kotlin.math.floor(this)) this.toInt().toString() else this.toString()

/**
 * Decode the image at [uri], downsampling the longest side to at most [maxDim]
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
                (height * scale).roundToInt(),
            )
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}