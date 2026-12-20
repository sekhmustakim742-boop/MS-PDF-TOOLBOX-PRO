package com.example.feature.tools

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.MainViewModel
import com.example.core.model.ImageExportFormat
import com.example.core.model.PageSizePreset
import com.example.core.model.PdfToolId
import com.example.core.pdf.PdfEngine
import com.example.core.pdf.PdfImageEngine
import com.example.core.storage.LocalStorageManager
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ImageToPdfScreen(vm: MainViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()

    val selectedUris = remember { mutableStateListOf<Uri>() }
    var preset by remember { mutableStateOf(PageSizePreset.A4) }
    var quality by remember { mutableFloatStateOf(88f) }
    var outputName by remember { mutableStateOf("images_to_pdf.pdf") }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        selectedUris.addAll(uris)
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val res = state.result
        if (uri != null && res != null) {
            runCatching { LocalStorageManager.saveFileToSafUri(context, File(res.outputFilePath), uri) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar("Image to PDF", "JPG, PNG, WebP images via Photo Picker", { vm.resetToolState(); onBack() })
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("img2pdf_pick_images"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                    contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, null)
                Spacer(Modifier.width(8.dp))
                Text("Select Images (${selectedUris.size} chosen)")
            }

            if (selectedUris.isNotEmpty()) {
                TextButton(onClick = { selectedUris.clear() }) { Text("Clear selection", color = StatError) }
            }

            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = outputName,
                    onValueChange = { outputName = it },
                    label = { Text("Output PDF name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(PageSizePreset.A4, PageSizePreset.A3, PageSizePreset.A5, PageSizePreset.LETTER).forEach { p ->
                        FilterChip(selected = preset == p, onClick = { preset = p }, label = { Text(p.label) }, modifier = Modifier.weight(1f))
                    }
                }
                Text("JPEG Quality: ${quality.roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = lc.primaryHeading)
                Slider(value = quality, onValueChange = { quality = it }, valueRange = 30f..100f)
            }

            if (state.isRunning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Button(
                    onClick = {
                        vm.runPdfOperation(PdfToolId.IMAGE_TO_PDF, "${selectedUris.size} image(s)", "Building PDF...") {
                            PdfImageEngine.imagesToPdf(
                                context = context,
                                imageUris = selectedUris.toList(),
                                outputDir = LocalStorageManager.getPdfsDir(context),
                                outputName = outputName,
                                pageSize = preset,
                                quality = quality.roundToInt()
                            )
                        }
                    },
                    enabled = selectedUris.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("img2pdf_run_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.PictureAsPdf, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create PDF")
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
fun PdfToImageScreen(vm: MainViewModel, initialFile: File? = null, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()

    var selectedFile by remember { mutableStateOf(initialFile) }
    var pageCount by remember { mutableIntStateOf(0) }
    var format by remember { mutableStateOf(ImageExportFormat.JPG) }
    var quality by remember { mutableFloatStateOf(90f) }
    var rangeSpec by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { LocalStorageManager.copyUriToInternalFile(context, uri) }
                .onSuccess { selectedFile = it; vm.resetToolState() }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(format.mime)
    ) { uri ->
        val res = state.result
        if (uri != null && res != null) {
            runCatching { LocalStorageManager.saveFileToSafUri(context, File(res.outputFilePath), uri) }
        }
    }

    LaunchedEffect(selectedFile) {
        pageCount = selectedFile?.let { withContext(Dispatchers.IO) { PdfEngine.getPageCount(it) } } ?: 0
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar("PDF to Image", "Export pages as JPG, PNG or WebP", { vm.resetToolState(); onBack() })
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                if (selectedFile == null) {
                    Button(
                        onClick = { picker.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                            contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.UploadFile, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Select PDF File")
                    }
                } else {
                    SelectedFilePill(selectedFile!!.name, selectedFile!!.length(), pageCount) {
                        selectedFile = null; vm.resetToolState()
                    }
                }
            }

            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageExportFormat.entries.forEach { fmt ->
                        FilterChip(selected = format == fmt, onClick = { format = fmt }, label = { Text(fmt.label) }, modifier = Modifier.weight(1f))
                    }
                }
                Text("Image Quality: ${quality.roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = lc.primaryHeading)
                Slider(value = quality, onValueChange = { quality = it }, valueRange = 30f..100f)
                OutlinedTextField(
                    value = rangeSpec,
                    onValueChange = { rangeSpec = it },
                    label = { Text("Pages (blank = all, e.g. 1-3)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.isRunning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Button(
                    onClick = {
                        val file = selectedFile ?: return@Button
                        vm.runPdfOperation(PdfToolId.PDF_TO_IMAGE, file.name, "Rendering images...") {
                            PdfImageEngine.pdfToImages(
                                inputFile = file,
                                outputDir = LocalStorageManager.getExportsDir(context),
                                format = format,
                                quality = quality.roundToInt(),
                                scale = 1.8f,
                                selectedRange = rangeSpec
                            )
                        }
                    },
                    enabled = selectedFile != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("pdf2img_run_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.PhotoLibrary, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Export as ${format.label}")
                }
            }

            state.error?.let { Text(it, color = StatError, style = MaterialTheme.typography.bodySmall) }
            state.result?.let { res ->
                OperationResultCard(
                    result = res,
                    onSaveAs = { saveLauncher.launch(File(res.outputFilePath).name) },
                    onShare = { LocalStorageManager.shareFile(context, File(res.outputFilePath), format.mime) },
                    onPrint = {}
                )
            }
        }
    }
}

@Composable
fun EditWatermarkScreen(vm: MainViewModel, initialFile: File? = null, modeWatermark: Boolean = false, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()

    var selectedFile by remember { mutableStateOf(initialFile) }
    var pageCount by remember { mutableIntStateOf(0) }
    var activeMode by remember { mutableStateOf(if (modeWatermark) 0 else 1) } // 0=Watermark/Header/Footer, 1=Text/Redact

    // Watermark fields
    var watermark by remember { mutableStateOf("CONFIDENTIAL") }
    var header by remember { mutableStateOf("") }
    var footer by remember { mutableStateOf("MS PDF TOOLBOX PRO") }
    var addPageNumbers by remember { mutableStateOf(true) }
    var opacity by remember { mutableFloatStateOf(0.28f) }

    // Text/Redact fields
    var annotationText by remember { mutableStateOf("") }
    var targetPage by remember { mutableStateOf("1") }
    var fontSize by remember { mutableFloatStateOf(16f) }
    var yPos by remember { mutableFloatStateOf(0.85f) }
    var drawRedact by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { LocalStorageManager.copyUriToInternalFile(context, uri) }
                .onSuccess { selectedFile = it; vm.resetToolState() }
        }
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        state.result?.let { r -> if (uri != null) runCatching { LocalStorageManager.saveFileToSafUri(context, File(r.outputFilePath), uri) } }
    }

    LaunchedEffect(selectedFile) {
        pageCount = selectedFile?.let { withContext(Dispatchers.IO) { PdfEngine.getPageCount(it) } } ?: 0
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar(
            title = if (modeWatermark) "Watermark, Header & Footer" else "Edit PDF & Redact",
            subtitle = "Text overlay, redaction box, headers & page numbers",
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
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                if (selectedFile == null) {
                    Button(
                        onClick = { picker.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                            contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.UploadFile, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Select PDF File")
                    }
                } else {
                    SelectedFilePill(selectedFile!!.name, selectedFile!!.length(), pageCount) {
                        selectedFile = null; vm.resetToolState()
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(selected = activeMode == 0, onClick = { activeMode = 0 }, label = { Text("Watermark / Footer") }, modifier = Modifier.weight(1f))
                FilterChip(selected = activeMode == 1, onClick = { activeMode = 1 }, label = { Text("Add Text / Redact") }, modifier = Modifier.weight(1f))
            }

            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                if (activeMode == 0) {
                    OutlinedTextField(watermark, { watermark = it }, label = { Text("Watermark text (blank = none)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(header, { header = it }, label = { Text("Header text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(footer, { footer = it }, label = { Text("Footer text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Add Page Numbers (Page X of Y)", style = MaterialTheme.typography.bodyMedium, color = lc.primaryHeading, modifier = Modifier.weight(1f))
                        Switch(checked = addPageNumbers, onCheckedChange = { addPageNumbers = it })
                    }
                    Text("Watermark Opacity: ${(opacity * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = lc.primaryHeading)
                    Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.08f..0.8f)
                } else {
                    OutlinedTextField(annotationText, { annotationText = it }, label = { Text("Text to add on page") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(targetPage, { targetPage = it.filter(Char::isDigit) }, label = { Text("Target page number (1-$pageCount)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Font Size: ${fontSize.roundToInt()} pt", style = MaterialTheme.typography.bodySmall, color = lc.primaryHeading)
                    Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 10f..48f)
                    Text("Vertical Position: ${(yPos * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = lc.primaryHeading)
                    Slider(value = yPos, onValueChange = { yPos = it }, valueRange = 0.08f..0.92f)
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Draw solid black redaction block behind area", style = MaterialTheme.typography.bodySmall, color = lc.primaryHeading, modifier = Modifier.weight(1f))
                        Switch(checked = drawRedact, onCheckedChange = { drawRedact = it })
                    }
                }
            }

            if (state.isRunning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Button(
                    onClick = {
                        val file = selectedFile ?: return@Button
                        if (activeMode == 0) {
                            vm.runPdfOperation(PdfToolId.WATERMARK, file.name, "Applying stamps...") {
                                PdfEngine.addWatermarkHeaderFooter(
                                    file, LocalStorageManager.getPdfsDir(context),
                                    watermark, header, footer, addPageNumbers, opacity
                                )
                            }
                        } else {
                            val pageIdx = ((targetPage.toIntOrNull() ?: 1) - 1).coerceAtLeast(0)
                            vm.runPdfOperation(PdfToolId.EDIT, file.name, "Applying edits...") {
                                PdfEngine.addTextAnnotationOnPage(
                                    file, LocalStorageManager.getPdfsDir(context),
                                    pageIdx, annotationText, fontSize, 0.08f, yPos,
                                    redactBox = drawRedact
                                )
                            }
                        }
                    },
                    enabled = selectedFile != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Edit, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save Edited PDF")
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
fun ProtectUnlockScreen(vm: MainViewModel, unlockMode: Boolean, initialFile: File? = null, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()

    var selectedFile by remember { mutableStateOf(initialFile) }
    var userPass by remember { mutableStateOf("") }
    var ownerPass by remember { mutableStateOf("") }
    var allowPrint by remember { mutableStateOf(true) }
    var allowCopy by remember { mutableStateOf(false) }
    var allowModify by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { LocalStorageManager.copyUriToInternalFile(context, uri) }
                .onSuccess { selectedFile = it; vm.resetToolState() }
        }
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        state.result?.let { r -> if (uri != null) runCatching { LocalStorageManager.saveFileToSafUri(context, File(r.outputFilePath), uri) } }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar(
            title = if (unlockMode) "Unlock PDF" else "Protect PDF",
            subtitle = if (unlockMode) "Remove password with valid credential" else "128-bit encryption (password never stored)",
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
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                if (selectedFile == null) {
                    Button(
                        onClick = { picker.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                            contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.UploadFile, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Select PDF File")
                    }
                } else {
                    SelectedFilePill(selectedFile!!.name, selectedFile!!.length()) {
                        selectedFile = null; vm.resetToolState()
                    }
                }
            }

            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = userPass,
                    onValueChange = { userPass = it },
                    label = { Text(if (unlockMode) "Current PDF Password" else "Open Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("security_password_input")
                )
                if (!unlockMode) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ownerPass,
                        onValueChange = { ownerPass = it },
                        label = { Text("Owner Password (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow Printing", Modifier.weight(1f), color = lc.primaryHeading)
                        Switch(checked = allowPrint, onCheckedChange = { allowPrint = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow Copying Text", Modifier.weight(1f), color = lc.primaryHeading)
                        Switch(checked = allowCopy, onCheckedChange = { allowCopy = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow Modifying", Modifier.weight(1f), color = lc.primaryHeading)
                        Switch(checked = allowModify, onCheckedChange = { allowModify = it })
                    }
                }
            }

            if (state.isRunning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Button(
                    onClick = {
                        val file = selectedFile ?: return@Button
                        if (unlockMode) {
                            vm.runPdfOperation(PdfToolId.UNLOCK, file.name, "Decrypting PDF...") {
                                PdfEngine.unlockPdf(file, LocalStorageManager.getPdfsDir(context), userPass)
                            }
                        } else {
                            vm.runPdfOperation(PdfToolId.PROTECT, file.name, "Encrypting PDF...") {
                                PdfEngine.protectPdf(file, LocalStorageManager.getPdfsDir(context), userPass, ownerPass, allowPrint, allowCopy, allowModify)
                            }
                        }
                    },
                    enabled = selectedFile != null && userPass.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("security_run_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(if (unlockMode) Icons.Filled.LockOpen else Icons.Filled.Lock, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (unlockMode) "Unlock PDF" else "Encrypt & Protect PDF")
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
fun SignPdfScreen(vm: MainViewModel, initialFile: File? = null, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()

    var selectedFile by remember { mutableStateOf(initialFile) }
    var pageCount by remember { mutableIntStateOf(0) }
    var targetPage by remember { mutableStateOf("1") }
    var inkColor by remember { mutableStateOf(Color(0xFF1A237E)) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var importedSigBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { LocalStorageManager.copyUriToInternalFile(context, uri) }
                .onSuccess { selectedFile = it; vm.resetToolState() }
        }
    }
    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            importedSigBitmap = runCatching { PdfImageEngine.decodeSampledBitmap(context, uri, 900) }.getOrNull()
        }
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        state.result?.let { r -> if (uri != null) runCatching { LocalStorageManager.saveFileToSafUri(context, File(r.outputFilePath), uri) } }
    }

    LaunchedEffect(selectedFile) {
        pageCount = selectedFile?.let { withContext(Dispatchers.IO) { PdfEngine.getPageCount(it) } } ?: 0
        if (pageCount > 0) targetPage = pageCount.toString()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar("Sign PDF", "Draw signature or import transparent image", { vm.resetToolState(); onBack() })
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                if (selectedFile == null) {
                    Button(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                            contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.UploadFile, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Select PDF File")
                    }
                } else {
                    SelectedFilePill(selectedFile!!.name, selectedFile!!.length(), pageCount) {
                        selectedFile = null; vm.resetToolState()
                    }
                }
            }

            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Signature Pad", style = MaterialTheme.typography.titleSmall, color = lc.primaryHeading, modifier = Modifier.weight(1f))
                    TextButton(onClick = { strokes.clear(); importedSigBitmap = null }) { Text("Clear", color = StatError) }
                    TextButton(onClick = { imgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text("Import Image", color = lc.goldAccent)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .border(1.5.dp, lc.cardBorderStrong, RoundedCornerShape(14.dp))
                ) {
                    ComposeCanvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { offset -> currentStroke = listOf(offset) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentStroke = currentStroke + change.position
                                    },
                                    onDragEnd = {
                                        if (currentStroke.size > 1) strokes.add(currentStroke)
                                        currentStroke = emptyList()
                                    }
                                )
                            }
                    ) {
                        val drawList = strokes + listOf(currentStroke)
                        drawList.forEach { pts ->
                            if (pts.size > 1) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    pts.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                drawPath(
                                    path = path,
                                    color = inkColor,
                                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                    if (strokes.isEmpty() && currentStroke.isEmpty() && importedSigBitmap == null) {
                        Text("Sign here with finger", color = Color.Gray, modifier = Modifier.align(Alignment.Center))
                    } else if (importedSigBitmap != null) {
                        Text("✓ Imported signature image ready", color = Color(0xFF15803D), modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = inkColor == Color(0xFF1A237E), onClick = { inkColor = Color(0xFF1A237E) }, label = { Text("Blue Ink") })
                    FilterChip(selected = inkColor == Color.Black, onClick = { inkColor = Color.Black }, label = { Text("Black Ink") })
                    FilterChip(selected = inkColor == BurgundyRich, onClick = { inkColor = BurgundyRich }, label = { Text("Burgundy") })
                }
                OutlinedTextField(
                    value = targetPage,
                    onValueChange = { targetPage = it.filter(Char::isDigit) },
                    label = { Text("Apply on page (1-$pageCount)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.isRunning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Button(
                    onClick = {
                        val file = selectedFile ?: return@Button
                        val sigBmp = importedSigBitmap ?: renderStrokesToBitmap(strokes.toList(), inkColor)
                        if (sigBmp != null) {
                            val pageIdx = ((targetPage.toIntOrNull() ?: 1) - 1).coerceAtLeast(0)
                            vm.runPdfOperation(PdfToolId.SIGN, file.name, "Signing PDF...") {
                                PdfEngine.overlayBitmapOnPage(file, LocalStorageManager.getPdfsDir(context), sigBmp, pageIdx, 0.72f, 0.12f, 0.32f, "signed")
                            }
                        }
                    },
                    enabled = selectedFile != null && (strokes.isNotEmpty() || importedSigBitmap != null),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("sign_run_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Draw, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign & Save PDF")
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

private fun renderStrokesToBitmap(strokes: List<List<Offset>>, color: Color): Bitmap? {
    if (strokes.isEmpty()) return null
    val bmp = Bitmap.createBitmap(640, 260, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint().apply {
        isAntiAlias = true
        this.color = android.graphics.Color.argb(
            (color.alpha * 255).toInt(),
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt()
        )
        strokeWidth = 7f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val allPts = strokes.flatten()
    if (allPts.isEmpty()) return null
    val minX = allPts.minOf { it.x }
    val minY = allPts.minOf { it.y }
    val w = (allPts.maxOf { it.x } - minX).coerceAtLeast(1f)
    val h = (allPts.maxOf { it.y } - minY).coerceAtLeast(1f)
    val scale = minOf(580f / w, 200f / h)
    val ox = (640f - w * scale) / 2f
    val oy = (260f - h * scale) / 2f

    strokes.forEach { pts ->
        if (pts.size > 1) {
            val p = AndroidPath()
            p.moveTo((pts.first().x - minX) * scale + ox, (pts.first().y - minY) * scale + oy)
            pts.drop(1).forEach { pt ->
                p.lineTo((pt.x - minX) * scale + ox, (pt.y - minY) * scale + oy)
            }
            canvas.drawPath(p, paint)
        }
    }
    return bmp
}
