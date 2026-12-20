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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.catchcheck.R
import com.example.catchcheck.batch.BatchManager
import com.example.catchcheck.batch.BatchRecord
import com.example.catchcheck.evidence.EvidenceExporter
import com.example.catchcheck.evidence.EvidenceRecord
import com.example.catchcheck.evidence.EvidenceSigner
import com.example.catchcheck.evidence.QrCodeGenerator
import com.example.catchcheck.evidence.SignedQrPayload
import com.example.catchcheck.ui.LocaleManager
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
                exportStatus = context.getString(R.string.export_status_template, result.recordCount, result.fileCount)
            } catch (e: Exception) {
                exportStatus = context.getString(R.string.export_failed_prefix) + e.message
                Toast.makeText(context, exportStatus, Toast.LENGTH_LONG).show()
            } finally {
                isExporting = false
            }
        }
    }

    // Ensure signing key exists on first composition
    val ctx = context
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val available = EvidenceSigner.isKeyAvailable() || EvidenceSigner.ensureKeyExists()
            keyStatus = if (available) ctx.getString(R.string.signing_key_ready) else ctx.getString(R.string.signing_key_unavailable)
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
                statusText = context.getString(R.string.evidence_signed_successfully)
            } catch (e: Exception) {
                statusText = context.getString(R.string.error_prefix) + e.message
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
            Text(stringResource(R.string.evidence_and_qr_title), style = MaterialTheme.typography.headlineMedium, color = OnSurface)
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
                Text(stringResource(R.string.batch_summary), style = MaterialTheme.typography.titleSmall, color = OnSurface)
                Spacer(Modifier.height(8.dp))
                if (records.isEmpty()) {
                    Text(
                        stringResource(R.string.no_fish_in_batch_evidence),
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
                                "#${idx + 1} ${rec.species.localName(LocaleManager.currentCode())}",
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
                Text(stringResource(R.string.signing_ellipsis), style = MaterialTheme.typography.labelLarge)
            } else {
                Icon(Icons.Default.VerifiedUser, null, Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.generate_signed_evidence), style = MaterialTheme.typography.labelLarge)
            }
        }

        // Status
        if (statusText.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (statusText.startsWith(stringResource(R.string.error_prefix))) StatusBelow else StatusCompliant,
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
                        stringResource(R.string.signed_evidence_qr),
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
                    Text(stringResource(R.string.record_details), style = MaterialTheme.typography.titleSmall, color = OnSurface)
                    Spacer(Modifier.height(8.dp))
                    DetailRow(stringResource(R.string.record_id_label), payload.record.recordId)
                    val displayedSpeciesName = records
                        .firstOrNull { it.commonName == payload.record.species }
                        ?.species
                        ?.localName(LocaleManager.currentCode())
                        ?: payload.record.species
                    DetailRow(stringResource(R.string.species_label), displayedSpeciesName)
                    DetailRow(stringResource(R.string.length_label), "${"%.1f".format(payload.record.lengthCm)} cm")
                    DetailRow(stringResource(R.string.convention_label), payload.record.convention)
                    DetailRow(stringResource(R.string.calibration_label), payload.record.calibrationProfileId)
                    DetailRow(stringResource(R.string.ruleset_label), "${payload.record.rulesetId} · ${payload.record.rulesetStatus}")
                    DetailRow(stringResource(R.string.image_hash_label), payload.record.imageHash.ifEmpty { stringResource(R.string.no_image) })
                    DetailRow(stringResource(R.string.key_id_label), payload.record.keyId)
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
                if (isExporting) stringResource(R.string.exporting_label) else stringResource(R.string.export_evidence_pack),
                style = MaterialTheme.typography.labelLarge,
            )
        }

        if (exportStatus.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                exportStatus,
                style = MaterialTheme.typography.labelSmall,
                color = if (exportStatus.startsWith(context.getString(R.string.export_failed_prefix))) StatusBelow else StatusCompliant,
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
                Text(stringResource(R.string.open_verifier), style = MaterialTheme.typography.labelLarge)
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
