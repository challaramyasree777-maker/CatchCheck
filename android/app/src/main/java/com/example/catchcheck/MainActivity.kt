package com.example.catchcheck

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.catchcheck.navigation.Screen
import com.example.catchcheck.ui.LocaleManager
import com.example.catchcheck.ui.screens.*
import com.example.catchcheck.ui.theme.CatchCheckTheme

/** Temporary route for the MediaPipe AI smoke-test screen. Not part of the bottom nav. */
private const val AI_SMOKE_TEST_ROUTE = "ai_smoke_test"

/** Route for the mat-calibration screen. Not part of the bottom nav. */
private const val CALIBRATION_ROUTE = "calibration"

/** Route for the manual fish measurement screen. Not part of the bottom nav. */
private const val MEASUREMENT_ROUTE = "measurement"

/** Route for the AI-assisted measurement screen. Not part of the bottom nav. */
private const val AI_MEASUREMENT_ROUTE = "ai_measurement"

/** Route for the evidence signing + QR screen. */
private const val EVIDENCE_ROUTE = "evidence"

/** Route for the offline verification screen. */
private const val VERIFY_ROUTE = "verify"

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        LocaleManager.init(newBase)
        super.attachBaseContext(LocaleManager.applyToContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CatchCheckTheme {
                CatchCheckApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatchCheckApp() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val screensWithoutBottomBar = listOf(
        Screen.Capture.route,
        Screen.AISelection.route,
        Screen.MeasurementResults.route,
        Screen.BatchEvidence.route
    )

    val showBottomBar = currentDestination?.route in listOf(Screen.Home.route)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.background,
                    tonalElevation = 0.dp
                ) {
                    Screen.entries.forEach { screen ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == screen.route
                        } == true

                        NavigationBarItem(
                            icon = {
                                Icon(
                                    imageVector = screen.icon,
                                    contentDescription = screen.title
                                )
                            },
                            label = { Text(screen.title) },
                            selected = selected,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Home.route) {
                HomeScreen(
                    onNavigateToCapture = { navController.navigate(Screen.Capture.route) },
                    onNavigateToAISelection = { navController.navigate(Screen.AISelection.route) },
                    onNavigateToMeasurementResults = { navController.navigate(Screen.MeasurementResults.route) },
                    onNavigateToBatchEvidence = { navController.navigate(Screen.BatchEvidence.route) },
                    onNavigateToAISmokeTest = { navController.navigate(AI_SMOKE_TEST_ROUTE) },
                    onNavigateToCalibration = { navController.navigate(CALIBRATION_ROUTE) },
                    onNavigateToMeasurement = { navController.navigate(MEASUREMENT_ROUTE) },
                    onNavigateToAIMeasurement = { navController.navigate(AI_MEASUREMENT_ROUTE) },
                    onNavigateToEvidence = { navController.navigate(EVIDENCE_ROUTE) },
                    onNavigateToVerify = { navController.navigate(VERIFY_ROUTE) }
                )
            }
            composable(Screen.Capture.route) {
                CaptureScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToMeasurement = { navController.navigate(MEASUREMENT_ROUTE) }
                )
            }
            composable(Screen.AISelection.route) {
                AISelectionScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.MeasurementResults.route) {
                MeasurementResultsScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Screen.BatchEvidence.route) {
                BatchEvidenceScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToEvidence = { navController.navigate(EVIDENCE_ROUTE) }
                )
            }
            composable(AI_SMOKE_TEST_ROUTE) {
                AISmokeTestScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(CALIBRATION_ROUTE) {
                CalibrationScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(MEASUREMENT_ROUTE) {
                MeasurementScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(AI_MEASUREMENT_ROUTE) {
                AIMeasurementScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(EVIDENCE_ROUTE) {
                EvidenceScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToVerify = { navController.navigate(VERIFY_ROUTE) }
                )
            }
            composable(VERIFY_ROUTE) {
                VerifyScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}