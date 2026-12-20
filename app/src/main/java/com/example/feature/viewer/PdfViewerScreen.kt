package com.example.feature.viewer

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.pdf.PdfEngine
import com.example.core.pdf.PdfImageEngine
import com.example.core.storage.LocalStorageManager
import com.example.ui.components.LuxurySubScreenTopBar
import com.example.ui.theme.LocalLuxuryColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PdfViewerScreen(
    filePath: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lc = LocalLuxuryColors.current
    val file = remember(filePath) { File(filePath) }
    var pageCount by remember(filePath) { mutableIntStateOf(0) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var extractedText by remember { mutableStateOf<String?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null && file.exists()) {
            runCatching { LocalStorageManager.saveFileToSafUri(context, file, uri) }
        }
    }

    LaunchedEffect(filePath) {
        pageCount = withContext(Dispatchers.IO) { PdfEngine.getPageCount(file) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySubScreenTopBar(
            title = file.name,
            subtitle = "$pageCount page(s) • ${LocalStorageManager.formatBytes(file.length())}",
            onBack = onBack,
            actions = {
                IconButton(onClick = { searchOpen = true }) {
                    Icon(Icons.Filled.Search, "Search text", tint = lc.goldAccent)
                }
                IconButton(onClick = { saveLauncher.launch(file.name) }) {
                    Icon(Icons.Filled.SaveAlt, "Save As", tint = lc.primaryHeading)
                }
                IconButton(onClick = { LocalStorageManager.shareFile(context, file) }) {
                    Icon(Icons.Filled.Share, "Share", tint = lc.primaryHeading)
                }
                IconButton(onClick = { LocalStorageManager.printPdf(context, file) }) {
                    Icon(Icons.Filled.Print, "Print", tint = lc.primaryHeading)
                }
            }
        )

        if (!file.exists()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("File not found.", color = lc.secondaryText)
            }
        } else if (pageCount == 0) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Lock, null, tint = lc.goldAccent, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Unable to preview. If password-protected, use Unlock PDF first.", color = lc.secondaryText)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(pageCount, key = { it }) { pageIdx ->
                    PdfPagePreviewItem(file = file, pageIndex = pageIdx, total = pageCount)
                }
            }
        }
    }

    if (searchOpen) {
        LaunchedEffect(searchOpen) {
            if (extractedText == null) {
                extractedText = withContext(Dispatchers.IO) {
                    runCatching { PdfEngine.extractText(file) }.getOrDefault("")
                }
            }
        }
        val matches = remember(searchQuery, extractedText) {
            val txt = extractedText.orEmpty()
            if (searchQuery.isBlank() || txt.isBlank()) emptyList()
            else txt.lines().filter { it.contains(searchQuery, ignoreCase = true) }.take(10)
        }
        AlertDialog(
            onDismissRequest = { searchOpen = false },
            title = { Text("Search Inside PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Keyword") },
                        singleLine = true
                    )
                    if (extractedText == null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else if (searchQuery.isNotBlank() && matches.isEmpty()) {
                        Text("No text matches found (scanned image PDFs need OCR first).")
                    } else {
                        matches.forEach { line ->
                            Text("• $line", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { searchOpen = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun PdfPagePreviewItem(file: File, pageIndex: Int, total: Int) {
    val lc = LocalLuxuryColors.current
    var bitmap by remember(file.absolutePath, pageIndex) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(file.absolutePath, pageIndex) {
        val rendered = withContext(Dispatchers.IO) {
            PdfImageEngine.renderPageBitmap(file, pageIndex, maxWidthPx = 1080)
        }
        bitmap = rendered
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = lc.goldAccent)
            }
        }
        Text(
            text = "Page ${pageIndex + 1} of $total",
            style = MaterialTheme.typography.labelSmall,
            color = Color.DarkGray,
            modifier = Modifier.padding(vertical = 4.dp)
        )
    }
}
