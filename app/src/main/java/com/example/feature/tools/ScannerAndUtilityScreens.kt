package com.example.feature.tools

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.core.MainViewModel
import com.example.core.model.PdfMetadataInfo
import com.example.core.model.PdfToolId
import com.example.core.model.ScanFilterMode
import com.example.core.pdf.OcrEngine
import com.example.core.pdf.OcrScript
import com.example.core.pdf.PdfEngine
import com.example.core.pdf.PdfImageEngine
import com.example.core.storage.LocalStorageManager
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ScannerOcrScreen(
    vm: MainViewModel,
    initialMode: PdfToolId = PdfToolId.SCAN,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lc = LocalLuxuryColors.current
    val scope = rememberCoroutineScope()
    val state by vm.toolState.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasCameraPermission = it
    }

    var useCameraLive by remember { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var rawBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var backBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var filterMode by remember { mutableStateOf(ScanFilterMode.ENHANCED) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var ocrScript by remember { mutableStateOf(OcrScript.LATIN) }
    var ocrText by remember { mutableStateOf("") }
    var runningOcr by remember { mutableStateOf(false) }

    val filteredPreview = remember(rawBitmap, filterMode, brightness, contrast) {
        rawBitmap?.let { PdfImageEngine.applyScanFilter(it, filterMode, brightness, contrast) }
    }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            rawBitmap = runCatching { PdfImageEngine.decodeSampledBitmap(context, uri, 1600) }.getOrNull()
            ocrText = ""
        }
    }
    val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            backBitmap = runCatching { PdfImageEngine.decodeSampledBitmap(context, uri, 1200) }.getOrNull()
        }
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        state.result?.let { r -> if (uri != null) runCatching { LocalStorageManager.saveFileToSafUri(context, File(r.outputFilePath), uri) } }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar(
            title = when (initialMode) {
                PdfToolId.OCR_TEXT -> "On-Device OCR"
                PdfToolId.ID_PASSPORT -> "Passport & ID Card PDF"
                else -> "Document Scanner & OCR"
            },
            subtitle = "CameraX capture, filters & offline text extraction",
            onBack = { vm.resetToolState(); onBack() }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (hasCameraPermission) useCameraLive = !useCameraLive
                        else permLauncher.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("scan_camera_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                        contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                    )
                ) {
                    Icon(Icons.Filled.CameraAlt, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (useCameraLive) "Hide Camera" else "Camera Scan")
                }
                OutlinedButton(
                    onClick = {
                        useCameraLive = false
                        galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("scan_gallery_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Gallery")
                }
            }

            if (useCameraLive && hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(androidx.compose.ui.graphics.Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val future = ProcessCameraProvider.getInstance(ctx)
                            future.addListener({
                                val provider = future.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val cap = ImageCapture.Builder().build()
                                imageCapture = cap
                                runCatching {
                                    provider.unbindAll()
                                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, cap)
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    Button(
                        onClick = {
                            val cap = imageCapture ?: return@Button
                            val tmp = File(context.cacheDir, "scan_${System.currentTimeMillis()}.jpg")
                            val out = ImageCapture.OutputFileOptions.Builder(tmp).build()
                            cap.takePicture(out, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    rawBitmap = runCatching {
                                        android.graphics.BitmapFactory.decodeFile(tmp.absolutePath)
                                    }.getOrNull()
                                    useCameraLive = false
                                }
                                override fun onError(exception: ImageCaptureException) {
                                    vm.showToast("Capture failed: ${exception.message}")
                                }
                            })
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
                    ) {
                        Icon(Icons.Filled.Camera, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Capture Page")
                    }
                }
            }

            filteredPreview?.let { bmp ->
                LuxuryCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp)) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Scanned preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        ScanFilterMode.entries.forEach { mode ->
                            FilterChip(selected = filterMode == mode, onClick = { filterMode = mode }, label = { Text(mode.label, maxLines = 1) }, modifier = Modifier.weight(1f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { rawBitmap = rawBitmap?.let { PdfImageEngine.rotateBitmap(it, 90f) } }) {
                            Icon(Icons.Filled.RotateRight, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Rotate 90°")
                        }
                    }
                    Text("Brightness: ${brightness.toInt()}", style = MaterialTheme.typography.labelSmall, color = lc.primaryHeading)
                    Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -60f..60f)
                    Text("Contrast: ${"%.2f".format(contrast)}", style = MaterialTheme.typography.labelSmall, color = lc.primaryHeading)
                    Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.6f..1.8f)
                }

                // Export Buttons
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            vm.runPdfOperation(PdfToolId.SCAN, "scan_doc", "Saving scanned PDF...") {
                                PdfImageEngine.bitmapsToPdf(listOf(bmp), LocalStorageManager.getPdfsDir(context), "scanned_${System.currentTimeMillis()}.pdf")
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Save A4 PDF") }
                    OutlinedButton(
                        onClick = {
                            vm.runPdfOperation(PdfToolId.ID_PASSPORT, "passport_photo", "Generating passport sheet...") {
                                PdfImageEngine.createPassportSheetPdf(bmp, LocalStorageManager.getPdfsDir(context), 8)
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Passport ×8") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { backPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text(if (backBitmap == null) "ID Back Image" else "ID Back ✓") }
                    OutlinedButton(
                        onClick = {
                            vm.runPdfOperation(PdfToolId.ID_PASSPORT, "id_card", "Building ID PDF...") {
                                PdfImageEngine.createIdCardPdf(bmp, backBitmap, LocalStorageManager.getPdfsDir(context))
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("ID Card A4") }
                }

                // Offline OCR Section
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("On-Device OCR Text Extraction", style = MaterialTheme.typography.titleSmall, color = lc.primaryHeading)
                    Text("Bundled offline ML Kit models: Latin (English) & Devanagari (Hindi/Indic). Complex Bengali cursive glyphs may have reduced accuracy.", style = MaterialTheme.typography.labelSmall, color = lc.secondaryText)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OcrScript.entries.forEach { sc ->
                            FilterChip(selected = ocrScript == sc, onClick = { ocrScript = sc }, label = { Text(sc.label) })
                        }
                    }
                    Button(
                        onClick = {
                            runningOcr = true
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.Default) { OcrEngine.recognizeText(bmp, ocrScript) }
                                }.onSuccess { ocrText = it.ifBlank { "(No text detected)" } }
                                    .onFailure { ocrText = "OCR error: ${it.localizedMessage}" }
                                runningOcr = false
                            }
                        },
                        enabled = !runningOcr,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        if (runningOcr) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Extract Text Offline")
                    }
                    if (ocrText.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = ocrText, onValueChange = { ocrText = it }, minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("OCR Text", ocrText))
                                vm.showToast("Copied text to clipboard!")
                            }) { Text("Copy Text") }
                            TextButton(onClick = {
                                vm.runPdfOperation(PdfToolId.TEXT_TO_PDF, "ocr_text", "Saving OCR PDF...") {
                                    PdfEngine.textToPdf(ocrText, LocalStorageManager.getPdfsDir(context), "ocr_${System.currentTimeMillis()}.pdf")
                                }
                            }) { Text("Save as PDF") }
                        }
                    }
                }
            }

            state.error?.let { Text(it, color = StatError, style = MaterialTheme.typography.bodySmall) }
            state.result?.let { res ->
                OperationResultCard(
                    result = res,
                    onSaveAs = { saveLauncher.launch(res.outputFileName) },
                    onShare = { LocalStorageManager.shareFile(context, File(res.outputFilePath)) },
                    onPrint = { LocalStorageManager.printPdf(context, File(res.outputFilePath)) }
                )
            }
        }
    }
}

@Composable
fun UtilityToolScreen(
    vm: MainViewModel,
    toolId: PdfToolId,
    initialFile: File? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()

    var selectedFile by remember { mutableStateOf(initialFile) }
    var textInput by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("document_${System.currentTimeMillis()}.pdf") }
    var isHtml by remember { mutableStateOf(false) }
    var extractedText by remember { mutableStateOf("") }
    var metaInfo by remember { mutableStateOf<PdfMetadataInfo?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editAuthor by remember { mutableStateOf("") }
    var editSubject by remember { mutableStateOf("") }
    var editKeywords by remember { mutableStateOf("") }
    val batchFiles = remember { mutableStateListOf<File>() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { LocalStorageManager.copyUriToInternalFile(context, uri) }
                .onSuccess { f ->
                    selectedFile = f
                    vm.resetToolState()
                }
        }
    }
    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { LocalStorageManager.copyUriToInternalFile(context, uri) }
                .onSuccess { batchFiles.add(it) }
        }
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        state.result?.let { r -> if (uri != null) runCatching { LocalStorageManager.saveFileToSafUri(context, File(r.outputFilePath), uri) } }
    }

    LaunchedEffect(selectedFile, toolId) {
        val f = selectedFile ?: return@LaunchedEffect
        if (toolId == PdfToolId.METADATA) {
            val info = withContext(Dispatchers.IO) { PdfEngine.inspectMetadata(f) }
            metaInfo = info
            editTitle = info.title
            editAuthor = info.author
            editSubject = info.subject
            editKeywords = info.keywords
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar(toolId.title, toolId.subtitle, { vm.resetToolState(); onBack() })
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (toolId) {
                PdfToolId.TEXT_TO_PDF -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !isHtml, onClick = { isHtml = false }, label = { Text("Plain Text") })
                        FilterChip(selected = isHtml, onClick = { isHtml = true }, label = { Text("HTML Markup") })
                    }
                    OutlinedTextField(fileName, { fileName = it }, label = { Text("Output PDF name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        label = { Text(if (isHtml) "Paste HTML content" else "Type or paste text") },
                        minLines = 7,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            vm.runPdfOperation(toolId, fileName, "Creating PDF...") {
                                PdfEngine.textToPdf(textInput, LocalStorageManager.getPdfsDir(context), fileName, isHtml)
                            }
                        },
                        enabled = textInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("Convert to PDF") }
                }

                PdfToolId.OFFICE_CONVERT -> {
                    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Office Format Conversion Notice", style = MaterialTheme.typography.titleMedium, color = lc.goldAccent)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Full fidelity DOCX, XLSX, and PPTX layout conversion requires LibreOffice or a server-side conversion engine not bundled inside an offline mobile APK. Rather than producing broken layouts or pretending scanned PDFs convert perfectly to Word, use PDF to TXT to extract editable text, or export Office documents to PDF first and process them with all 24+ tools here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = lc.primaryHeading
                        )
                    }
                }

                PdfToolId.BATCH_PROCESS -> {
                    Button(
                        onClick = { multiPicker.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Filled.Layers, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Select Multiple PDFs (${batchFiles.size})")
                    }
                    batchFiles.forEach { Text("• ${it.name} (${LocalStorageManager.formatBytes(it.length())})", color = lc.secondaryText, style = MaterialTheme.typography.bodySmall) }
                    Button(
                        onClick = {
                            val list = batchFiles.toList()
                            vm.runPdfOperation(toolId, "${list.size} PDFs", "Batch compressing...") { onProg ->
                                var totalOrig = 0L
                                var totalOut = 0L
                                var totalPages = 0
                                val outs = mutableListOf<String>()
                                list.forEachIndexed { idx, f ->
                                    onProg((idx + 1f) / list.size)
                                    val r = PdfEngine.compressPdf(f, LocalStorageManager.getPdfsDir(context), null, 65, 1.2f, false)
                                    totalOrig += r.originalSizeBytes
                                    totalOut += r.outputSizeBytes
                                    totalPages += r.pageCount
                                    outs.add(r.outputFilePath)
                                }
                                com.example.core.model.PdfOperationResult(
                                    outputFilePath = outs.first(),
                                    outputFileName = "${outs.size} batch PDFs compressed",
                                    originalSizeBytes = totalOrig,
                                    outputSizeBytes = totalOut,
                                    pageCount = totalPages,
                                    note = "Processed ${outs.size} PDFs safely without modifying originals.",
                                    outputFiles = outs
                                )
                            }
                        },
                        enabled = batchFiles.isNotEmpty() && !state.isRunning,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("Batch Compress All") }
                }

                else -> {
                    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        if (selectedFile == null) {
                            Button(
                                onClick = { picker.launch(arrayOf("application/pdf")) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            ) {
                                Icon(Icons.Filled.UploadFile, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Select PDF File")
                            }
                        } else {
                            SelectedFilePill(selectedFile!!.name, selectedFile!!.length()) {
                                selectedFile = null; metaInfo = null; extractedText = ""; vm.resetToolState()
                            }
                        }
                    }

                    if (toolId == PdfToolId.METADATA && metaInfo != null) {
                        val m = metaInfo!!
                        LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                            Text("PDF Version: ${m.pdfVersion} • Pages: ${m.pageCount} • Size: ${LocalStorageManager.formatBytes(m.fileSizeBytes)}", style = MaterialTheme.typography.labelLarge, color = lc.goldAccent)
                            Text("Encrypted: ${if (m.isEncrypted) "Yes" else "No"}", style = MaterialTheme.typography.bodySmall, color = lc.secondaryText)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(editTitle, { editTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(editAuthor, { editAuthor = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(editSubject, { editSubject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(editKeywords, { editKeywords = it }, label = { Text("Keywords") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    val f = selectedFile ?: return@Button
                                    vm.runPdfOperation(toolId, f.name, "Updating metadata...") {
                                        PdfEngine.editMetadata(f, LocalStorageManager.getPdfsDir(context), editTitle, editAuthor, editSubject, editKeywords)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text("Save Metadata Copy") }
                        }
                    } else if (toolId == PdfToolId.PDF_TO_TEXT && selectedFile != null) {
                        Button(
                            onClick = {
                                val f = selectedFile ?: return@Button
                                vm.runPdfOperation(toolId, f.name, "Extracting text...") {
                                    val txt = PdfEngine.extractText(f)
                                    extractedText = txt.ifBlank { "(No embedded text found — use Scanner OCR for scanned PDFs.)" }
                                    val outTxt = LocalStorageManager.uniqueFile(LocalStorageManager.getExportsDir(context), "${f.nameWithoutExtension}.txt")
                                    outTxt.writeText(extractedText)
                                    com.example.core.model.PdfOperationResult(
                                        outputFilePath = outTxt.absolutePath,
                                        outputFileName = outTxt.name,
                                        originalSizeBytes = f.length(),
                                        outputSizeBytes = outTxt.length(),
                                        pageCount = PdfEngine.getPageCount(f),
                                        note = "Extracted ${extractedText.length} character(s)."
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) { Text("Extract Text to TXT") }
                        if (extractedText.isNotBlank()) {
                            OutlinedTextField(extractedText, {}, readOnly = true, minLines = 6, maxLines = 12, modifier = Modifier.fillMaxWidth())
                        }
                    } else if (toolId == PdfToolId.EXTRACT_IMAGES && selectedFile != null) {
                        Button(
                            onClick = {
                                val f = selectedFile ?: return@Button
                                vm.runPdfOperation(toolId, f.name, "Extracting embedded images...") {
                                    PdfEngine.extractImagesFromPdf(f, LocalStorageManager.getExportsDir(context))
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) { Text("Extract Embedded Images") }
                    } else if (toolId == PdfToolId.REPAIR && selectedFile != null) {
                        Button(
                            onClick = {
                                val f = selectedFile ?: return@Button
                                vm.runPdfOperation(toolId, f.name, "Rebuilding PDF...") {
                                    PdfEngine.repairPdf(f, LocalStorageManager.getPdfsDir(context))
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) { Text("Attempt PDF Repair") }
                    }
                }
            }

            if (state.isRunning) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.error?.let { Text(it, color = StatError, style = MaterialTheme.typography.bodySmall) }
            state.result?.let { res ->
                OperationResultCard(
                    result = res,
                    onSaveAs = { saveLauncher.launch(File(res.outputFilePath).name) },
                    onShare = { LocalStorageManager.shareFile(context, File(res.outputFilePath)) },
                    onPrint = {
                        if (res.outputFilePath.endsWith(".pdf", true)) {
                            LocalStorageManager.printPdf(context, File(res.outputFilePath))
                        }
                    }
                )
            }
        }
    }
}
