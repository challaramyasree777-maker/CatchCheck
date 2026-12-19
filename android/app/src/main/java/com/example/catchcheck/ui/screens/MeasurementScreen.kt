package com.example.catchcheck.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.catchcheck.batch.BatchManager
import com.example.catchcheck.batch.BatchRecord
import com.example.catchcheck.calibration.ArUcoCalibrator
import com.example.catchcheck.calibration.CalibrationOutput
import com.example.catchcheck.calibration.CalibrationStatus
import com.example.catchcheck.calibration.MatCalibrationProfile
import com.example.catchcheck.calibration.MatSize
import com.example.catchcheck.calibration.RESIDUAL_DIAGNOSTIC_LABEL
import com.example.catchcheck.measurement.EXPERIMENTAL_MEASUREMENT_LABEL
import com.example.catchcheck.measurement.FishMeasurement
import com.example.catchcheck.measurement.MeasurementConvention
import com.example.catchcheck.measurement.computeLengthMm
import com.example.catchcheck.measurement.createMeasurement
import com.example.catchcheck.measurement.isCalibrationValidForMeasurement
import com.example.catchcheck.measurement.mmToCm
import com.example.catchcheck.species.DemoRuleset
import com.example.catchcheck.species.RulesetLoader
import com.example.catchcheck.species.ScreeningVerdict
import com.example.catchcheck.species.classifyFish
import com.example.catchcheck.ui.components.rememberGalleryImagePicker
import com.example.catchcheck.ui.theme.MeasurementLabel
import com.example.catchcheck.ui.theme.MeasurementValue
import com.example.catchcheck.ui.theme.Navy800
import com.example.catchcheck.ui.theme.OnSurface
import com.example.catchcheck.ui.theme.OnSurfaceVariant
import com.example.catchcheck.ui.theme.StatusBelow
import com.example.catchcheck.ui.theme.StatusBorderline
import com.example.catchcheck.ui.theme.StatusCompliant
import com.example.catchcheck.ui.theme.SurfaceContainer
import com.example.catchcheck.ui.theme.Teal300
import com.example.catchcheck.ui.theme.Teal400
import com.example.catchcheck.ui.theme.Teal500
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val MAX_IMAGE_DIM = 1920

// Endpoint circle size in dp.
private val ENDPOINT_RADIUS = 14.dp
// Proximity threshold for "tapping near existing endpoint" in display pixels.
private const val PROXIMITY_THRESHOLD_DP = 40f

/**
 * Manual fish measurement screen.
 *
 * Flow:
 *  1. Calibrate (pick mat photo → detect markers → solve homography).
 *  2. Once calibrated, tap the rectified image to place nose and tail endpoints.
 *  3. Drag either endpoint to fine-tune. Clear/re-do resets.
 *  4. Length is computed in cm from the calibrated mat coordinates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // ---- Calibration state ----
    var matSize by remember { mutableStateOf(MatSize.A4) }
    var actualMarker by remember { mutableStateOf(matSize.designed.markerMm.toTextBox()) }
    var actualH by remember { mutableStateOf(matSize.designed.hSpacingMm.toTextBox()) }
    var actualV by remember { mutableStateOf(matSize.designed.vSpacingMm.toTextBox()) }
    var maxResidual by remember { mutableStateOf("2.0") }
    var maxAnisotropy by remember { mutableStateOf("1.0") }
    var maxDisagreement by remember { mutableStateOf("2.0") }

    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rectifiedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var calibrationOutput by remember { mutableStateOf<CalibrationOutput?>(null) }
    var calStatusText by remember { mutableStateOf("Pick a mat photo, then calibrate.") }
    var isCalStatusError by remember { mutableStateOf(false) }
    var isRunning by remember { mutableStateOf(false) }

    // ---- Measurement state ----
    var measurement by remember { mutableStateOf<FishMeasurement?>(null) }
    var convention by remember { mutableStateOf(MeasurementConvention.DEFAULT) }
    var nosePx by remember { mutableStateOf<Offset?>(null) }  // in image-pixel coordinates
    var tailPx by remember { mutableStateOf<Offset?>(null) }

    // ---- Species / batch state ----
    var selectedSpeciesId by remember { mutableStateOf<String?>(null) }
    var classificationVerdict by remember { mutableStateOf<ScreeningVerdict?>(null) }
    var addedToBatch by remember { mutableStateOf(false) }
    val ruleset = remember { RulesetLoader.load(context) }

    // ---- Display geometry ----
    var imageDisplaySize by remember { mutableStateOf(IntSize.Zero) }

    val calibrated =
        calibrationOutput != null && isCalibrationValidForMeasurement(calibrationOutput!!)

    // ---- Helpers ----

    fun clearEndpoints() {
        nosePx = null
        tailPx = null
        measurement = null
    }

    fun onMatSizeChanged(next: MatSize) {
        matSize = next
        actualMarker = next.designed.markerMm.toTextBox()
        actualH = next.designed.hSpacingMm.toTextBox()
        actualV = next.designed.vSpacingMm.toTextBox()
        calibrationOutput = null
        rectifiedBitmap = null
        clearEndpoints()
    }

    fun buildProfileOrNull(): MatCalibrationProfile? {
        val am = actualMarker.toDoubleOrNull()
        val ah = actualH.toDoubleOrNull()
        val av = actualV.toDoubleOrNull()
        val mr = maxResidual.toDoubleOrNull()
        val ma = maxAnisotropy.toDoubleOrNull()
        val md = maxDisagreement.toDoubleOrNull()
        if (am == null || ah == null || av == null || mr == null || ma == null || md == null) {
            calStatusText = "Enter valid numbers for all measured dimensions and limits."
            isCalStatusError = true
            return null
        }
        if (am <= 0 || ah <= 0 || av <= 0 || mr <= 0 || ma <= 0 || md <= 0) {
            calStatusText = "Measured dimensions and limits must be positive."
            isCalStatusError = true
            return null
        }
        return MatCalibrationProfile(
            matSize = matSize,
            actualMarkerMm = am,
            actualHSpacingMm = ah,
            actualVSpacingMm = av,
            maxResidualMm = mr,
            maxAnisotropy = ma / 100.0,
            maxScaleDisagreement = md / 100.0,
        )
    }

    /** Map a display-coordinate tap on the rectified image to image-pixel coordinates. */
    fun displayToImage(display: Offset): Offset {
        val rect = rectifiedBitmap ?: return Offset.Zero
        if (imageDisplaySize.width <= 0 || imageDisplaySize.height <= 0) return Offset.Zero
        val scale = rect.width.toFloat() / imageDisplaySize.width
        // With FillWidth, the image is scaled uniformly; Y uses the same scale.
        // The image is centred vertically — compute the top inset.
        val displayImgHeight = rect.height / scale
        val topInset = (imageDisplaySize.height - displayImgHeight) / 2f
        val imgX = display.x * scale
        val imgY = (display.y - topInset) * scale
        return Offset(imgX.coerceIn(0f, rect.width.toFloat()), imgY.coerceIn(0f, rect.height.toFloat()))
    }

    /** Map an image-pixel coordinate to its display position. */
    fun imageToDisplay(img: Offset): Offset {
        val rect = rectifiedBitmap ?: return Offset.Zero
        if (imageDisplaySize.width <= 0) return Offset.Zero
        val scale = rect.width.toFloat() / imageDisplaySize.width
        val displayImgHeight = rect.height / scale
        val topInset = (imageDisplaySize.height - displayImgHeight) / 2f
        return Offset(img.x / scale, img.y / scale + topInset)
    }

    fun calibrate() {
        val bmp = baseBitmap
        if (bmp == null) {
            calStatusText = "Pick a mat photo first."
            isCalStatusError = true
            return
        }
        val profile = buildProfileOrNull() ?: return
        if (isRunning) return
        isRunning = true
        rectifiedBitmap = null
        calibrationOutput = null
        clearEndpoints()
        calStatusText = "Detecting markers\u2026"
        isCalStatusError = false

        scope.launch {
            try {
                val run = withContext(Dispatchers.Default) {
                    ArUcoCalibrator().calibrate(bmp, profile)
                }
                calibrationOutput = run.output
                rectifiedBitmap = run.rectifiedBitmap
                calStatusText = run.output.message
                isCalStatusError = run.output.status != CalibrationStatus.OK
            } catch (t: Throwable) {
                calStatusText = "Calibration failed: ${t.message ?: t.javaClass.simpleName}"
                isCalStatusError = true
            } finally {
                isRunning = false
            }
        }
    }

    fun recomputeMeasurement() {
        val out = calibrationOutput ?: return
        val n = nosePx ?: return
        val t = tailPx ?: return
        if (!isCalibrationValidForMeasurement(out)) return
        try {
            measurement = createMeasurement(
                calibrationOutput = out,
                convention = convention,
                nosePxX = n.x.toDouble(),
                nosePxY = n.y.toDouble(),
                tailPxX = t.x.toDouble(),
                tailPxY = t.y.toDouble(),
            )
        } catch (_: IllegalArgumentException) { }
    }

    val pickImage = rememberGalleryImagePicker { uri ->
        if (uri == null) return@rememberGalleryImagePicker
        scope.launch {
            try {
                val bmp = withContext(Dispatchers.Default) {
                    decodeDownsampledBitmap(context, uri, MAX_IMAGE_DIM)
                }
                baseBitmap = bmp
                rectifiedBitmap = null
                calibrationOutput = null
                clearEndpoints()
                calStatusText = "Image loaded (${bmp.width}\u00D7${bmp.height}). Ready to calibrate."
                isCalStatusError = false
            } catch (t: Throwable) {
                calStatusText = "Could not load image: ${t.message ?: t.javaClass.simpleName}"
                isCalStatusError = true
            }
        }
    }

    // ---- UI ----

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = OnSurface)
            }
            Column {
                Text("Fish Measurement", style = MaterialTheme.typography.headlineMedium, color = OnSurface)
                Text(
                    "Manual endpoint measurement",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- Calibration section ----
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Step 1 — Calibrate mat", style = MaterialTheme.typography.titleMedium, color = OnSurface)
                Spacer(Modifier.height(8.dp))

                // Mat size
                Text("Mat size", style = MaterialTheme.typography.labelLarge, color = OnSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MatSize.entries.forEach { size ->
                        FilterChip(
                            selected = matSize == size,
                            onClick = { onMatSizeChanged(size) },
                            label = { Text(size.name) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                // Actual printed values
                Text(
                    "Actual printed measurements (mm)",
                    style = MaterialTheme.typography.labelLarge,
                    color = OnSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("Marker", actualMarker, { actualMarker = it }, Modifier.weight(1f))
                    NumberField("H spacing", actualH, { actualH = it }, Modifier.weight(1f))
                    NumberField("V spacing", actualV, { actualV = it }, Modifier.weight(1f))
                }

                Spacer(Modifier.height(12.dp))

                // Pick + Calibrate
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = pickImage,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(Icons.Default.PhotoLibrary, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Image", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = ::calibrate,
                        enabled = baseBitmap != null && !isRunning,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal500, contentColor = Navy800),
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Navy800, strokeWidth = 2.dp)
                        } else {
                            Text("Calibrate", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Cal status
                if (calStatusText.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val icon = when {
                            isRunning -> null
                            calibrationOutput?.status == CalibrationStatus.OK -> Icons.Default.CheckCircle
                            isCalStatusError -> Icons.Default.ErrorOutline
                            else -> null
                        }
                        icon?.let {
                            Icon(
                                it, null,
                                tint = if (calibrationOutput?.status == CalibrationStatus.OK) StatusCompliant else StatusBelow,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            calStatusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                isRunning -> Teal300
                                isCalStatusError -> StatusBelow
                                else -> OnSurface
                            },
                        )
                    }
                }

                // Profile ID + residual when OK
                calibrationOutput?.let { out ->
                    if (out.status == CalibrationStatus.OK) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Profile ${out.calibrationId} \u00B7 Residual ${"%.2f".format(out.residualMm)} mm",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSurfaceVariant,
                        )
                        Text(
                            RESIDUAL_DIAGNOSTIC_LABEL,
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }

        // ---- Measurement section (only when calibrated) ----
        if (calibrated && rectifiedBitmap != null) {
            Spacer(Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Step 2 — Measure fish", style = MaterialTheme.typography.titleMedium, color = OnSurface)
                    Spacer(Modifier.height(8.dp))

                    // Convention selector
                    Text("Measurement convention", style = MaterialTheme.typography.labelLarge, color = OnSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    ConventionDropdown(
                        selected = convention,
                        onSelected = {
                            convention = it
                            recomputeMeasurement()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(12.dp))

                    // Instructions
                    Text(
                        when {
                            nosePx == null -> "1. Tap the fish's nose tip on the image below."
                            tailPx == null -> "2. Tap the fish's tail tip on the image below."
                            else -> "Drag either endpoint to adjust. Tap Clear to start over."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Teal400,
                    )

                    Spacer(Modifier.height(8.dp))

                    // Rectified image with measurement overlay
                    MeasurementOverlay(
                        rectifiedBitmap = rectifiedBitmap!!,
                        noseDisplay = nosePx?.let { imageToDisplay(it) },
                        tailDisplay = tailPx?.let { imageToDisplay(it) },
                        onTap = { displayPos ->
                            val img = displayToImage(displayPos)
                            when {
                                nosePx == null -> { nosePx = img; measurement = null }
                                tailPx == null -> {
                                    tailPx = img
                                    recomputeMeasurement()
                                }
                                else -> {
                                    // Both set — check proximity.
                                    val nDist =
                                        (imageToDisplay(nosePx!!) - displayPos).getDistance()
                                    val tDist =
                                        (imageToDisplay(tailPx!!) - displayPos).getDistance()
                                    if (nDist < PROXIMITY_THRESHOLD_DP) {
                                        nosePx = img; recomputeMeasurement()
                                    } else if (tDist < PROXIMITY_THRESHOLD_DP) {
                                        tailPx = img; recomputeMeasurement()
                                    }
                                    // else: ignore — tap away from both endpoints
                                }
                            }
                        },
                        onDrag = { startDisplay, endDisplay ->
                            val startImg = displayToImage(startDisplay)
                            val endImg = displayToImage(endDisplay)
                            val n = nosePx
                            val t = tailPx
                            val nDist = n?.let { (it - startImg).getDistance() } ?: Float.MAX_VALUE
                            val tDist = t?.let { (it - startImg).getDistance() } ?: Float.MAX_VALUE
                            if (nDist < PROXIMITY_THRESHOLD_DP && nDist < tDist) {
                                nosePx = endImg; recomputeMeasurement()
                            } else if (tDist < PROXIMITY_THRESHOLD_DP && tDist < nDist) {
                                tailPx = endImg; recomputeMeasurement()
                            }
                        },
                        onSizeChanged = { imageDisplaySize = it },
                    )

                    Spacer(Modifier.height(12.dp))

                    // Clear / Re-do
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { clearEndpoints() },
                            enabled = nosePx != null || tailPx != null,
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    // Measurement result
                    measurement?.let { m ->
                        Spacer(Modifier.height(12.dp))
                        MeasurementResultCard(m, convention)
                    }

                    // Store confirmation
                    measurement?.let { _ ->
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.Default) {
                                        saveMeasurementToStorage(context, measurement!!, baseBitmap, rectifiedBitmap)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(Icons.Default.Straighten, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Measurement", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    // ---- Step 3 — Classify (species + screening) ----
                    measurement?.let { m ->
                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(color = OnSurfaceVariant.copy(alpha = 0.2f))
                        Spacer(Modifier.height(12.dp))
                        Text("Step 3 — Classify", style = MaterialTheme.typography.titleMedium, color = OnSurface)

                        Spacer(Modifier.height(8.dp))

                        // Species dropdown
                        var speciesExpanded by remember { mutableStateOf(false) }
                        val selectedRule = ruleset.findById(selectedSpeciesId ?: "")
                        Box {
                            OutlinedButton(
                                onClick = { speciesExpanded = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Icon(Icons.Default.Science, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    selectedRule?.commonName ?: "Select species",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                            DropdownMenu(
                                expanded = speciesExpanded,
                                onDismissRequest = { speciesExpanded = false },
                            ) {
                                ruleset.species.forEach { sp ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(sp.commonName, style = MaterialTheme.typography.bodyMedium)
                                                Text(
                                                    "MLS ${sp.demoThresholdCm} cm · ${sp.sourceStatus}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = OnSurfaceVariant,
                                                )
                                            }
                                        },
                                        onClick = {
                                            selectedSpeciesId = sp.speciesId
                                            classificationVerdict = null
                                            addedToBatch = false
                                            speciesExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        // Margin display
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Margin: ±${ruleset.defaultMarginCm} cm — ${ruleset.marginLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusBorderline,
                        )

                        // Classify button
                        if (selectedRule != null && !addedToBatch) {
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    classificationVerdict = classifyFish(m.lengthCm, selectedRule, ruleset.defaultMarginCm)
                                },
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(containerColor = Teal500, contentColor = Navy800),
                            ) {
                                Text("Classify", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        // Classification result
                        classificationVerdict?.let { verdict ->
                            Spacer(Modifier.height(8.dp))
                            val vColor = when (verdict) {
                                ScreeningVerdict.BELOW -> StatusBelow
                                ScreeningVerdict.ABOVE -> StatusCompliant
                                ScreeningVerdict.REVIEW -> StatusBorderline
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = vColor.copy(alpha = 0.12f)),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Row(
                                    Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${verdict.iconLabel} ${verdict.label}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = vColor,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "${"%.1f".format(m.lengthCm)} cm vs MLS ${selectedRule?.demoThresholdCm} cm",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnSurfaceVariant,
                                    )
                                }
                            }

                            // Add to batch
                            if (!addedToBatch) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        selectedRule?.let { rule ->
                                            val record = BatchRecord(
                                                measurement = m,
                                                species = rule,
                                                convention = convention,
                                                verdict = verdict,
                                                rulesetVersion = ruleset.version,
                                                marginCm = ruleset.defaultMarginCm,
                                            )
                                            BatchManager.add(record)
                                            addedToBatch = true
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(44.dp),
                                    shape = MaterialTheme.shapes.medium,
                                ) {
                                    Icon(Icons.Default.Inventory2, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add to Batch", style = MaterialTheme.typography.labelLarge)
                                }
                            } else {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Added to batch  ·  ${BatchManager.size} fish in batch",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusCompliant,
                                )
                            }
                        }
                    }
                }
            }
        } else if (calibrationOutput != null && !calibrated) {
            Spacer(Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = StatusBelow.copy(alpha = 0.12f)),
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, null, tint = StatusBelow, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Calibration is not valid for measurement. Re-calibrate with a clear mat photo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusBelow,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Experimental measurement warning
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = StatusBorderline.copy(alpha = 0.15f)),
            shape = MaterialTheme.shapes.medium,
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Default.Warning, null,
                    tint = StatusBorderline,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    EXPERIMENTAL_MEASUREMENT_LABEL,
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

// ---------------------------------------------------------------------------
// Measurement overlay (rectified image + endpoints + line)
// ---------------------------------------------------------------------------

@Composable
private fun MeasurementOverlay(
    rectifiedBitmap: Bitmap,
    noseDisplay: Offset?,
    tailDisplay: Offset?,
    onTap: (Offset) -> Unit,
    onDrag: (Offset, Offset) -> Unit,
    onSizeChanged: (IntSize) -> Unit,
) {
    var displaySize by remember { mutableStateOf(IntSize.Zero) }
    val labelOffsetDp = 28.dp
    val labelRadius = ENDPOINT_RADIUS

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { size ->
                displaySize = size
                onSizeChanged(size)
            }
    ) {
        // Rectified image
        Image(
            bitmap = rectifiedBitmap.asImageBitmap(),
            contentDescription = "Rectified mat",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth(),
        )

        // Transparent touch overlay covering the same area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(with(displaySize) { height.let { if (it > 0) it.dp else 0.dp } })
                .pointerInput(Unit) {
                    detectTapGestures { offset -> onTap(offset) }
                }
        ) {
            // Draw the measurement line and endpoint circles
            Canvas(modifier = Modifier.fillMaxSize()) {
                val n = noseDisplay
                val t = tailDisplay

                // Draw line between endpoints
                if (n != null && t != null) {
                    drawLine(
                        color = Color(0xFF48CAE4),
                        start = n,
                        end = t,
                        strokeWidth = 3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                    )
                }

                // Draw endpoint circles
                val radiusPx = ENDPOINT_RADIUS.toPx()
                listOf(n, t).forEach { pt ->
                    if (pt != null) {
                        // Outer ring
                        drawCircle(
                            color = Color(0xFF00B4D8),
                            radius = radiusPx + 4.dp.toPx(),
                            center = pt,
                            style = Stroke(width = 3.dp.toPx()),
                        )
                        // Filled inner circle
                        drawCircle(
                            color = Color(0xFF48CAE4).copy(alpha = 0.6f),
                            radius = radiusPx,
                            center = pt,
                        )
                    }
                }
            }

            // Endpoint labels as Compose Text composables
            noseDisplay?.let { n ->
                Text(
                    "NOSE",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (n.x - 20f).roundToInt(),
                                (n.y - labelRadius.toPx() - labelOffsetDp.toPx()).roundToInt(),
                            )
                        }
                        .background(Color(0x99000000), shape = MaterialTheme.shapes.extraSmall)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
            tailDisplay?.let { t ->
                Text(
                    "TAIL",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (t.x - 20f).roundToInt(),
                                (t.y - labelRadius.toPx() - labelOffsetDp.toPx()).roundToInt(),
                            )
                        }
                        .background(Color(0x99000000), shape = MaterialTheme.shapes.extraSmall)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Measurement result card
// ---------------------------------------------------------------------------

@Composable
private fun MeasurementResultCard(measurement: FishMeasurement, convention: MeasurementConvention) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Navy800),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "%.1f".format(measurement.lengthCm),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MeasurementValue,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "cm",
                    style = MaterialTheme.typography.titleLarge,
                    color = MeasurementLabel,
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                convention.displayName,
                style = MaterialTheme.typography.bodyMedium,
                color = OnSurfaceVariant,
            )

            Spacer(Modifier.height(8.dp))
            ResultDetailRow("Measurement ID", measurement.measurementId)
            ResultDetailRow("Calibration", measurement.calibrationId)
            ResultDetailRow("Mat", measurement.matSizeLabel)
            ResultDetailRow("Scale", "\u00D7${"%.4f".format(measurement.scaleX)} / \u00D7${"%.4f".format(measurement.scaleY)}")
            if (measurement.calibrationResidualMm.isFinite()) {
                ResultDetailRow("Cal residual", "${"%.2f".format(measurement.calibrationResidualMm)} mm (fit diagnostic)")
            }
        }
    }
}

@Composable
private fun ResultDetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant, modifier = Modifier.width(100.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = OnSurface)
    }
}

// ---------------------------------------------------------------------------
// Convention dropdown
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConventionDropdown(
    selected: MeasurementConvention,
    onSelected: (MeasurementConvention) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selected.displayName,
            onValueChange = {},
            readOnly = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(),
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            MeasurementConvention.entries.forEach { conv ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(conv.displayName, style = MaterialTheme.typography.bodyMedium)
                            Text(conv.description, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                        }
                    },
                    onClick = {
                        onSelected(conv)
                        expanded = false
                    },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared components
// ---------------------------------------------------------------------------

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

private fun Double.fmt(): String =
    if (this == kotlin.math.floor(this) && !isInfinite()) this.toInt().toString() else this.toString()

private fun Double.toTextBox(): String =
    if (this == kotlin.math.floor(this)) this.toInt().toString() else this.toString()

// ---------------------------------------------------------------------------
// Image decoding
// ---------------------------------------------------------------------------

private fun decodeDownsampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        val largest = kotlin.math.max(width, height)
        if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest
            decoder.setTargetSize(
                (width * scale).roundToInt(),
                (height * scale).roundToInt(),
            )
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}

// ---------------------------------------------------------------------------
// Persistence (simple app-private JSON + PNG)
// ---------------------------------------------------------------------------

private fun saveMeasurementToStorage(
    context: Context,
    measurement: FishMeasurement,
    originalBitmap: Bitmap?,
    rectifiedBitmap: Bitmap?,
) {
    val dir = java.io.File(context.filesDir, "measurements")
    if (!dir.exists()) dir.mkdirs()

    val base = measurement.measurementId

    // Save original image
    originalBitmap?.let {
        java.io.FileOutputStream(java.io.File(dir, "${base}_original.png")).use { out ->
            it.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    // Save rectified image
    rectifiedBitmap?.let {
        java.io.FileOutputStream(java.io.File(dir, "${base}_rectified.png")).use { out ->
            it.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    // Save JSON record
    val json = buildString {
        appendLine("{")
        appendLine("  \"measurementId\": \"${measurement.measurementId}\",")
        appendLine("  \"calibrationId\": \"${measurement.calibrationId}\",")
        appendLine("  \"matSizeLabel\": \"${measurement.matSizeLabel}\",")
        appendLine("  \"convention\": \"${measurement.convention.id}\",")
        appendLine("  \"nosePxX\": ${measurement.nosePxX},")
        appendLine("  \"nosePxY\": ${measurement.nosePxY},")
        appendLine("  \"tailPxX\": ${measurement.tailPxX},")
        appendLine("  \"tailPxY\": ${measurement.tailPxY},")
        appendLine("  \"lengthMm\": ${measurement.lengthMm},")
        appendLine("  \"lengthCm\": ${measurement.lengthCm},")
        appendLine("  \"scaleX\": ${measurement.scaleX},")
        appendLine("  \"scaleY\": ${measurement.scaleY},")
        appendLine("  \"calibrationResidualMm\": ${measurement.calibrationResidualMm},")
        appendLine("  \"timestamp\": ${measurement.timestamp}")
        appendLine("}")
    }
    java.io.File(dir, "${base}.json").writeText(json)
}
