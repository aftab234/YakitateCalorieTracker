package com.aftab234.yakitate.ui.scanner

import com.aftab234.yakitate.ui.components.AiErrorText
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.rememberCoroutineScope
import com.aftab234.yakitate.domain.nutrition.LogMoment
import android.app.Activity
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aftab234.yakitate.R
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.vision.MultiProviderPlateVisionClient
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.ocr.TextElementBox
import com.aftab234.yakitate.domain.wellness.DishGuess
import com.aftab234.yakitate.domain.wellness.PreviousFoodMatch
import com.aftab234.yakitate.ui.LabelVerificationContext
import com.aftab234.yakitate.ui.ScanMode
import com.aftab234.yakitate.ui.components.QuickLogFoodDialog
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import com.aftab234.yakitate.ui.theme.BakeryGold
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(
    scanMode: ScanMode,
    pendingBarcodeForOcr: String?,
    pendingFoodForOcr: FoodItemEntity? = null,
    barcodeBusy: Boolean,
    scannedFoodForLog: Pair<FoodItemEntity, Boolean>?,
    missingBarcodePrompt: String?,
    labelVerification: LabelVerificationContext?,
    plateBusy: Boolean,
    plateResult: PlateVisionResult?,
    plateError: String?,
    lastPlateJpeg: ByteArray?,
    previousFoods: List<PreviousFoodMatch>,
    referenceFoods: List<FoodItemEntity>,
    recipes: List<RecipeWithIngredients> = emptyList(),
    hasReadyVisionProvider: Boolean,
    defaultMealSlot: MealSlot,
    onSelectScanMode: (ScanMode) -> Unit,
    onBarcodeDetected: (String) -> Unit,
    onDismissBarcodeDialogs: () -> Unit,
    onLogScannedFood: (FoodItemEntity, Double, MealSlot, String, LogMoment) -> Unit,
    onStartLabelVerifyForExisting: (FoodItemEntity) -> Unit,
    onSwitchToOcrForMissingBarcode: (String) -> Unit,
    onOpenBlankLabelVerify: (String?) -> Unit,
    onClearPendingOcr: () -> Unit = {},
    onProcessOcrBoxes: (List<TextElementBox>, ByteArray?) -> Unit,
    labelAiBusy: Boolean = false,
    labelAiError: String? = null,
    autoAiLabelReading: Boolean = false,
    onReadLabelWithAi: () -> Unit = {},
    onAutoAiLabelReadingChange: (Boolean) -> Unit = {},
    onDismissLabelVerification: () -> Unit,
    onSaveVerifiedLabel: (FoodItemEntity, Double?, MealSlot, LogMoment) -> Unit,
    onSaveFood: (FoodItemEntity) -> Unit = {},
    onAnalyzePlateBytes: (ByteArray, String, Boolean) -> Unit,
    onDismissPlateDialogs: () -> Unit,
    onLogPlateItems: (List<PlateEstimateItem>, MealSlot, Boolean, String?, LogMoment) -> Unit,
    onAskAiExtrapolate: suspend (String, MajorNutrientsPer100g, Set<MajorNutrientKey>) -> Result<ExtrapolationProposal>,
    onAskAiInferDish: (suspend (String) -> Result<List<DishGuess>>)? = null,
    onLogDishGuess: (DishGuess, Double, MealSlot, LogMoment) -> Unit = { _, _, _, _ -> },
    onOpenVisionSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val s = LocalAppStrings.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var ocrBusy by remember { mutableStateOf(false) }
    var plateCapturing by remember { mutableStateOf(false) }
    var localOcrMessage by remember { mutableStateOf<String?>(null) }
    var manualBarcodeInput by remember { mutableStateOf("") }
    var showManualBarcodeDialog by remember { mutableStateOf(false) }
    var plateNoteText by remember { mutableStateOf("") }
    var separateCrossCheck by remember { mutableStateOf(false) }
    var dishGuesserInitialText by remember { mutableStateOf<String?>(null) }

    val voicePlateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                plateNoteText = if (plateNoteText.isBlank()) spoken else "$plateNoteText, $spoken"
            }
        }
    }

    val platePreviewBitmap = remember(lastPlateJpeg) {
        lastPlateJpeg?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val textRecognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val labelScope = rememberCoroutineScope()

    /** Hands offline OCR's text to the verify sheet with the photo, so an AI can read the same label. */
    fun deliverLabelOcr(boxes: List<TextElementBox>, photo: Bitmap) {
        labelScope.launch {
            val jpeg = withContext(Dispatchers.Default) {
                runCatching {
                    MultiProviderPlateVisionClient.compressBitmapForVision(photo, maxEdgePx = 2000, quality = 90)
                }.getOrNull()
            }
            onProcessOcrBoxes(boxes, jpeg)
        }
    }
    val barcodeScanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_EAN_13,
                    Barcode.FORMAT_EAN_8,
                    Barcode.FORMAT_UPC_A,
                    Barcode.FORMAT_UPC_E
                )
                .build()
        )
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
            textRecognizer.close()
            barcodeScanner.close()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bitmap = decodeBitmapFromUri(context, uri)
        if (bitmap == null) {
            localOcrMessage = "Could not load selected image."
            return@rememberLauncherForActivityResult
        }
        when (scanMode) {
            ScanMode.BARCODE -> {
                val inputImage = InputImage.fromBitmap(bitmap, 0)
                barcodeScanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        val code = barcodes.firstOrNull()?.rawValue
                        if (!code.isNullOrBlank()) onBarcodeDetected(code)
                        else localOcrMessage = "No barcode found in selected photo."
                    }
            }
            ScanMode.LABEL_OCR -> {
                ocrBusy = true
                runMlKitOcrOnBitmap(
                    bitmap = bitmap,
                    recognizer = textRecognizer,
                    onResult = { boxes ->
                        ocrBusy = false
                        if (boxes.isEmpty()) localOcrMessage = "No nutrition text detected."
                        else deliverLabelOcr(boxes, bitmap)
                    },
                    onError = { err ->
                        ocrBusy = false
                        localOcrMessage = err
                    }
                )
            }
            ScanMode.PLATE_AI -> {
                val jpegBytes = MultiProviderPlateVisionClient.compressBitmapForVision(bitmap)
                onAnalyzePlateBytes(jpegBytes, plateNoteText, separateCrossCheck)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top mode selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScanMode.entries.forEach { mode ->
                FilterChip(
                    selected = scanMode == mode,
                    onClick = { onSelectScanMode(mode) },
                    label = { Text(mode.localizedLabel(s)) }
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = {
                    val next = !torchEnabled
                    torchEnabled = next
                    cameraRef?.cameraControl?.enableTorch(next)
                }
            ) {
                Icon(
                    if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    contentDescription = "Toggle flash"
                )
            }
        }

        if ((pendingFoodForOcr != null || pendingBarcodeForOcr != null) && scanMode == ScanMode.LABEL_OCR) {
            val bannerText = when {
                pendingFoodForOcr != null && s.isItalian ->
                    "Inquadra la tabella nutrizionale di ${pendingFoodForOcr.name} e tocca ${s.captureLabelBtn} (o ${s.manualBtn})"
                pendingFoodForOcr != null ->
                    "Point camera at nutrition label for ${pendingFoodForOcr.name} and tap ${s.captureLabelBtn} (or ${s.manualBtn})"
                s.isItalian ->
                    "Inquadra la tabella nutrizionale per il codice $pendingBarcodeForOcr e tocca ${s.captureLabelBtn}"
                else ->
                    "Point camera at nutrition label for barcode $pendingBarcodeForOcr and tap ${s.captureLabelBtn}"
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        bannerText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClearPendingOcr,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = s.close,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Camera preview or permission prompt
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF1A1410))
        ) {
            if (hasCameraPermission) {
                val lastDetectedMs = remember { mutableLongStateOf(0L) }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                    },
                    update = { previewView ->
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val capture = ImageCapture.Builder()
                                // Full-quality stills keep the small decimal commas on labels legible for OCR.
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                .build()
                            imageCapture = capture

                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()

                            if (scanMode == ScanMode.BARCODE) {
                                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                    processBarcodeFrame(
                                        imageProxy = imageProxy,
                                        scanner = barcodeScanner,
                                        lastDetectedMs = lastDetectedMs,
                                        onDetected = { code ->
                                            ContextCompat.getMainExecutor(context).execute {
                                                onBarcodeDetected(code)
                                            }
                                        }
                                    )
                                }
                            } else {
                                analysis.clearAnalyzer()
                            }

                            runCatching {
                                cameraProvider.unbindAll()
                                val cam = cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    capture,
                                    analysis
                                )
                                cameraRef = cam
                                cam.cameraControl.enableTorch(torchEnabled)
                            }
                        }, ContextCompat.getMainExecutor(context))
                    }
                )

                // Warm golden bakery corner viewfinder brackets
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val boxW = size.width * 0.72f
                    val boxH = if (scanMode == ScanMode.BARCODE) size.height * 0.34f else size.height * 0.56f
                    val left = (size.width - boxW) / 2f
                    val top = (size.height - boxH) / 2f
                    val right = left + boxW
                    val bottom = top + boxH
                    val arm = 28.dp.toPx()
                    val stroke = 3.5.dp.toPx()
                    val col = BakeryGold.copy(alpha = 0.9f)

                    drawLine(col, Offset(left, top), Offset(left + arm, top), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(col, Offset(left, top), Offset(left, top + arm), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(col, Offset(right - arm, top), Offset(right, top), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(col, Offset(right, top), Offset(right, top + arm), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(col, Offset(left, bottom), Offset(left + arm, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(col, Offset(left, bottom - arm), Offset(left, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(col, Offset(right - arm, bottom), Offset(right, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(col, Offset(right, bottom - arm), Offset(right, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mascot_scanner_plate),
                        contentDescription = "Yakitate Chef Mascot",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(144.dp)
                    )
                    Text(
                        s.cameraPermissionNeeded,
                        color = Color(0xFFFFF5E8)
                    )
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text(s.grantCameraPermission)
                    }
                }
            }

            if (barcodeBusy || ocrBusy || plateCapturing || plateBusy) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        if (plateBusy && platePreviewBitmap != null) {
                            Image(
                                bitmap = platePreviewBitmap,
                                contentDescription = "Captured plate photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(136.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                            )
                        }
                        CircularProgressIndicator(color = Color.White)
                        Text(
                            when {
                                plateCapturing -> s.capturingPlate
                                plateBusy -> {
                                    val kb = ((lastPlateJpeg?.size ?: 0) / 1024).coerceAtLeast(1)
                                    if (s.isItalian) "Invio foto ($kb KB) a Vision AI..."
                                    else "Sending captured photo ($kb KB) to Vision AI..."
                                }
                                ocrBusy -> s.readingLabelOffline
                                else -> s.lookingUpBarcode
                            },
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Bottom controls bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (scanMode == ScanMode.PLATE_AI && !hasReadyVisionProvider) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.mascot_scanner_plate),
                            contentDescription = "Plate AI Mascot",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(50.dp)
                        )
                        Text(
                            "Add a free BYOK API key (OpenRouter, Cloudflare, or Groq) in Settings to scan restaurant plates.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onOpenVisionSettings) {
                            Icon(Icons.Default.Settings, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Keys")
                        }
                    }
                }
            }

            if (scanMode == ScanMode.PLATE_AI) {
                OutlinedTextField(
                    value = plateNoteText,
                    onValueChange = { plateNoteText = it },
                    label = {
                        Text(
                            if (s.isItalian) {
                                "Descrivi il piatto (opzionale — migliora precisione)"
                            } else {
                                "Describe dish in words (optional — boosts accuracy)"
                            }
                        )
                    },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                }
                                runCatching { voicePlateLauncher.launch(intent) }
                            }
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = "Voice note")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (plateNoteText.isNotBlank()) {
                    FilterChip(
                        selected = separateCrossCheck,
                        onClick = { separateCrossCheck = !separateCrossCheck },
                        label = {
                            Text(
                                if (s.isItalian) {
                                    "Doppio riscontro AI separato (2 chiamate)"
                                } else {
                                    "Cross-check Photo vs Text separately (2× AI)"
                                }
                            )
                        }
                    )
                }
            }

            if (scanMode == ScanMode.LABEL_OCR) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { galleryLauncher.launch("image/*") }) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(s.galleryBtn)
                        }
                        Button(
                            enabled = !ocrBusy,
                            onClick = {
                                val cap = imageCapture ?: return@Button
                                ocrBusy = true
                                cap.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val bmp = imageProxyToRotatedBitmap(image)
                                            image.close()
                                            if (bmp == null) {
                                                ocrBusy = false
                                                localOcrMessage = "Capture failed."
                                                return
                                            }
                                            runMlKitOcrOnBitmap(
                                                bitmap = bmp,
                                                recognizer = textRecognizer,
                                                onResult = { boxes ->
                                                    ocrBusy = false
                                                    if (boxes.isEmpty()) localOcrMessage = "No text found. Try closer."
                                                    else deliverLabelOcr(boxes, bmp)
                                                },
                                                onError = { err ->
                                                    ocrBusy = false
                                                    localOcrMessage = err
                                                }
                                            )
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            ocrBusy = false
                                            localOcrMessage = exception.message
                                        }
                                    }
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(s.captureLabelBtn)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onOpenBlankLabelVerify(pendingBarcodeForOcr) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.manualBtn)
                        }
                        OutlinedButton(
                            enabled = !ocrBusy,
                            onClick = {
                                val cap = imageCapture
                                if (cap == null) {
                                    dishGuesserInitialText = ""
                                    return@OutlinedButton
                                }
                                ocrBusy = true
                                cap.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val bmp = imageProxyToRotatedBitmap(image)
                                            image.close()
                                            if (bmp == null) {
                                                ocrBusy = false
                                                dishGuesserInitialText = ""
                                                return
                                            }
                                            runMlKitOcrOnBitmap(
                                                bitmap = bmp,
                                                recognizer = textRecognizer,
                                                onResult = { boxes ->
                                                    ocrBusy = false
                                                    dishGuesserInitialText = boxes.joinToString(" ") { it.text }
                                                },
                                                onError = {
                                                    ocrBusy = false
                                                    dishGuesserInitialText = ""
                                                }
                                            )
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            ocrBusy = false
                                            dishGuesserInitialText = ""
                                        }
                                    }
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (s.isItalian) "Indovina" else "Guess Dish")
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = { galleryLauncher.launch("image/*") }) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(s.galleryBtn)
                    }

                    when (scanMode) {
                        ScanMode.BARCODE -> {
                            FilledTonalButton(
                                onClick = { showManualBarcodeDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(s.enterBarcodeBtn)
                            }
                        }

                        ScanMode.LABEL_OCR -> Unit

                        ScanMode.PLATE_AI -> {
                            Button(
                                enabled = !plateBusy && !plateCapturing,
                                onClick = {
                                    val cap = imageCapture ?: return@Button
                                    plateCapturing = true
                                    cap.takePicture(
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageCapturedCallback() {
                                            override fun onCaptureSuccess(image: ImageProxy) {
                                                val bmp = imageProxyToRotatedBitmap(image)
                                                image.close()
                                                plateCapturing = false
                                                if (bmp != null) {
                                                    val bytes = MultiProviderPlateVisionClient.compressBitmapForVision(bmp)
                                                    onAnalyzePlateBytes(bytes, plateNoteText, separateCrossCheck)
                                                } else {
                                                    localOcrMessage = "Could not capture plate photo. Please try again."
                                                }
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                plateCapturing = false
                                                localOcrMessage = exception.message ?: "Plate capture failed."
                                            }
                                        }
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(s.scanPlateBtn)
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs & Sheets
    scannedFoodForLog?.let { (food, fromCache) ->
        val badge = when {
            food.isVerifiedPantry -> "Verified Pantry"
            fromCache -> "Local Cache (${food.source})"
            else -> "Open Food Facts Live"
        }
        QuickLogFoodDialog(
            food = food,
            initialMealSlot = defaultMealSlot,
            badgeLabel = badge,
            referenceFoods = referenceFoods,
            hasReadyAiProvider = hasReadyVisionProvider,
            onAskAiExtrapolate = onAskAiExtrapolate,
            onDismiss = onDismissBarcodeDialogs,
            onVerifyLabel = { onStartLabelVerifyForExisting(food) },
            onUpdateDefaultServing = onSaveFood,
            onConfirmLog = { updatedFood, grams, slot, at ->
                onLogScannedFood(updatedFood, grams, slot, "BARCODE", at)
            }
        )
    }

    missingBarcodePrompt?.let { missingCode ->
        AlertDialog(
            onDismissRequest = onDismissBarcodeDialogs,
            title = { Text(s.barcodeNotFoundTitle) },
            text = {
                Text("Barcode $missingCode wasn't in your local DB or Open Food Facts. Scan the nutrition label with offline OCR to add it permanently to your Verified Pantry!")
            },
            confirmButton = {
                Button(onClick = { onSwitchToOcrForMissingBarcode(missingCode) }) {
                    Text(s.scanNutritionLabelBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { onOpenBlankLabelVerify(missingCode) }) {
                    Text(s.enterManuallyBtn)
                }
            }
        )
    }

    labelVerification?.let { ctx ->
        LabelVerifyDialog(
            context = ctx,
            defaultMealSlot = defaultMealSlot,
            referenceFoods = referenceFoods,
            hasReadyAiProvider = hasReadyVisionProvider,
            onAskAiExtrapolate = onAskAiExtrapolate,
            aiBusy = labelAiBusy,
            aiError = labelAiError,
            autoAi = autoAiLabelReading,
            onReadWithAi = onReadLabelWithAi,
            onAutoAiChange = onAutoAiLabelReadingChange,
            onOpenAiSettings = onOpenVisionSettings,
            onDismiss = onDismissLabelVerification,
            onSave = onSaveVerifiedLabel
        )
    }

    plateResult?.let { result ->
        PlateResultDialog(
            result = result,
            defaultMealSlot = defaultMealSlot,
            capturedPreview = platePreviewBitmap,
            previousFoods = previousFoods,
            referenceFoods = referenceFoods,
            recipes = recipes,
            hasReadyAiProvider = hasReadyVisionProvider,
            onAskAiExtrapolate = onAskAiExtrapolate,
            onDismiss = onDismissPlateDialogs,
            onConfirmLog = onLogPlateItems
        )
    }

    dishGuesserInitialText?.let { rawIngredients ->
        IngredientDishGuesserDialog(
            initialIngredientsText = rawIngredients,
            defaultMealSlot = defaultMealSlot,
            referenceFoods = referenceFoods,
            recipes = recipes,
            hasReadyAiProvider = hasReadyVisionProvider,
            onAskAiInfer = onAskAiInferDish,
            onDismiss = { dishGuesserInitialText = null },
            onLogGuess = { guess, grams, slot, at ->
                dishGuesserInitialText = null
                onLogDishGuess(guess, grams, slot, at)
            }
        )
    }

    plateError?.let { err ->
        AlertDialog(
            onDismissRequest = onDismissPlateDialogs,
            title = { Text(s.plateVisionErrorTitle) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    platePreviewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = "Captured plate photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Text(
                            if (s.isItalian) "Foto acquisita inviata al provider" else "Captured photo sent to provider",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AiErrorText(err)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onDismissPlateDialogs()
                    onOpenVisionSettings()
                }) {
                    Text(s.openAiSettingsBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissPlateDialogs) { Text(s.close) }
            }
        )
    }

    localOcrMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { localOcrMessage = null },
            title = { Text("Scanner Notice") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { localOcrMessage = null }) { Text("OK") }
            }
        )
    }

    if (showManualBarcodeDialog) {
        AlertDialog(
            onDismissRequest = { showManualBarcodeDialog = false },
            title = { Text("Enter Barcode") },
            text = {
                OutlinedTextField(
                    value = manualBarcodeInput,
                    onValueChange = { manualBarcodeInput = it },
                    label = { Text("EAN-13 / UPC-A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val code = manualBarcodeInput.trim()
                    showManualBarcodeDialog = false
                    if (code.isNotEmpty()) onBarcodeDetected(code)
                }) {
                    Text("Lookup")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualBarcodeDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalGetImage::class)
private fun processBarcodeFrame(
    imageProxy: ImageProxy,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    lastDetectedMs: androidx.compose.runtime.MutableLongState,
    onDetected: (String) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }
    val now = System.currentTimeMillis()
    if (now - lastDetectedMs.longValue < 1200L) {
        imageProxy.close()
        return
    }
    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
    scanner.process(inputImage)
        .addOnSuccessListener { barcodes ->
            val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
            if (raw != null) {
                lastDetectedMs.longValue = System.currentTimeMillis()
                onDetected(raw)
            }
        }
        .addOnCompleteListener {
            imageProxy.close()
        }
}

private fun runMlKitOcrOnBitmap(
    bitmap: Bitmap,
    recognizer: com.google.mlkit.vision.text.TextRecognizer,
    onResult: (List<TextElementBox>) -> Unit,
    onError: (String) -> Unit
) {
    val inputImage = InputImage.fromBitmap(bitmap, 0)
    recognizer.process(inputImage)
        .addOnSuccessListener { visionText ->
            val boxes = mutableListOf<TextElementBox>()
            for (block in visionText.textBlocks) {
                for (line in block.lines) {
                    for (element in line.elements) {
                        val rect = element.boundingBox ?: continue
                        boxes.add(
                            TextElementBox(
                                text = element.text,
                                left = rect.left.toFloat(),
                                top = rect.top.toFloat(),
                                right = rect.right.toFloat(),
                                bottom = rect.bottom.toFloat()
                            )
                        )
                    }
                }
            }
            onResult(boxes)
        }
        .addOnFailureListener { exc ->
            onError(exc.message ?: "OCR failed")
        }
}

private fun imageProxyToRotatedBitmap(imageProxy: ImageProxy): Bitmap? {
    val buffer = imageProxy.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rotation = imageProxy.imageInfo.rotationDegrees
    if (rotation == 0) return raw
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
        if (it !== raw) raw.recycle()
    }
}

@Suppress("DEPRECATION")
private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    }.getOrNull()
}
