package com.example.catchcheck.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.catchcheck.species.DemoRuleset
import com.example.catchcheck.species.ScreeningVerdict
import com.example.catchcheck.ui.LocaleManager
import com.example.catchcheck.ui.theme.*
import androidx.compose.material.icons.filled.VerifiedUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BatchEvidenceScreen(
    onNavigateBack: () -> Unit,
    onNavigateToEvidence: (() -> Unit)? = null
) {
    val records by BatchManager.records.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = OnSurface
                )
            }
            Text(
                text = stringResource(R.string.batch_and_evidence),
                style = MaterialTheme.typography.headlineMedium,
                color = OnSurface
            )
        }

        // Ruleset status warning
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            colors = CardDefaults.cardColors(
                containerColor = StatusBorderline.copy(alpha = 0.12f)
            ),
            shape = MaterialTheme.shapes.small
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = StatusBorderline,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = DemoRuleset.DEMO_LABEL,
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusBorderline,
                )
            }
        }

        // Batch summary cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryChip(
                label = stringResource(R.string.total_label),
                count = records.size,
                color = OnSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            SummaryChip(
                label = stringResource(R.string.above_label),
                count = records.count { it.verdict == ScreeningVerdict.ABOVE },
                color = StatusCompliant,
                modifier = Modifier.weight(1f)
            )
            SummaryChip(
                label = stringResource(R.string.below_label),
                count = records.count { it.verdict == ScreeningVerdict.BELOW },
                color = StatusBelow,
                modifier = Modifier.weight(1f)
            )
            SummaryChip(
                label = stringResource(R.string.review_label),
                count = records.count { it.verdict == ScreeningVerdict.REVIEW },
                color = StatusBorderline,
                modifier = Modifier.weight(1f)
            )
        }

        // Batch list
        if (records.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Inbox,
                        contentDescription = null,
                        tint = OnSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.no_fish_in_batch),
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.measure_classify_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                item {
                    Text(
                        text = stringResource(R.string.batch_observations),
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                itemsIndexed(records) { index, record ->
                    BatchFishRow(record = record, index = index)
                }
            }
        }

        // Clear batch button
        if (records.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SurfaceDark,
                tonalElevation = 4.dp
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Generate evidence button
                    if (onNavigateToEvidence != null) {
                        Button(
                            onClick = onNavigateToEvidence,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Teal500,
                                contentColor = Navy800
                            ),
                        ) {
                            Icon(Icons.Default.VerifiedUser, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.generate_signed_evidence), style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    // Export evidence pack button
                    OutlinedButton(
                        onClick = ::shareEvidencePack,
                        enabled = !isExporting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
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
                            color = if (exportStatus.startsWith(stringResource(R.string.export_failed_prefix))) StatusBelow else StatusCompliant,
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { BatchManager.clear() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.clear_batch), style = MaterialTheme.typography.labelLarge)
                    }

                    Spacer(Modifier.height(12.dp))

                    // Ruleset reference
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = StatusBorderline.copy(alpha = 0.08f)
                        ),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = StatusBorderline,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = DemoRuleset.DEMO_LABEL,
                                style = MaterialTheme.typography.labelMedium,
                                color = OnSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryChip(
    label: String,
    count: Int,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = OnSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun BatchFishRow(record: BatchRecord, index: Int) {
    val verdictColor = when (record.verdict) {
        ScreeningVerdict.ABOVE -> StatusCompliant
        ScreeningVerdict.BELOW -> StatusBelow
        ScreeningVerdict.REVIEW -> StatusBorderline
    }
    val icon = when (record.verdict) {
        ScreeningVerdict.ABOVE -> "⬆"
        ScreeningVerdict.BELOW -> "⬇"
        ScreeningVerdict.REVIEW -> "⚠"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Status indicator
            Surface(
                modifier = Modifier.size(10.dp),
                shape = MaterialTheme.shapes.extraSmall,
                color = verdictColor
            ) {}
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.species.localName(LocaleManager.currentCode()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnSurface
                )
                Row {
                    Text(
                        text = "#${index + 1} · ${"%.1f".format(record.lengthCm)} cm",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceVariant
                    )
                    if (record.species.scientificNameStatus == "unverified") {
                        Text(
                            text = stringResource(R.string.sci_name_unverified),
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusBorderline,
                        )
                    }
                }
                Text(
                    text = record.convention.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceVariant.copy(alpha = 0.7f),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$icon ${record.verdict.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = verdictColor,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "MLS ${record.species.demoThresholdCm} cm",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceVariant.copy(alpha = 0.7f),
                )
            }
        }
    }
}
