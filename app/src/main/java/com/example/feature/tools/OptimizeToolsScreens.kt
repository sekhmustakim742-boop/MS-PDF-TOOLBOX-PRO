package com.example.feature.tools

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.MainViewModel
import com.example.core.model.PageSizePreset
import com.example.core.model.PdfToolId
import com.example.core.pdf.PdfEngine
import com.example.core.storage.LocalStorageManager
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@Composable
fun CompressPdfScreen(
    vm: MainViewModel,
    initialFile: File? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()
    val prefs by vm.prefs.collectAsState()

    var selectedFile by remember { mutableStateOf(initialFile) }
    var pageCount by remember { mutableIntStateOf(0) }
    var quality by remember { mutableFloatStateOf(prefs.defaultQuality.toFloat()) }
    var dpiScale by remember { mutableFloatStateOf(1.25f) }
    var grayscale by remember { mutableStateOf(false) }
    var selectedPresetKb by remember { mutableStateOf<Int?>(null) } // null = free quality
    var customSizeText by remember { mutableStateOf("") }
    var customIsMb by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                LocalStorageManager.copyUriToInternalFile(context, uri)
            }.onSuccess { f ->
                selectedFile = f
                vm.resetToolState()
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val res = state.result
        if (uri != null && res != null) {
            runCatching { LocalStorageManager.saveFileToSafUri(context, File(res.outputFilePath), uri) }
                .onSuccess { vm.showToast("Saved compressed PDF!") }
        }
    }

    LaunchedEffect(selectedFile) {
        pageCount = selectedFile?.let { f ->
            withContext(Dispatchers.IO) { PdfEngine.getPageCount(f) }
        } ?: 0
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar(
            title = "Compress PDF",
            subtitle = "Real target KB/MB size optimization",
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("compress_pick_pdf"),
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
                    SelectedFilePill(
                        name = selectedFile!!.name,
                        sizeBytes = selectedFile!!.length(),
                        pageCount = pageCount,
                        onClear = { selectedFile = null; vm.resetToolState() }
                    )
                }
            }

            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Target File Size (Optional)", style = MaterialTheme.typography.titleSmall, color = lc.primaryHeading)
                Spacer(Modifier.height(6.dp))
                val presets = listOf(null to "Auto", 100 to "100 KB", 200 to "200 KB", 300 to "300 KB", 500 to "500 KB", 1024 to "1 MB")
                presets.chunked(3).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { (kb, label) ->
                            FilterChip(
                                selected = selectedPresetKb == kb && customSizeText.isBlank(),
                                onClick = {
                                    selectedPresetKb = kb
                                    customSizeText = ""
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customSizeText,
                        onValueChange = { customSizeText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Custom target") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(selected = !customIsMb, onClick = { customIsMb = false }, label = { Text("KB") })
                    FilterChip(selected = customIsMb, onClick = { customIsMb = true }, label = { Text("MB") })
                }
            }

            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Image Quality: ${quality.roundToInt()}%", style = MaterialTheme.typography.bodyMedium, color = lc.primaryHeading)
                Slider(value = quality, onValueChange = { quality = it }, valueRange = 15f..95f)
                Text("Resolution Scale: ${"%.2f".format(dpiScale)}×", style = MaterialTheme.typography.bodyMedium, color = lc.primaryHeading)
                Slider(value = dpiScale, onValueChange = { dpiScale = it }, valueRange = 0.6f..2.0f)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Grayscale Conversion", style = MaterialTheme.typography.bodyMedium, color = lc.primaryHeading)
                        Text("Often shrinks scanned PDFs dramatically", style = MaterialTheme.typography.labelSmall, color = lc.secondaryText)
                    }
                    Switch(checked = grayscale, onCheckedChange = { grayscale = it })
                }
            }

            if (state.isRunning) {
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("${state.statusText} ${(state.progress * 100).roundToInt()}%", color = lc.goldAccent)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                    TextButton(onClick = { vm.cancelActiveTool() }) { Text("Cancel", color = StatError) }
                }
            } else {
                Button(
                    onClick = {
                        val file = selectedFile ?: return@Button
                        val customVal = customSizeText.toDoubleOrNull()
                        val targetBytes: Long? = when {
                            customVal != null && customVal > 0 -> {
                                if (customIsMb) (customVal * 1024 * 1024).toLong() else (customVal * 1024).toLong()
                            }
                            selectedPresetKb != null -> selectedPresetKb!! * 1024L
                            else -> null
                        }
                        vm.runPdfOperation(PdfToolId.COMPRESS, file.name, "Compressing pages...") { onProg ->
                            PdfEngine.compressPdf(
                                inputFile = file,
                                outputDir = LocalStorageManager.getPdfsDir(context),
                                targetSizeBytes = targetBytes,
                                qualityPercent = quality.roundToInt(),
                                dpiScale = dpiScale,
                                grayscale = grayscale,
                                onProgress = onProg
                            )
                        }
                    },
                    enabled = selectedFile != null && !state.isRunning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("compress_run_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                        contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Compress, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Compress PDF Now")
                }
            }

            state.error?.let { err ->
                Text(err, color = StatError, style = MaterialTheme.typography.bodySmall)
            }

            state.result?.let { res ->
                OperationResultCard(
                    result = res,
                    onSaveAs = { saveLauncher.launch(res.outputFileName) },
                    onShare = { LocalStorageManager.shareFile(context, File(res.outputFilePath)) },
                    onPrint = { LocalStorageManager.printPdf(context, File(res.outputFilePath)) }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun ResizePdfScreen(
    vm: MainViewModel,
    initialFile: File? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()

    var selectedFile by remember { mutableStateOf(initialFile) }
    var pageCount by remember { mutableIntStateOf(0) }
    var preset by remember { mutableStateOf(PageSizePreset.A4) }
    var customW by remember { mutableStateOf("595") }
    var customH by remember { mutableStateOf("842") }
    var landscape by remember { mutableStateOf(false) }
    var maintainAspect by remember { mutableStateOf(true) }
    var pageRange by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { LocalStorageManager.copyUriToInternalFile(context, uri) }
                .onSuccess { selectedFile = it; vm.resetToolState() }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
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
        LuxurySubScreenTopBar(
            title = "Resize PDF",
            subtitle = "A4, A3, A5, Letter, Legal or Custom",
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
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("resize_pick_pdf"),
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
                Text("Page Size Preset", style = MaterialTheme.typography.titleSmall, color = lc.primaryHeading)
                Spacer(Modifier.height(6.dp))
                PageSizePreset.entries.chunked(3).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { p ->
                            FilterChip(
                                selected = preset == p,
                                onClick = { preset = p },
                                label = { Text(p.label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                if (preset == PageSizePreset.CUSTOM) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customW,
                            onValueChange = { customW = it.filter(Char::isDigit) },
                            label = { Text("Width (pt)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customH,
                            onValueChange = { customH = it.filter(Char::isDigit) },
                            label = { Text("Height (pt)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(selected = !landscape, onClick = { landscape = false }, label = { Text("Portrait") }, modifier = Modifier.weight(1f))
                    FilterChip(selected = landscape, onClick = { landscape = true }, label = { Text("Landscape") }, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Maintain Aspect Ratio (Fit to Page)", style = MaterialTheme.typography.bodyMedium, color = lc.primaryHeading, modifier = Modifier.weight(1f))
                    Switch(checked = maintainAspect, onCheckedChange = { maintainAspect = it })
                }
                OutlinedTextField(
                    value = pageRange,
                    onValueChange = { pageRange = it },
                    label = { Text("Selected pages (optional, e.g. 1-3, 5)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                Button(
                    onClick = {
                        val file = selectedFile ?: return@Button
                        vm.runPdfOperation(PdfToolId.RESIZE, file.name, "Resizing pages...") {
                            PdfEngine.resizePdf(
                                inputFile = file,
                                outputDir = LocalStorageManager.getPdfsDir(context),
                                preset = preset,
                                customWidthPt = customW.toFloatOrNull() ?: 595f,
                                customHeightPt = customH.toFloatOrNull() ?: 842f,
                                landscape = landscape,
                                maintainAspect = maintainAspect,
                                selectedRangeSpec = pageRange
                            )
                        }
                    },
                    enabled = selectedFile != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("resize_run_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                        contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.OpenInFull, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Resize PDF Pages")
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
