package com.example.feature.tools

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.MainViewModel
import com.example.core.model.PdfToolId
import com.example.core.pdf.PdfEngine
import com.example.core.storage.LocalStorageManager
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun MergePdfScreen(vm: MainViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()

    val files = remember { mutableStateListOf<File>() }
    var outputName by remember { mutableStateOf("merged_document.pdf") }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { LocalStorageManager.copyUriToInternalFile(context, uri) }
                .onSuccess { files.add(it) }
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

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar(
            title = "Merge PDF",
            subtitle = "Combine multiple PDFs in custom order",
            onBack = { vm.resetToolState(); onBack() }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { multiPicker.launch(arrayOf("application/pdf")) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("merge_add_pdfs"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                    contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Add PDF Files (${files.size} selected)")
            }

            files.forEachIndexed { idx, f ->
                LuxuryCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${idx + 1}.", style = MaterialTheme.typography.titleSmall, color = lc.goldAccent)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(f.name, style = MaterialTheme.typography.bodyMedium, color = lc.primaryHeading, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(LocalStorageManager.formatBytes(f.length()), style = MaterialTheme.typography.labelSmall, color = lc.secondaryText)
                        }
                        IconButton(enabled = idx > 0, onClick = {
                            val item = files.removeAt(idx); files.add(idx - 1, item)
                        }) { Icon(Icons.Filled.ArrowUpward, "Move up", modifier = Modifier.size(18.dp)) }
                        IconButton(enabled = idx < files.lastIndex, onClick = {
                            val item = files.removeAt(idx); files.add(idx + 1, item)
                        }) { Icon(Icons.Filled.ArrowDownward, "Move down", modifier = Modifier.size(18.dp)) }
                        IconButton(onClick = { files.removeAt(idx) }) {
                            Icon(Icons.Filled.Delete, "Remove", tint = StatError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = outputName,
                onValueChange = { outputName = it },
                label = { Text("Output filename") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (state.isRunning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Button(
                    onClick = {
                        vm.runPdfOperation(PdfToolId.MERGE, "${files.size} PDFs", "Merging PDFs...") {
                            PdfEngine.mergePdfs(files.toList(), LocalStorageManager.getPdfsDir(context), outputName)
                        }
                    },
                    enabled = files.size >= 2,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("merge_run_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.MergeType, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Merge ${files.size} PDF(s)")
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
fun SplitPdfScreen(vm: MainViewModel, initialFile: File? = null, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()

    var selectedFile by remember { mutableStateOf(initialFile) }
    var pageCount by remember { mutableIntStateOf(0) }
    var rangeSpec by remember { mutableStateOf("1") }
    var splitEveryPage by remember { mutableStateOf(false) }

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
        if (pageCount > 0) rangeSpec = "1-$pageCount"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar(
            title = "Split & Extract PDF",
            subtitle = "Extract ranges or split every page",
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

            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(selected = !splitEveryPage, onClick = { splitEveryPage = false }, label = { Text("Extract Range") }, modifier = Modifier.weight(1f))
                    FilterChip(selected = splitEveryPage, onClick = { splitEveryPage = true }, label = { Text("Every Page") }, modifier = Modifier.weight(1f))
                }
                if (!splitEveryPage) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = rangeSpec,
                        onValueChange = { rangeSpec = it },
                        label = { Text("Page range (e.g. 1-3, 5)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (state.isRunning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Button(
                    onClick = {
                        val file = selectedFile ?: return@Button
                        vm.runPdfOperation(PdfToolId.SPLIT, file.name, "Splitting PDF...") {
                            PdfEngine.splitPdf(file, LocalStorageManager.getPdfsDir(context), rangeSpec, splitEveryPage)
                        }
                    },
                    enabled = selectedFile != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("split_run_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.CallSplit, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (splitEveryPage) "Split Every Page" else "Extract Selected Pages")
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
fun OrganizePagesScreen(vm: MainViewModel, initialFile: File? = null, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val state by vm.toolState.collectAsState()

    var selectedFile by remember { mutableStateOf(initialFile) }
    val pageOrder = remember { mutableStateListOf<Int>() }
    val rotations = remember { mutableStateMapOf<Int, Int>() }
    val blanksAfter = remember { mutableStateListOf<Int>() }
    var cropMargin by remember { mutableFloatStateOf(0f) }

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
        pageOrder.clear(); rotations.clear(); blanksAfter.clear()
        val count = selectedFile?.let { withContext(Dispatchers.IO) { PdfEngine.getPageCount(it) } } ?: 0
        for (i in 1..count) pageOrder.add(i)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar(
            title = "Organize, Rotate & Crop",
            subtitle = "Reorder, duplicate, delete, reverse & insert blanks",
            onBack = { vm.resetToolState(); onBack() }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    SelectedFilePill(selectedFile!!.name, selectedFile!!.length(), pageOrder.size) {
                        selectedFile = null; pageOrder.clear(); vm.resetToolState()
                    }
                }
            }

            if (pageOrder.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { pageOrder.reverse() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.SwapVert, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reverse")
                    }
                    OutlinedButton(onClick = {
                        pageOrder.indices.forEach { idx -> rotations[idx] = ((rotations[idx] ?: 0) + 90) % 360 }
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.RotateRight, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rotate All")
                    }
                }

                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Crop Margin: ${cropMargin.toInt()} pt", style = MaterialTheme.typography.bodySmall, color = lc.primaryHeading)
                    Slider(value = cropMargin, onValueChange = { cropMargin = it }, valueRange = 0f..72f)
                }

                pageOrder.forEachIndexed { idx, originalPageNum ->
                    val rot = rotations[idx] ?: 0
                    LuxuryCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Page $originalPageNum", style = MaterialTheme.typography.titleSmall, color = lc.primaryHeading, modifier = Modifier.weight(1f))
                            if (rot != 0) Text("${rot}° ", style = MaterialTheme.typography.labelSmall, color = lc.goldAccent)
                            IconButton(enabled = idx > 0, onClick = {
                                val p = pageOrder.removeAt(idx); pageOrder.add(idx - 1, p)
                            }) { Icon(Icons.Filled.ArrowUpward, "Up", modifier = Modifier.size(18.dp)) }
                            IconButton(enabled = idx < pageOrder.lastIndex, onClick = {
                                val p = pageOrder.removeAt(idx); pageOrder.add(idx + 1, p)
                            }) { Icon(Icons.Filled.ArrowDownward, "Down", modifier = Modifier.size(18.dp)) }
                            IconButton(onClick = { rotations[idx] = (rot + 90) % 360 }) {
                                Icon(Icons.Filled.RotateRight, "Rotate", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { pageOrder.add(idx + 1, originalPageNum) }) {
                                Icon(Icons.Filled.ContentCopy, "Duplicate", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                if (idx in blanksAfter) blanksAfter.remove(idx) else blanksAfter.add(idx)
                            }) {
                                Icon(
                                    Icons.Filled.NoteAdd,
                                    "Insert blank after",
                                    tint = if (idx in blanksAfter) lc.goldAccent else lc.secondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(enabled = pageOrder.size > 1, onClick = { pageOrder.removeAt(idx) }) {
                                Icon(Icons.Filled.Delete, "Delete", tint = StatError, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (state.isRunning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Button(
                    onClick = {
                        val file = selectedFile ?: return@Button
                        vm.runPdfOperation(PdfToolId.ORGANIZE_PAGES, file.name, "Saving organized PDF...") {
                            PdfEngine.organizePages(
                                inputFile = file,
                                outputDir = LocalStorageManager.getPdfsDir(context),
                                pageOrder1Based = pageOrder.toList(),
                                rotationsDeg = rotations.toMap(),
                                blankAfterIndices = blanksAfter.toSet(),
                                cropMarginPt = cropMargin
                            )
                        }
                    },
                    enabled = selectedFile != null && pageOrder.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Save, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save Organized PDF")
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
