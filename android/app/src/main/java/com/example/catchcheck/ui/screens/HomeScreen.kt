package com.example.catchcheck.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.catchcheck.R
import com.example.catchcheck.species.DemoRuleset
import com.example.catchcheck.species.RulesetLoader
import com.example.catchcheck.ui.LocaleManager
import com.example.catchcheck.ui.theme.*

@Composable
fun HomeScreen(
    onNavigateToCapture: () -> Unit,
    onNavigateToAISelection: () -> Unit,
    onNavigateToMeasurementResults: () -> Unit,
    onNavigateToBatchEvidence: () -> Unit,
    onNavigateToAISmokeTest: () -> Unit,
    onNavigateToCalibration: () -> Unit,
    onNavigateToMeasurement: () -> Unit,
    onNavigateToAIMeasurement: () -> Unit,
    onNavigateToEvidence: () -> Unit,
    onNavigateToVerify: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as Activity
    val currentLang = LocaleManager.currentCode()
    val ruleset = remember { RulesetLoader.load(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Language switcher
        LanguageSwitcher(currentLang) { newLang ->
            LocaleManager.setLanguage(newLang)
            activity.recreate()
        }

        Spacer(modifier = Modifier.height(8.dp))

        // App title
        Text(
            text = "CatchCheck",
            style = MaterialTheme.typography.headlineLarge,
            color = Teal400,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
        )

        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = OnSurfaceVariant,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        // Demo Ruleset Warning
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = StatusBorderline.copy(alpha = 0.15f)
            ),
            shape = MaterialTheme.shapes.medium
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = StatusBorderline,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = DemoRuleset.DEMO_LABEL,
                        style = MaterialTheme.typography.labelLarge,
                        color = StatusBorderline
                    )
                    Text(
                        text = "${ruleset.species.size} species · ${ruleset.version} · ±${ruleset.defaultMarginCm} cm margin.\n${ruleset.status}",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // New Inspection button — large and prominent
        Button(
            onClick = onNavigateToCapture,
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = Teal500,
                contentColor = Navy800
            )
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.new_inspection),
                style = MaterialTheme.typography.titleMedium
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Quick actions row
        Text(
            text = stringResource(R.string.quick_actions_header),
            style = MaterialTheme.typography.labelMedium,
            color = OnSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionCard(
                title = stringResource(R.string.qa_species_title),
                subtitle = stringResource(R.string.qa_species_subtitle),
                icon = Icons.Default.Science,
                onClick = onNavigateToAISelection,
                modifier = Modifier.weight(1f)
            )
            QuickActionCard(
                title = stringResource(R.string.qa_results_title),
                subtitle = stringResource(R.string.qa_results_subtitle),
                icon = Icons.Default.Analytics,
                onClick = onNavigateToMeasurementResults,
                modifier = Modifier.weight(1f)
            )
            QuickActionCard(
                title = stringResource(R.string.qa_batch_title),
                subtitle = stringResource(R.string.qa_batch_subtitle),
                icon = Icons.Default.Inventory2,
                onClick = onNavigateToBatchEvidence,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // TEMPORARY: AI smoke-test entry point (MediaPipe MagicTouch). Remove later.
        OutlinedButton(
            onClick = onNavigateToAISmokeTest,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.ai_smoke_test),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Mat calibration entry point
        OutlinedButton(
            onClick = onNavigateToCalibration,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Default.Straighten,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.mat_calibration),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Manual fish measurement entry point
        OutlinedButton(
            onClick = onNavigateToMeasurement,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Default.Straighten,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.manual_measure),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // AI-assisted measurement entry point
        OutlinedButton(
            onClick = onNavigateToAIMeasurement,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.ai_assisted_measure),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Evidence & QR entry point
        OutlinedButton(
            onClick = onNavigateToEvidence,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.evidence_qr),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Verify entry point
        OutlinedButton(
            onClick = onNavigateToVerify,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Default.QrCodeScanner,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.verify_evidence),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Recent Batches section
        Text(
            text = stringResource(R.string.recent_batches_header),
            style = MaterialTheme.typography.labelMedium,
            color = OnSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
            shape = MaterialTheme.shapes.medium
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Icon(
                    imageVector = Icons.Default.Inbox,
                    contentDescription = null,
                    tint = OnSurfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .align(Alignment.CenterHorizontally)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.no_recent_batches),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Text(
                    text = stringResource(R.string.start_new_inspection),
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Offline status
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = StatusCompliant.copy(alpha = 0.12f)
            ),
            shape = MaterialTheme.shapes.medium
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = null,
                    tint = StatusCompliant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(R.string.offline_mode),
                        style = MaterialTheme.typography.labelLarge,
                        color = StatusCompliant
                    )
                    Text(
                        text = stringResource(R.string.all_features_offline),
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant
                    )
                }
            }
        }
    }
}

/** In-app language switcher — three buttons (English / Malayalam / Hindi). */
@Composable
private fun LanguageSwitcher(current: String, onChanged: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LanguageButton("EN", "en", current == "en", onChanged, Modifier.weight(1f))
        LanguageButton("മ", "ml", current == "ml", onChanged, Modifier.weight(1f))
        LanguageButton("हि", "hi", current == "hi", onChanged, Modifier.weight(1f))
    }
}

@Composable
private fun LanguageButton(
    label: String,
    code: String,
    selected: Boolean,
    onChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val container = if (selected) Teal500 else SurfaceContainer
    val content = if (selected) Navy800 else OnSurfaceVariant
    OutlinedButton(
        onClick = { onChanged(code) },
        modifier = modifier.height(40.dp),
        shape = MaterialTheme.shapes.small,
        border = if (selected) null else ButtonDefaults.outlinedButtonBorder,
        colors = ButtonDefaults.outlinedButtonColors(containerColor = container, contentColor = content)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Teal400,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = OnSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = OnSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}