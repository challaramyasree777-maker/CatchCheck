package com.example.catchcheck.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.catchcheck.ui.theme.*

data class BatchFish(
    val id: Int,
    val species: String,
    val length: String,
    val status: ScreeningStatus
)

enum class ScreeningStatus(val label: String) {
    COMPLIANT("Compliant"),
    BELOW_SIZE("Below MLS"),
    BORDERLINE("Borderline"),
    UNMEASURED("Unmeasured")
}

private val demoBatch = listOf(
    BatchFish(1, "Indian Mackerel", "16.2 cm", ScreeningStatus.COMPLIANT),
    BatchFish(2, "Sardine (Oil)", "9.3 cm", ScreeningStatus.BELOW_SIZE),
    BatchFish(3, "Seer Fish", "29.8 cm", ScreeningStatus.BORDERLINE),
    BatchFish(4, "Indian Mackerel", "15.1 cm", ScreeningStatus.COMPLIANT),
    BatchFish(5, "Sardine (Oil)", "11.0 cm", ScreeningStatus.COMPLIANT),
    BatchFish(6, "Pearl Spot", "12.5 cm", ScreeningStatus.BORDERLINE),
)

@Composable
fun BatchEvidenceScreen(
    onNavigateBack: () -> Unit
) {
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
                text = "Batch & Evidence",
                style = MaterialTheme.typography.headlineMedium,
                color = OnSurface
            )
        }

        // Batch summary cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryChip(
                label = "Total",
                count = demoBatch.size,
                color = OnSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            SummaryChip(
                label = "Compliant",
                count = demoBatch.count { it.status == ScreeningStatus.COMPLIANT },
                color = StatusCompliant,
                modifier = Modifier.weight(1f)
            )
            SummaryChip(
                label = "Below",
                count = demoBatch.count { it.status == ScreeningStatus.BELOW_SIZE },
                color = StatusBelow,
                modifier = Modifier.weight(1f)
            )
            SummaryChip(
                label = "Border",
                count = demoBatch.count { it.status == ScreeningStatus.BORDERLINE },
                color = StatusBorderline,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Batch list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            item {
                Text(
                    text = "BATCH OBSERVATIONS",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            items(demoBatch) { fish ->
                BatchFishRow(fish = fish)
            }
        }

        // Evidence signing section
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SurfaceDark,
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "EVIDENCE",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { /* TODO: sign evidence */ },
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Teal500,
                            contentColor = Navy800
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sign",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = { /* TODO: export QR */ },
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCode,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Export QR",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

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
                            text = "Demo Ruleset v0.1 · P-256 ECDSA · Offline-capable",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnSurfaceVariant
                        )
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
private fun BatchFishRow(fish: BatchFish) {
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
            val statusColor = when (fish.status) {
                ScreeningStatus.COMPLIANT -> StatusCompliant
                ScreeningStatus.BELOW_SIZE -> StatusBelow
                ScreeningStatus.BORDERLINE -> StatusBorderline
                ScreeningStatus.UNMEASURED -> OnSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .padding(0.dp)
            ) {
                Surface(
                    modifier = Modifier.size(10.dp),
                    shape = MaterialTheme.shapes.extraSmall,
                    color = statusColor
                ) {}
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = fish.species,
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnSurface
                )
                Text(
                    text = "#${fish.id} · ${fish.length}",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnSurfaceVariant
                )
            }
            Text(
                text = fish.status.label,
                style = MaterialTheme.typography.labelMedium,
                color = statusColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}