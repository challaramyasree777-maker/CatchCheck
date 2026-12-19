package com.example.catchcheck.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.catchcheck.ui.theme.*

data class FishSpecies(
    val id: String,
    val commonName: String,
    val scientificName: String,
    val mlsCm: Double,
    val convention: String
)

private val demoSpecies = listOf(
    FishSpecies("s01", "Indian Mackerel", "Rastrelliger kanagurta", 14.0, "Fork Length"),
    FishSpecies("s02", "Sardine (Oil)", "Sardinella longiceps", 10.0, "Total Length"),
    FishSpecies("s03", "Seer Fish", "Scomberomorus commerson", 30.0, "Fork Length"),
    FishSpecies("s04", "Pearl Spot", "Etroplus suratensis", 12.0, "Total Length"),
    FishSpecies("s05", "Threadfin Bream", "Nemipterus japonicus", 12.0, "Fork Length"),
    FishSpecies("s06", "Grey Mullet", "Mugil cephalus", 20.0, "Total Length"),
    FishSpecies("s07", "Barramundi", "Lates calcarifer", 25.0, "Total Length"),
    FishSpecies("s08", "Trevally", "Caranx ignobilis", 22.0, "Fork Length"),
)

@Composable
fun AISelectionScreen(
    onNavigateBack: () -> Unit
) {
    var selectedSpeciesId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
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
                text = "Species Selection",
                style = MaterialTheme.typography.headlineMedium,
                color = OnSurface
            )
        }

        // TEST_ONLY warning
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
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
                    text = "TEST_ONLY — MLS values are demo placeholders",
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusBorderline
                )
            }
        }

        // Species list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(demoSpecies) { species ->
                SpeciesCard(
                    species = species,
                    isSelected = selectedSpeciesId == species.id,
                    onClick = { selectedSpeciesId = species.id }
                )
            }
        }

        // Confirm button
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SurfaceDark,
            tonalElevation = 4.dp
        ) {
            Button(
                onClick = { /* TODO: proceed with selected species */ },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .height(60.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Teal500,
                    contentColor = Navy800
                ),
                enabled = selectedSpeciesId != null
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (selectedSpeciesId != null) "Confirm Species" else "Select a Species",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun SpeciesCard(
    species: FishSpecies,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Teal500.copy(alpha = 0.15f) else SurfaceContainer
        ),
        shape = MaterialTheme.shapes.medium,
        border = if (isSelected) {
            CardDefaults.outlinedCardBorder().copy(
                // Using a border approximation
            )
        } else null
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.Circle,
                contentDescription = null,
                tint = if (isSelected) Teal400 else OnSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = species.commonName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelected) Teal300 else OnSurface
                )
                Text(
                    text = species.scientificName,
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant
                )
                Text(
                    text = "${species.convention} · MLS: ${species.mlsCm} cm",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnSurfaceVariant.copy(alpha = 0.8f)
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = Teal400,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}