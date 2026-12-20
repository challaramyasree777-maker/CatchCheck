package com.example.catchcheck.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.catchcheck.species.DemoRuleset
import com.example.catchcheck.species.RulesetLoader
import com.example.catchcheck.species.SpeciesRule
import com.example.catchcheck.ui.LocaleManager
import com.example.catchcheck.ui.theme.*

@Composable
fun AISelectionScreen(
    onNavigateBack: () -> Unit,
    onSpeciesSelected: ((SpeciesRule) -> Unit)? = null,
) {
    val context = LocalContext.current
    val ruleset = remember { RulesetLoader.load(context) }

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

        // Ruleset status warning
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = StatusBorderline.copy(alpha = 0.12f)
            ),
            shape = MaterialTheme.shapes.small
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                        color = StatusBorderline
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Ruleset v${ruleset.version} · ${ruleset.species.size} species · " +
                        "Margin ±${ruleset.defaultMarginCm} cm ${ruleset.marginLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant,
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
            items(ruleset.species) { species ->
                SpeciesCard(
                    species = species,
                    isSelected = selectedSpeciesId == species.speciesId,
                    onClick = { selectedSpeciesId = species.speciesId }
                )
            }
        }

        // Confirm button
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SurfaceDark,
            tonalElevation = 4.dp
        ) {
            val selected = ruleset.findById(selectedSpeciesId ?: "")
            Button(
                onClick = {
                    selected?.let { onSpeciesSelected?.invoke(it) }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .height(60.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Teal500,
                    contentColor = Navy800
                ),
                enabled = selected != null
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (selected != null) {
                        "Select ${selected.localName(LocaleManager.currentCode())}"
                    } else {
                        "Select a Species"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun SpeciesCard(
    species: SpeciesRule,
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = species.localName(LocaleManager.currentCode()),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) Teal300 else OnSurface
                    )
                    if (species.scientificNameStatus == "unverified") {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "(unverified)",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusBorderline,
                        )
                    }
                }
                Text(
                    text = species.scientificName,
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant
                )
                Text(
                    text = "MLS: ${species.demoThresholdCm} cm · ${species.sourceStatus}",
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
