package com.example.catchcheck.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.catchcheck.evidence.EvidenceRecord
import com.example.catchcheck.evidence.EvidenceVerifier
import com.example.catchcheck.ui.theme.*
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VerifyScreen(
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var qrText by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<EvidenceVerifier.VerificationResult?>(null) }
    var scanStatus by remember { mutableStateOf("") }
    var isScanning by remember { mutableStateOf(false) }

    fun runVerification(text: String) {
        if (text.isBlank()) return
        isScanning = true
        scanStatus = ""
        result = null

        scope.launch {
            try {
                val vr = withContext(Dispatchers.Default) {
                    EvidenceVerifier.verify(text.trim())
                }
                result = vr
                scanStatus = if (vr.valid) "Verification PASSED" else "Verification FAILED"
            } catch (e: Exception) {
                scanStatus = "Verification error: ${e.message}"
                result = null
            } finally {
                isScanning = false
            }
        }
    }

    // Gallery QR scanner
    val pickImage = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isScanning = true
        scanStatus = "Scanning QR from image\u2026"
        result = null

        scope.launch {
            try {
                val decoded = withContext(Dispatchers.Default) {
                    val bmp = decodeBitmapFromUri(context, uri, 2048)
                    decodeQrFromBitmap(bmp)
                }
                if (decoded != null) {
                    qrText = decoded
                    scanStatus = "QR code found. Verifying\u2026"
                    runVerification(decoded)
                } else {
                    scanStatus = "No QR code found in the selected image."
                    isScanning = false
                }
            } catch (e: Exception) {
                scanStatus = "Scan error: ${e.message}"
                isScanning = false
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.Default.ArrowBack, "Back", tint = OnSurface)
            }
            Text("Verify Evidence", style = MaterialTheme.typography.headlineMedium, color = OnSurface)
        }

        // Input section
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "QR Content",
                    style = MaterialTheme.typography.labelLarge,
                    color = OnSurface,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = qrText,
                    onValueChange = { qrText = it; result = null },
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    textStyle = MaterialTheme.typography.bodySmall,
                    placeholder = {
                        Text(
                            "Paste QR content here, or scan from gallery below\u2026",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Teal500,
                        unfocusedBorderColor = OnSurfaceVariant.copy(alpha = 0.3f),
                    ),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = { runVerification(qrText) },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = Teal500, contentColor = Navy800),
                enabled = qrText.isNotBlank() && !isScanning,
            ) {
                if (isScanning) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Navy800, strokeWidth = 3.dp)
                } else {
                    Icon(Icons.Default.VerifiedUser, null, Modifier.size(20.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text("Verify", style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = { pickImage.launch("image/*") },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = MaterialTheme.shapes.medium,
                enabled = !isScanning,
            ) {
                Icon(Icons.Default.QrCodeScanner, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Scan QR", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Status
        if (scanStatus.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        scanStatus.contains("PASSED") -> StatusCompliant.copy(alpha = 0.15f)
                        scanStatus.contains("FAILED") -> StatusBelow.copy(alpha = 0.15f)
                        else -> SurfaceContainer
                    }
                ),
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        isScanning -> CircularProgressIndicator(Modifier.size(20.dp), color = Teal400, strokeWidth = 3.dp)
                        scanStatus.contains("PASSED") -> Icon(Icons.Default.CheckCircle, null, tint = StatusCompliant, modifier = Modifier.size(24.dp))
                        scanStatus.contains("FAILED") || scanStatus.contains("error") || scanStatus.contains("No QR") -> Icon(Icons.Default.Cancel, null, tint = StatusBelow, modifier = Modifier.size(24.dp))
                        else -> Icon(Icons.Default.Info, null, tint = Teal400, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(scanStatus, style = MaterialTheme.typography.bodyMedium, color = OnSurface)
                }
            }
        }

        // Verification results
        result?.let { vr ->
            Spacer(Modifier.height(16.dp))

            // Checks
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Checks",
                        style = MaterialTheme.typography.titleSmall,
                        color = OnSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    vr.checks.forEach { check ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = if (check.passed) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                contentDescription = null,
                                tint = if (check.passed) StatusCompliant else StatusBelow,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    check.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (check.passed) StatusCompliant else StatusBelow,
                                )
                                if (check.detail.isNotEmpty()) {
                                    Text(
                                        check.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Record details (if unpack succeeded)
            vr.record?.let { record ->
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Decoded Record", style = MaterialTheme.typography.titleSmall, color = OnSurface)
                        Spacer(Modifier.height(8.dp))
                        RecordRow("Record ID", record.recordId)
                        RecordRow("Species", record.species)
                        RecordRow("Length", "${"%.1f".format(record.lengthCm)} cm")
                        RecordRow("Convention", record.convention)
                        RecordRow("Calibration", record.calibrationProfileId)
                        RecordRow("Ruleset", "${record.rulesetId} · ${record.rulesetStatus}")
                        RecordRow("Image Hash", record.imageHash.ifEmpty { "(no image)" })
                        RecordRow("Key ID", record.keyId)
                    }
                }
            }
        }

        // Disclaimer (always visible)
        Spacer(Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = StatusBorderline.copy(alpha = 0.12f)
            ),
            shape = MaterialTheme.shapes.small,
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Default.Info, null,
                    tint = StatusBorderline,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    EvidenceRecord.VERIFICATION_LABEL,
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RecordRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = OnSurface)
    }
}

// ---- ZXing QR decoding from a Bitmap ------------------------------------

/**
 * Decode a QR code from a [Bitmap] using ZXing. Returns the decoded text,
 * or null if no QR code was found or decoding failed.
 */
private fun decodeQrFromBitmap(bitmap: Bitmap): String? {
    // Convert to int array
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

    val source = RGBLuminanceSource(width, height, pixels)
    val binary = BinaryBitmap(HybridBinarizer(source))
    val reader = MultiFormatReader()

    return try {
        val result = reader.decode(binary)
        result.text
    } catch (_: NotFoundException) {
        null
    }
}

/** Decode a bitmap from a content URI, downsampled to [maxDim]. */
private fun decodeBitmapFromUri(context: android.content.Context, uri: Uri, maxDim: Int): Bitmap {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
    }

    val largest = maxOf(options.outWidth, options.outHeight)
    options.inSampleSize = if (largest > maxDim) (largest / maxDim).coerceAtLeast(1) else 1
    options.inJustDecodeBounds = false

    return context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
    } ?: throw IllegalStateException("Cannot decode image from URI")
}
