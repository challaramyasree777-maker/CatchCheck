package com.example.catchcheck.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.catchcheck.batch.BatchManager
import com.example.catchcheck.batch.BatchRecord
import com.example.catchcheck.evidence.EvidenceExporter
import com.example.catchcheck.evidence.EvidenceRecord
import com.example.catchcheck.evidence.EvidenceSigner
import com.example.catchcheck.evidence.QrCodeGenerator
import com.example.catchcheck.evidence.SignedQrPayload
import com.example.catchcheck.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Base64

@Composable
fun EvidenceScreen(
    onNavigateBack: () -> Unit,
    onNavigateToVerify: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by BatchManager.records.collectAsState()

    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var signedPayload by remember { mutableStateOf<SignedQrPayload?>(null) }
    var statusText by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var keyStatus by remember { mutableStateOf<String?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf("") }

    fun shareEvidencePack() {
        if (records.isEmpty() || isExporting) return
        isExporting = true
        exportStatus = ""
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    EvidenceExporter.export(context, records)
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    result.zipFile,
                )
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, "Share evidence pack"))
                exportStatus = "Exported ${result.recordCount} fish, ${result.fileCount} files."
            } catch (e: Exception) {
                exportStatus = "Export failed: ${e.message}"
                Toast.makeText(context, exportStatus, Toast.LENGTH_LONG).show()
            } finally {
                isExporting = false
            }
        }
    }

    // Ensure signing key exists on first composition
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val available = EvidenceSigner.isKeyAvailable() || EvidenceSigner.ensureKeyExists()
            keyStatus = if (available) "Signing key ready" else "Signing key unavailable"
        }
    }

    fun generateEvidence() {
        if (records.isEmpty()) return
        isGenerating = true
        statusText = ""

        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    // Ensure key exists
                    if (!EvidenceSigner.isKeyAvailable() && !EvidenceSigner.ensureKeyExists()) {
                        throw IllegalStateException("Could not create or access signing key in Android Keystore.")
                    }

                    // Build record from the first batch entry (the evidence bundles a single fish)
                    val record = buildEvidenceRecord(records)
                    val canonicalJson = record.toCanonicalJson()

                    // Sign
                    val sigBytes = EvidenceSigner.sign(canonicalJson)
                        ?: throw IllegalStateException("Signing failed — key may be unavailable.")
                    val signatureB64 = Base64.getEncoder().encodeToString(sigBytes)

                    // Export public key
                    val pubKeyBytes = EvidenceSigner.getPublicKeyEncoded()
                        ?: throw IllegalStateException("Could not export public key.")
                    val publicKeyB64 = Base64.getEncoder().encodeToString(pubKeyBytes)

                    // Pack
                    val packed = SignedQrPayload.pack(record, signatureB64, publicKeyB64)

                    // Generate QR
                    val qr = QrCodeGenerator.generate(packed)
                        ?: throw IllegalStateException("QR code generation failed — payload may be too large.")

                    signedPayload = SignedQrPayload(record, signatureB64, publicKeyB64)
                    qrBitmap = qr
                }
                statusText = "Evidence signed successfully."
            } catch (e: Exception) {
                statusText = "Error: ${e.message}"
                Toast.makeText(context, statusText, Toast.LENGTH_LONG).show()
            } finally {
                isGenerating = false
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
            Text("Evidence & QR", style = MaterialTheme.typography.headlineMedium, color = OnSurface)
        }

        // Key status
        keyStatus?.let { ks ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.small
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.VpnKey, null,
                        tint = if (ks.contains("ready")) StatusCompliant else StatusBelow,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(ks, style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Batch summary
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
            shape = MaterialTheme.shapes.medium
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Batch Summary", style = MaterialTheme.typography.titleSmall, color = OnSurface)
                Spacer(Modifier.height(8.dp))
                if (records.isEmpty()) {
                    Text(
                        "No fish in batch. Measure and classify first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceVariant,
                    )
                } else {
                    records.forEachIndexed { idx, rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "#${idx + 1} ${rec.commonName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${"%.1f".format(rec.lengthCm)} cm · ${rec.verdict.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = OnSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Generate button
        Button(
            onClick = ::generateEvidence,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(containerColor = Teal500, contentColor = Navy800),
            enabled = records.isNotEmpty() && !isGenerating,
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Navy800,
                    strokeWidth = 3.dp
                )
                Spacer(Modifier.width(10.dp))
                Text("Signing\u2026", style = MaterialTheme.typography.labelLarge)
            } else {
                Icon(Icons.Default.VerifiedUser, null, Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Generate Signed Evidence", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Status
        if (statusText.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (statusText.startsWith("Error")) StatusBelow else StatusCompliant,
            )
        }

        // QR display
        qrBitmap?.let { qr ->
            Spacer(Modifier.height(20.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.large,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Signed Evidence QR",
                        style = MaterialTheme.typography.titleSmall,
                        color = OnSurface,
                    )
                    Spacer(Modifier.height(12.dp))
                    Image(
                        bitmap = qr.asImageBitmap(),
                        contentDescription = "QR Code with signed evidence",
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .aspectRatio(1f),
                    )
                }
            }
        }

        // Record details
        signedPayload?.let { payload ->
            Spacer(Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Record Details", style = MaterialTheme.typography.titleSmall, color = OnSurface)
                    Spacer(Modifier.height(8.dp))
                    DetailRow("Record ID", payload.record.recordId)
                    DetailRow("Species", payload.record.species)
                    DetailRow("Length", "${"%.1f".format(payload.record.lengthCm)} cm")
                    DetailRow("Convention", payload.record.convention)
                    DetailRow("Calibration", payload.record.calibrationProfileId)
                    DetailRow("Ruleset", "${payload.record.rulesetId} · ${payload.record.rulesetStatus}")
                    DetailRow("Image Hash", payload.record.imageHash.ifEmpty { "(no image)" })
                    DetailRow("Key ID", payload.record.keyId)
                }
            }

            // Disclaimer
            Spacer(Modifier.height(12.dp))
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

        // Export evidence pack button
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = ::shareEvidencePack,
            enabled = records.isNotEmpty() && !isExporting,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            if (isExporting) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Archive, null, Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                if (isExporting) "Exporting…" else "Export evidence pack",
                style = MaterialTheme.typography.labelLarge,
            )
        }

        if (exportStatus.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                exportStatus,
                style = MaterialTheme.typography.labelSmall,
                color = if (exportStatus.startsWith("Export failed")) StatusBelow else StatusCompliant,
            )
        }

        // Navigate to Verify screen
        if (onNavigateToVerify != null) {
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onNavigateToVerify,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Default.QrCodeScanner, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Verifier", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = OnSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = OnSurface,
            modifier = Modifier.weight(0.6f),
            textAlign = TextAlign.End,
        )
    }
}

// ---- Builder ----------------------------------------------------------------

/**
 * Build a single [EvidenceRecord] from the batch records.
 *
 * When the batch has multiple fish, each one gets its own evidence record.
 * This function builds a record for the first (or only) fish.
 *
 * Image hash is empty — the capture pipeline does not yet retain the
 * raw camera JPEG after calibration. Set it once image retention is added.
 */
private fun buildEvidenceRecord(records: List<BatchRecord>): EvidenceRecord {
    val first = records.first()
    return EvidenceRecord(
        timestamp = first.classifiedAt,
        batchId = "BATCH-${first.classifiedAt}",
        species = first.commonName,
        lengthCm = first.lengthCm,
        convention = first.convention.id,
        calibrationProfileId = first.calibrationId,
        rulesetId = first.rulesetVersion,
        rulesetStatus = first.species.rulesetStatus,
        appVersion = "1.0",
        imageHash = "", // no image retention yet
        keyId = EvidenceSigner.keyId(),
    )
}
