package com.example.catchcheck.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.catchcheck.batch.BatchManager
import com.example.catchcheck.species.DemoRuleset
import com.example.catchcheck.species.ScreeningVerdict
import com.example.catchcheck.ui.LocaleManager
import com.example.catchcheck.ui.theme.*

@Composable
fun MeasurementResultsScreen(
    onNavigateBack: () -> Unit
) {
    val records by BatchManager.records.collectAsState()
    val lastRecord = records.lastOrNull()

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
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = OnSurface
                )
            }
            Text(
                text = "Results",
                style = MaterialTheme.typography.headlineMedium,
                color = OnSurface
            )
        }

        // DEMO label
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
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
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = StatusBorderline,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = DemoRuleset.DEMO_LABEL,
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusBorderline,
                )
            }
        }

        if (lastRecord != null) {
            // Last measurement card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = lastRecord.species.localName(LocaleManager.currentCode()),
                        style = MaterialTheme.typography.titleMedium,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = lastRecord.scientificName +
                            (if (lastRecord.species.scientificNameStatus == "unverified") " (unverified)" else ""),
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceVariant.copy(alpha = 0.7f)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Measurement value
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = Teal500.copy(alpha = 0.08f),
                                shape = MaterialTheme.shapes.medium
                            )
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "%.1f".format(lastRecord.lengthCm),
                                fontSize = 56.sp,
                                fontWeight = FontWeight.Bold,
                                color = MeasurementValue,
                                letterSpacing = 2.sp
                            )
                            Text(
                                text = "centimetres",
                                style = MaterialTheme.typography.labelMedium,
                                color = MeasurementLabel
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Measurement convention
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Straighten,
                            contentDescription = null,
                            tint = Teal400,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = lastRecord.convention.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = Teal400
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // MLS comparison card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "MLS COMPARISON",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        MlsStatItem(
                            label = "MLS",
                            value = "${lastRecord.species.demoThresholdCm} cm",
                            color = OnSurfaceVariant
                        )
                        MlsStatItem(
                            label = "Measured",
                            value = "%.1f cm".format(lastRecord.lengthCm),
                            color = MeasurementValue
                        )
                        val vColor = when (lastRecord.verdict) {
                            ScreeningVerdict.ABOVE -> StatusCompliant
                            ScreeningVerdict.BELOW -> StatusBelow
                            ScreeningVerdict.REVIEW -> StatusBorderline
                        }
                        MlsStatItem(
                            label = "Status",
                            value = "${lastRecord.verdict.iconLabel} ${lastRecord.verdict.label.uppercase()}",
                            color = vColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Uncertainty / margin info
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = StatusBorderline,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Uncertainty Band",
                            style = MaterialTheme.typography.labelLarge,
                            color = OnSurface
                        )
                        Text(
                            text = "± ${lastRecord.marginCm} cm — ${lastRecord.species.sourceStatus}",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Source reference card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = OnSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Source Reference",
                            style = MaterialTheme.typography.labelLarge,
                            color = OnSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = lastRecord.species.sourceStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Measurement ID
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(Modifier.padding(16.dp)) {
                    DetailRow("Measurement ID", lastRecord.measurementId)
                    DetailRow("Calibration ID", lastRecord.calibrationId)
                    DetailRow("Ruleset", "v${lastRecord.rulesetVersion}")
                    DetailRow("Batch size", "${records.size} fish")
                }
            }
        } else {
            // No measurements yet
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Inbox,
                        contentDescription = null,
                        tint = OnSurfaceVariant,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "No measurements yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = OnSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Go to Manual Measure to measure and classify a fish.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = OnSurfaceVariant,
            modifier = Modifier.width(120.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = OnSurface,
        )
    }
}

@Composable
private fun MlsStatItem(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color,
            textAlign = TextAlign.Center
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = OnSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
