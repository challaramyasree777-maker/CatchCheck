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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoDisturb
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassEmpty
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
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.catchcheck.ml.AxisAnalysis
import com.example.catchcheck.ml.ContourAnalyzer
import com.example.catchcheck.ml.MagicTouchSegmenter
import com.example.catchcheck.ml.MaskEditor
import com.example.catchcheck.opencv.OpenCvRuntime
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MAX_IMAGE_DIM = 1920
private val ENDPOINT_RADIUS = 14.dp
private const val PROXIMITY_THRESHOLD_DP = 40f
private const val DEFAULT_BRUSH_RADIUS_MASK = 6

private sealed interface AiModelState {
    data object Loading : AiModelState
    data class Loaded(val loadTimeMs: Long) : AiModelState
    data class Failed(val message: String) : AiModelState
}

/**
 * AI-assisted measurement screen.
 *
 * Flow:
 *  1. Calibrate mat (same as manual flow).
 *  2. Rectified image appears → tap to invoke interactive segmentation (MagicTouch).
 *  3. Overlay shown; brush corrections available (positive/negative) as local mask editing.
 *  4. Accept mask → contour extraction (OpenCV) → PCA → propose endpoints.
 *  5. Drag proposed endpoints to adjust; recompute measurement.
 *  6. Classify species + add to batch (same as manual flow).
 *
 * Manual measurement is always available as a fallback.
 * The segmentation model is never referred to as fish-specific.
 * No species is ever guessed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AIMeasurementScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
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

    // ---- AI / segmentation state ----
    val segmenter = remember { MagicTouchSegmenter(context.applicationContext) }
    var modelState by remember { mutableStateOf<AiModelState>(AiModelState.Loading) }
    var maskPixels by remember { mutableStateOf<IntArray?>(null) }
    var maskWidth by remember { mutableIntStateOf(0) }
    var maskHeight by remember { mutableIntStateOf(0) }
    var overlayBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isSegmenting by remember { mutableStateOf(false) }
    var brushMode by remember { mutableStateOf(MaskEditor.BrushMode.POSITIVE) }
    var brushRadius by remember { mutableIntStateOf(DEFAULT_BRUSH_RADIUS_MASK) }
    var maskAccepted by remember { mutableStateOf(false) }
    var segmentInferenceMs by remember { mutableStateOf(0L) }
    var aiStatusText by remember { mutableStateOf("Tap the object in the image to segment it.") }
    var isAiStatusError by remember { mutableStateOf(false) }

    // ---- Analysis state ----
    var axisAnalysis by remember { mutableStateOf<AxisAnalysis?>(null) }
    var proposedNosePx by remember { mutableStateOf<Offset?>(null) }  // in image-pixel coords
    var proposedTailPx by remember { mutableStateOf<Offset?>(null) }
    var analysisRunning by remember { mutableStateOf(false) }

    // ---- Measurement state ----
    var measurement by remember { mutableStateOf<FishMeasurement?>(null) }
    var convention by remember { mutableStateOf(MeasurementConvention.DEFAULT) }

    // ---- Species / batch state ----
    var selectedSpeciesId by remember { mutableStateOf<String?>(null) }
    var classificationVerdict by remember { mutableStateOf<ScreeningVerdict?>(null) }
    var addedToBatch by remember { mutableStateOf(false) }
    val ruleset = remember { RulesetLoader.load(context) }

    // ---- Display geometry ----
    var imageDisplaySize by remember { mutableStateOf(IntSize.Zero) }

    val calibrated =
        calibrationOutput != null && isCalibrationValidForMeasurement(calibrationOutput!!)

    // ---- Model loading ----
    fun loadModel() {
        scope.launch {
            modelState = AiModelState.Loading
            try {
                withContext(Dispatchers.Default) { segmenter.load() }
                modelState = AiModelState.Loaded(segmenter.loadTimeMs)
            } catch (t: Throwable) {
                modelState = AiModelState.Failed(t.message ?: t.javaClass.simpleName)
            }
        }
    }

    LaunchedEffect(Unit) { loadModel() }

    DisposableEffect(Unit) {
        onDispose { segmenter.close() }
    }

    // ---- Helpers ----

    fun clearAiState() {
        maskPixels = null
        maskWidth = 0
        maskHeight = 0
        overlayBitmap = null
        maskAccepted = false
        axisAnalysis = null
        proposedNosePx = null
        proposedTailPx = null
        measurement = null
        classificationVerdict = null
        addedToBatch = false
    }

    fun onMatSizeChanged(next: MatSize) {
        matSize = next
        actualMarker = next.designed.markerMm.toTextBox()
        actualH = next.designed.hSpacingMm.toTextBox()
        actualV = next.designed.vSpacingMm.toTextBox()
        calibrationOutput = null
        rectifiedBitmap = null
        clearAiState()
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
            isCalStatusError = true; return null
        }
        if (am <= 0 || ah <= 0 || av <= 0 || mr <= 0 || ma <= 0 || md <= 0) {
            calStatusText = "Measured dimensions and limits must be positive."
            isCalStatusError = true; return null
        }
        return MatCalibrationProfile(
            matSize = matSize, actualMarkerMm = am, actualHSpacingMm = ah,
            actualVSpacingMm = av, maxResidualMm = mr, maxAnisotropy = ma / 100.0,
            maxScaleDisagreement = md / 100.0,
        )
    }

    /** Display → rectified-image coordinates. */
    fun displayToImage(display: Offset): Offset {
        val img = rectifiedBitmap ?: return Offset.Zero
        val rect = fittedImageRect(imageDisplaySize, IntSize(img.width, img.height)) ?: return Offset.Zero
        if (!rect.contains(display)) return Offset(
            ((display.x - rect.left) / rect.width * img.width).coerceIn(0f, img.width - 1f),
            ((display.y - rect.top) / rect.height * img.height).coerceIn(0f, img.height - 1f),
        )
        return Offset(
            ((display.x - rect.left) / rect.width * img.width).coerceIn(0f, img.width - 1f),
            ((display.y - rect.top) / rect.height * img.height).coerceIn(0f, img.height - 1f),
        )
    }

    /** Rectified-image → display coordinates. */
    fun imageToDisplay(img: Offset): Offset {
        val bmp = rectifiedBitmap ?: return Offset.Zero
        val rect = fittedImageRect(imageDisplaySize, IntSize(bmp.width, bmp.height)) ?: return Offset.Zero
        return Offset(
            rect.left + (img.x / bmp.width) * rect.width,
            rect.top + (img.y / bmp.height) * rect.height,
        )
    }

    /** Mask-pixel → rectified-image coordinates. */
    fun maskToImage(maskCoord: Offset): Offset {
        val img = rectifiedBitmap ?: return Offset.Zero
        if (maskWidth <= 0 || maskHeight <= 0) return maskCoord
        return Offset(
            maskCoord.x * img.width / maskWidth,
            maskCoord.y * img.height / maskHeight,
        )
    }

    /** Display → mask-pixel coordinates (for brush editing). */
    fun displayToMask(display: Offset): Offset {
        val img = displayToImage(display)
        if (maskWidth <= 0 || maskHeight <= 0) return img
        return Offset(
            img.x * maskWidth / (rectifiedBitmap?.width ?: 1),
            img.y * maskHeight / (rectifiedBitmap?.height ?: 1),
        )
    }

    fun calibrate() {
        if (!OpenCvRuntime.isLoaded) {
            calStatusText = "OpenCV native library is not loaded. Please restart the app."
            isCalStatusError = true
            return
        }
        val bmp = baseBitmap
        if (bmp == null) {
            calStatusText = "Pick a mat photo first."; isCalStatusError = true; return
        }
        val profile = buildProfileOrNull() ?: return
        if (isRunning) return
        isRunning = true
        rectifiedBitmap = null; calibrationOutput = null; clearAiState()
        calStatusText = "Detecting markers\u2026"; isCalStatusError = false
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
            } finally { isRunning = false }
        }
    }

    fun recomputeMeasurement() {
        val out = calibrationOutput ?: return
        val n = proposedNosePx ?: return
        val t = proposedTailPx ?: return
        if (!isCalibrationValidForMeasurement(out)) return
        try {
            measurement = createMeasurement(
                calibrationOutput = out, convention = convention,
                nosePxX = n.x.toDouble(), nosePxY = n.y.toDouble(),
                tailPxX = t.x.toDouble(), tailPxY = t.y.toDouble(),
            )
        } catch (_: IllegalArgumentException) { }
    }

    fun runSegmentation(displayPoint: Offset) {
        val img = rectifiedBitmap
        if (img == null) { aiStatusText = "Calibrate first."; isAiStatusError = true; return }
        if (!segmenter.isLoaded) { aiStatusText = "Model not loaded."; isAiStatusError = true; return }
        if (isSegmenting) return

        val rect = fittedImageRect(imageDisplaySize, IntSize(img.width, img.height)) ?: return
        if (!rect.contains(displayPoint)) { aiStatusText = "Tap inside the image."; isAiStatusError = true; return }

        val normX = ((displayPoint.x - rect.left) / rect.width).coerceIn(0f, 1f)
        val normY = ((displayPoint.y - rect.top) / rect.height).coerceIn(0f, 1f)
        isSegmenting = true; maskAccepted = false; axisAnalysis = null
        proposedNosePx = null; proposedTailPx = null; measurement = null
        overlayBitmap = null; maskPixels = null
        aiStatusText = "Segmenting\u2026"; isAiStatusError = false

        scope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    segmenter.setInputImage(img)
                    segmenter.segmentAtPoint(normX, normY)
                }
                segmentInferenceMs = result.inferenceTimeMs
                if (result.overlayBitmap != null) {
                    maskWidth = result.maskWidth
                    maskHeight = result.maskHeight
                    maskPixels = MaskEditor.overlayToMask(result.overlayBitmap, maskWidth, maskHeight)
                    overlayBitmap = result.overlayBitmap
                    aiStatusText = "Mask: ${maskWidth}\u00D7${maskHeight} " +
                        "\u00B7 ~${result.foregroundPercent}% foreground " +
                        "\u00B7 ${result.inferenceTimeMs} ms inference. " +
                        "Use brush to refine, then Accept."
                    isAiStatusError = false
                } else {
                    maskPixels = null; maskWidth = 0; maskHeight = 0
                    aiStatusText = "No object found at that point (empty mask). Tap closer to the centre of the object and try again."
                    isAiStatusError = true
                }
            } catch (t: Throwable) {
                maskPixels = null; overlayBitmap = null
                aiStatusText = "Segmentation failed: ${t.message ?: t.javaClass.simpleName}"
                isAiStatusError = true
            } finally { isSegmenting = false }
        }
    }

    fun applyBrushFromDisplay(startDisplay: Offset, endDisplay: Offset) {
        val mask = maskPixels ?: return
        val startMask = displayToMask(startDisplay)
        val endMask = displayToMask(endDisplay)
        MaskEditor.applyBrushStroke(
            mask, maskWidth, maskHeight,
            startMask.x, startMask.y, endMask.x, endMask.y,
            brushRadius, brushMode,
        )
        overlayBitmap = MaskEditor.rebuildOverlay(mask, maskWidth, maskHeight)
        aiStatusText = if (brushMode == MaskEditor.BrushMode.POSITIVE) {
            "Adding to mask (brush \u00D8${brushRadius})"
        } else {
            "Erasing from mask (brush \u00D8${brushRadius})"
        }
        isAiStatusError = false
    }

    fun acceptMask() {
        if (!OpenCvRuntime.isLoaded) {
            aiStatusText = "OpenCV native library is not loaded — cannot analyse the mask. Please restart the app."
            isAiStatusError = true
            return
        }
        val mask = maskPixels
        if (mask == null || maskWidth <= 0 || maskHeight <= 0) {
            aiStatusText = "No mask to analyse."; isAiStatusError = true; return
        }
        if (MaskEditor.isEmpty(mask)) {
            aiStatusText = "Mask is empty — segment an object first."
            isAiStatusError = true; return
        }
        val fgPct = MaskEditor.foregroundPercent(mask)
        if (fgPct < com.example.catchcheck.ml.ContourQuality.MIN_FOREGROUND_PERCENT) {
            aiStatusText = "Mask too small (${fgPct}% foreground). Adjust brush or re-segment."
            isAiStatusError = true; return
        }
        analysisRunning = true
        aiStatusText = "Analysing contour\u2026"; isAiStatusError = false

        scope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    ContourAnalyzer.analyzeMask(mask, maskWidth, maskHeight)
                }
                if (result == null) {
                    axisAnalysis = null; proposedNosePx = null; proposedTailPx = null
                    aiStatusText = "Could not extract a usable axis from the mask. " +
                        "The object may be too small, too circular, or the mask too noisy. " +
                        "Try refining the brush or re-segmenting."
                    isAiStatusError = true
                } else {
                    axisAnalysis = result
                    maskAccepted = true
                    // Convert mask-pixel coords to image-pixel coords.
                    proposedNosePx = maskToImage(Offset(result.proposedNoseX.toFloat(), result.proposedNoseY.toFloat()))
                    proposedTailPx = maskToImage(Offset(result.proposedTailX.toFloat(), result.proposedTailY.toFloat()))
                    recomputeMeasurement()
                    aiStatusText = "Axis found (elongation ${"%.2f".format(result.elongationRatio)}). " +
                        "Drag the proposed endpoints to adjust."
                    isAiStatusError = false
                }
            } catch (t: Throwable) {
                aiStatusText = "Analysis failed: ${t.message ?: t.javaClass.simpleName}"
                isAiStatusError = true
            } finally { analysisRunning = false }
        }
    }

    fun rejectMask() {
        clearAiState()
        aiStatusText = "Mask rejected. Tap to segment again."
        isAiStatusError = false
    }

    val pickImage = rememberGalleryImagePicker { uri ->
        if (uri == null) return@rememberGalleryImagePicker
        scope.launch {
            try {
                val bmp = withContext(Dispatchers.Default) {
                    decodeDownsampledBitmap(context, uri, MAX_IMAGE_DIM)
                }
                baseBitmap = bmp; rectifiedBitmap = null; calibrationOutput = null
                clearAiState()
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
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = OnSurface)
            }
            Column {
                Text("AI-Assisted Measure", style = MaterialTheme.typography.headlineMedium, color = OnSurface)
                Text(
                    "Interactive segmentation + axis estimation",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- Step 1 — Calibration ----
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Step 1 — Calibrate mat", style = MaterialTheme.typography.titleMedium, color = OnSurface)
                Spacer(Modifier.height(8.dp))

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

                Text("Actual printed measurements (mm)", style = MaterialTheme.typography.labelLarge, color = OnSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("Marker", actualMarker, { actualMarker = it }, Modifier.weight(1f))
                    NumberField("H spacing", actualH, { actualH = it }, Modifier.weight(1f))
                    NumberField("V spacing", actualV, { actualV = it }, Modifier.weight(1f))
                }

                Spacer(Modifier.height(12.dp))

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
                            Icon(it, null,
                                tint = if (calibrationOutput?.status == CalibrationStatus.OK) StatusCompliant else StatusBelow,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(calStatusText, style = MaterialTheme.typography.bodySmall,
                            color = when { isRunning -> Teal300; isCalStatusError -> StatusBelow; else -> OnSurface },
                        )
                    }
                }

                calibrationOutput?.let { out ->
                    if (out.status == CalibrationStatus.OK) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Profile ${out.calibrationId} \u00B7 Residual ${"%.2f".format(out.residualMm)} mm",
                            style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant,
                        )
                        Text(RESIDUAL_DIAGNOSTIC_LABEL, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant.copy(alpha = 0.7f))
                    }
                }
            }
        }

        // ---- Step 2 — AI-Assisted Measurement (when calibrated) ----
        if (calibrated && rectifiedBitmap != null) {
            Spacer(Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceContainer),
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Step 2 — Segment object", style = MaterialTheme.typography.titleMedium, color = OnSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Interactive segmentation model (on-device CPU). " +
                            "Not specific to any species.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant,
                    )

                    // Model status
                    Spacer(Modifier.height(8.dp))
                    AIStatusRow(modelState)

                    // Retry model
                    if (modelState is AiModelState.Failed) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = ::loadModel,
                            modifier = Modifier.fillMaxWidth().height(40.dp),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text("Retry Model Load", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // ---- Image + overlay display ----
                    AIAssistedImageOverlay(
                        rectifiedBitmap = rectifiedBitmap!!,
                        overlayBitmap = overlayBitmap,
                        maskAccepted = maskAccepted,
                        noseDisplay = proposedNosePx?.let { imageToDisplay(it) },
                        tailDisplay = proposedTailPx?.let { imageToDisplay(it) },
                        isSegmenting = isSegmenting,
                        analysisRunning = analysisRunning,
                        onTap = { pos ->
                            if (maskAccepted) {
                                // Tap near endpoints to adjust them.
                                val nDisp = proposedNosePx?.let { imageToDisplay(it) }
                                val tDisp = proposedTailPx?.let { imageToDisplay(it) }
                                val nDist = nDisp?.let { (it - pos).getDistance() } ?: Float.MAX_VALUE
                                val tDist = tDisp?.let { (it - pos).getDistance() } ?: Float.MAX_VALUE
                                if (nDist < PROXIMITY_THRESHOLD_DP) {
                                    val img = displayToImage(pos)
                                    proposedNosePx = img; recomputeMeasurement()
                                } else if (tDist < PROXIMITY_THRESHOLD_DP) {
                                    val img = displayToImage(pos)
                                    proposedTailPx = img; recomputeMeasurement()
                                }
                            } else {
                                runSegmentation(pos)
                            }
                        },
                        onDrag = { start, end ->
                            if (maskAccepted) {
                                val startImg = displayToImage(start)
                                val endImg = displayToImage(end)
                                val nDisp = proposedNosePx?.let { imageToDisplay(it) }
                                val tDisp = proposedTailPx?.let { imageToDisplay(it) }
                                val nDist = nDisp?.let { (it - start).getDistance() } ?: Float.MAX_VALUE
                                val tDist = tDisp?.let { (it - start).getDistance() } ?: Float.MAX_VALUE
                                if (nDist < PROXIMITY_THRESHOLD_DP && nDist < tDist) {
                                    proposedNosePx = endImg; recomputeMeasurement()
                                } else if (tDist < PROXIMITY_THRESHOLD_DP && tDist < nDist) {
                                    proposedTailPx = endImg; recomputeMeasurement()
                                }
                            } else if (maskPixels != null) {
                                applyBrushFromDisplay(start, end)
                            }
                        },
                        onSizeChanged = { imageDisplaySize = it },
                    )

                    // Brush controls (only when mask exists and not yet accepted)
                    if (maskPixels != null && !maskAccepted) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = OnSurfaceVariant.copy(alpha = 0.2f))
                        Spacer(Modifier.height(10.dp))

                        Text("Brush correction", style = MaterialTheme.typography.labelLarge, color = OnSurfaceVariant)
                        Spacer(Modifier.height(6.dp))

                        // Brush mode toggle
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = brushMode == MaskEditor.BrushMode.POSITIVE,
                                onClick = { brushMode = MaskEditor.BrushMode.POSITIVE },
                                label = { Text("Add") },
                            )
                            FilterChip(
                                selected = brushMode == MaskEditor.BrushMode.NEGATIVE,
                                onClick = { brushMode = MaskEditor.BrushMode.NEGATIVE },
                                label = { Text("Erase") },
                            )
                        }

                        // Brush radius slider
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Size:", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            Slider(
                                value = brushRadius.toFloat(),
                                onValueChange = { brushRadius = it.toInt().coerceIn(1, 30) },
                                valueRange = 1f..30f,
                                steps = 28,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = Teal400,
                                    activeTrackColor = Teal400,
                                ),
                            )
                            Text("$brushRadius", style = MaterialTheme.typography.bodySmall, color = OnSurface)
                        }

                        Spacer(Modifier.height(10.dp))

                        // Accept / Reject buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = ::rejectMask,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Icon(Icons.Default.DoDisturb, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reject", style = MaterialTheme.typography.labelLarge)
                            }
                            Button(
                                onClick = ::acceptMask,
                                enabled = !analysisRunning,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(containerColor = Teal500, contentColor = Navy800),
                            ) {
                                if (analysisRunning) {
                                    CircularProgressIndicator(Modifier.size(18.dp), color = Navy800, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.CheckCircle, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Accept", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    // Status line
                    if (aiStatusText.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            aiStatusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAiStatusError) StatusBelow else Teal300,
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // When mask accepted, show endpoint controls
                    if (maskAccepted) {
                        HorizontalDivider(color = OnSurfaceVariant.copy(alpha = 0.2f))
                        Spacer(Modifier.height(10.dp))

                        axisAnalysis?.let { a ->
                            Text(
                                "Axis: len ~${"%.0f".format(a.axisLengthPx)} px mask " +
                                    "\u00B7 elongation ${"%.2f".format(a.elongationRatio)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnSurfaceVariant,
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        // Convention selector
                        Text("Measurement convention", style = MaterialTheme.typography.labelLarge, color = OnSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        ConventionDropdownAi(
                            selected = convention,
                            onSelected = { convention = it; recomputeMeasurement() },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = ::rejectMask,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Re-do", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        // Measurement result
                        measurement?.let { m ->
                            Spacer(Modifier.height(12.dp))
                            MeasurementResultCardAi(m, convention)
                        }

                        // ---- Step 3 — Classify ----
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
                                                        "MLS ${sp.demoThresholdCm} cm \u00B7 ${sp.sourceStatus}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = OnSurfaceVariant,
                                                    )
                                                }
                                            },
                                            onClick = {
                                                selectedSpeciesId = sp.speciesId
                                                classificationVerdict = null; addedToBatch = false
                                                speciesExpanded = false
                                            },
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Margin: \u00B1${ruleset.defaultMarginCm} cm — ${ruleset.marginLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusBorderline,
                            )

                            if (selectedRule != null && !addedToBatch) {
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        classificationVerdict = classifyFish(m.lengthCm, selectedRule, ruleset.defaultMarginCm)
                                    },
                                    modifier = Modifier.fillMaxWidth().height(44.dp),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(containerColor = Teal500, contentColor = Navy800),
                                ) { Text("Classify", style = MaterialTheme.typography.labelLarge) }
                            }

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
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "${verdict.iconLabel} ${verdict.label}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold, color = vColor,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "${"%.1f".format(m.lengthCm)} cm vs MLS ${selectedRule?.demoThresholdCm} cm",
                                            style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant,
                                        )
                                    }
                                }

                                if (!addedToBatch) {
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = {
                                            selectedRule?.let { rule ->
                                                val record = BatchRecord(
                                                    measurement = m, species = rule, convention = convention,
                                                    verdict = verdict, rulesetVersion = ruleset.version,
                                                    marginCm = ruleset.defaultMarginCm,
                                                )
                                                BatchManager.add(record); addedToBatch = true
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
                                        "Added to batch \u00B7 ${BatchManager.size} fish in batch",
                                        style = MaterialTheme.typography.bodySmall, color = StatusCompliant,
                                    )
                                }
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
                    Text("Calibration is not valid for measurement.", style = MaterialTheme.typography.bodyMedium, color = StatusBelow)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Experimental warning
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = StatusBorderline.copy(alpha = 0.15f)),
            shape = MaterialTheme.shapes.medium,
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Default.Warning, null, tint = StatusBorderline, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(EXPERIMENTAL_MEASUREMENT_LABEL, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "AI-assisted endpoint proposal is experimental. Always verify against manual measurement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

// ---------------------------------------------------------------------------
// AI-Assisted Image Overlay (rectified image + magic touch overlay + endpoints)
// ---------------------------------------------------------------------------

@Composable
private fun AIAssistedImageOverlay(
    rectifiedBitmap: Bitmap,
    overlayBitmap: Bitmap?,
    maskAccepted: Boolean,
    noseDisplay: Offset?,
    tailDisplay: Offset?,
    isSegmenting: Boolean,
    analysisRunning: Boolean,
    onTap: (Offset) -> Unit,
    onDrag: (Offset, Offset) -> Unit,
    onSizeChanged: (IntSize) -> Unit,
) {
    var displaySize by remember { mutableStateOf(IntSize.Zero) }
    val labelRadius = ENDPOINT_RADIUS
    val labelOffsetDp = 28.dp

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
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth(),
        )

        // MagicTouch overlay
        overlayBitmap?.let { overlay ->
            Image(
                bitmap = overlay.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Touch overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(with(displaySize) { height.let { if (it > 0) it.dp else 0.dp } })
                .pointerInput(maskAccepted, overlayBitmap) {
                    detectTapGestures { offset -> onTap(offset) }
                }
                .pointerInput(maskAccepted, overlayBitmap) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val current = change.position
                        onDrag(current - dragAmount, current)
                    }
                }
        ) {
            // Draw measurement line and endpoint circles
            Canvas(modifier = Modifier.fillMaxSize()) {
                val n = noseDisplay
                val t = tailDisplay

                if (n != null && t != null) {
                    drawLine(
                        color = Color(0xFF48CAE4),
                        start = n, end = t,
                        strokeWidth = 3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                    )
                }

                val radiusPx = ENDPOINT_RADIUS.toPx()
                listOf(n, t).forEach { pt ->
                    if (pt != null) {
                        drawCircle(
                            color = Color(0xFF00B4D8),
                            radius = radiusPx + 4.dp.toPx(),
                            center = pt,
                            style = Stroke(width = 3.dp.toPx()),
                        )
                        drawCircle(
                            color = Color(0xFF48CAE4).copy(alpha = 0.6f),
                            radius = radiusPx, center = pt,
                        )
                    }
                }
            }

            // Endpoint labels
            noseDisplay?.let { n ->
                Text(
                    if (maskAccepted) "NOSE" else "NOSE",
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

        // Loading indicators
        if (isSegmenting || analysisRunning) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp),
                color = Teal400,
                strokeWidth = 4.dp,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// AI status row
// ---------------------------------------------------------------------------

@Composable
private fun AIStatusRow(modelState: AiModelState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = when (modelState) {
                is AiModelState.Loading -> Icons.Default.HourglassEmpty
                is AiModelState.Loaded -> Icons.Default.CheckCircle
                is AiModelState.Failed -> Icons.Default.ErrorOutline
            },
            contentDescription = null,
            tint = when (modelState) {
                is AiModelState.Loading -> OnSurfaceVariant
                is AiModelState.Loaded -> StatusCompliant
                is AiModelState.Failed -> StatusBelow
            },
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = when (val s = modelState) {
                is AiModelState.Loading -> "Segmentation model loading on CPU\u2026"
                is AiModelState.Loaded -> "Model ready (${s.loadTimeMs} ms, CPU)"
                is AiModelState.Failed -> "Model unavailable: ${s.message}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = when (modelState) {
                is AiModelState.Loading -> OnSurfaceVariant
                is AiModelState.Loaded -> StatusCompliant
                is AiModelState.Failed -> StatusBelow
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Measurement result card
// ---------------------------------------------------------------------------

@Composable
private fun MeasurementResultCardAi(measurement: FishMeasurement, convention: MeasurementConvention) {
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
                    color = MeasurementValue, fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(6.dp))
                Text("cm", style = MaterialTheme.typography.titleLarge, color = MeasurementLabel)
            }
            Spacer(Modifier.height(4.dp))
            Text(convention.displayName, style = MaterialTheme.typography.bodyMedium, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            AiResultDetailRow("Measurement ID", measurement.measurementId)
            AiResultDetailRow("Calibration", measurement.calibrationId)
            AiResultDetailRow("Axis source", "AI-proposed (verify manually)")
        }
    }
}

@Composable
private fun AiResultDetailRow(label: String, value: String) {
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
private fun ConventionDropdownAi(
    selected: MeasurementConvention,
    onSelected: (MeasurementConvention) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier,
    ) {
        OutlinedTextField(
            value = selected.displayName, onValueChange = {}, readOnly = true,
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
                    onClick = { onSelected(conv); expanded = false },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared helpers
// ---------------------------------------------------------------------------

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value, onValueChange = onChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

private fun Double.toTextBox(): String =
    if (this == kotlin.math.floor(this)) this.toInt().toString() else this.toString()

private fun decodeDownsampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        val largest = max(width, height)
        if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest
            decoder.setTargetSize((width * scale).roundToInt(), (height * scale).roundToInt())
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}

private fun fittedImageRect(container: IntSize, image: IntSize): Rect? {
    if (container.width <= 0 || container.height <= 0 || image.width <= 0 || image.height <= 0) return null
    val scale = min(container.width.toFloat() / image.width, container.height.toFloat() / image.height)
    val displayWidth = image.width * scale
    val displayHeight = image.height * scale
    val left = (container.width - displayWidth) / 2f
    val top = (container.height - displayHeight) / 2f
    return Rect(left, top, left + displayWidth, top + displayHeight)
}
