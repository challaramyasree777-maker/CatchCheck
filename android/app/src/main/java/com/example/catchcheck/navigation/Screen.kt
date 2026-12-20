package com.example.catchcheck.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.ui.graphics.vector.ImageVector

enum class Screen(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    Home(
        route = "home",
        title = "Home",
        icon = Icons.Default.Home
    ),
    Capture(
        route = "capture",
        title = "Capture",
        icon = Icons.Default.CameraAlt
    ),
    AISelection(
        route = "ai_selection",
        title = "Species",
        icon = Icons.Default.Science
    ),
    MeasurementResults(
        route = "measurement_results",
        title = "Results",
        icon = Icons.Default.Analytics
    ),
    BatchEvidence(
        route = "batch_evidence",
        title = "Batch",
        icon = Icons.Default.Inventory2
    ),
    Evidence(
        route = "evidence",
        title = "Evidence",
        icon = Icons.Default.VerifiedUser
    ),
    Verify(
        route = "verify",
        title = "Verify",
        icon = Icons.Default.QrCodeScanner
    )
}