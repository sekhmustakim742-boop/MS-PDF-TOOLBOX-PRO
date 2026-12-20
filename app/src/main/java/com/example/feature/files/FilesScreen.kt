package com.example.feature.files

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.DocumentEntity
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.FileSortMode
import com.example.core.storage.LocalStorageManager
import com.example.ui.components.LuxuryCard
import com.example.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FilesScreen(
    activeDocs: List<DocumentEntity>,
    favouriteDocs: List<DocumentEntity>,
    trashedDocs: List<DocumentEntity>,
    isGridView: Boolean,
    sortMode: FileSortMode,
    initialFilterTab: Int = 0, // 0=All, 1=Fav, 2=Bin
    onToggleGridView: (Boolean) -> Unit,
    onChangeSort: (FileSortMode) -> Unit,
    onImportPdf: () -> Unit,
    onOpenDoc: (DocumentEntity) -> Unit,
    onToggleFav: (DocumentEntity) -> Unit,
    onRename: (DocumentEntity, String) -> Unit,
    onDuplicate: (DocumentEntity) -> Unit,
    onTrash: (DocumentEntity) -> Unit,
    onRestore: (DocumentEntity) -> Unit,
    onDeletePermanent: (DocumentEntity) -> Unit,
    onEmptyTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LocalLuxuryColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current

    var selectedTab by remember(initialFilterTab) { mutableIntStateOf(initialFilterTab) }
    var search by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteConfirmTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    var pendingSaveDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val doc = pendingSaveDoc
        if (uri != null && doc != null) {
            runCatching { LocalStorageManager.saveFileToSafUri(context, File(doc.filePath), uri) }
        }
        pendingSaveDoc = null
    }

    val currentList = remember(selectedTab, activeDocs, favouriteDocs, trashedDocs, search) {
        val base = when (selectedTab) {
            1 -> favouriteDocs
            2 -> trashedDocs
            else -> activeDocs
        }
        if (search.isBlank()) base else base.filter { it.name.contains(search, true) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(s.filesTitle, style = MaterialTheme.typography.headlineMedium, color = lc.primaryHeading)
                Text("${activeDocs.size} PDF(s) • Local Safe Storage", style = MaterialTheme.typography.bodySmall, color = lc.secondaryText)
            }
            Box {
                IconButton(onClick = { showSortMenu = true }) {
                    Icon(Icons.Filled.Sort, "Sort", tint = lc.goldAccent)
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    FileSortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.label + if (mode == sortMode) " ✓" else "") },
                            onClick = {
                                onChangeSort(mode)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
            IconButton(onClick = { onToggleGridView(!isGridView) }) {
                Icon(
                    imageVector = if (isGridView) Icons.Filled.ViewList else Icons.Filled.GridView,
                    contentDescription = "Toggle grid or list view",
                    tint = lc.primaryHeading
                )
            }
            FilledTonalButton(
                onClick = onImportPdf,
                modifier = Modifier.testTag("files_import_button"),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                    contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                )
            ) {
                Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import")
            }
        }

        // Tabs: All | Favourite | Recycle Bin
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf("All (${activeDocs.size})", "${s.favourite} (${favouriteDocs.size})", "${s.recycleBin} (${trashedDocs.size})")
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("files_tab_$idx")
                )
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search files...") },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = lc.goldAccent) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )

        if (selectedTab == 2 && trashedDocs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEmptyTrash) {
                    Icon(Icons.Filled.DeleteSweep, null, tint = StatError, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Empty Recycle Bin", color = StatError)
                }
            }
        }

        if (currentList.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_docs),
                    contentDescription = "No files",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(140.dp)
                        .clip(RoundedCornerShape(24.dp))
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (selectedTab == 2) "Recycle Bin is empty." else s.emptyFilesHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = lc.secondaryText
                )
                if (selectedTab != 2) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onImportPdf,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                            contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                        )
                    ) {
                        Icon(Icons.Filled.UploadFile, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.importPdf)
                    }
                }
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(currentList, key = { it.id }) { doc ->
                    FileGridCard(
                        doc = doc,
                        isTrash = selectedTab == 2,
                        onOpen = { onOpenDoc(doc) },
                        onToggleFav = { onToggleFav(doc) },
                        onRestore = { onRestore(doc) },
                        onTrash = { onTrash(doc) }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(currentList, key = { it.id }) { doc ->
                    FileListRow(
                        doc = doc,
                        isTrash = selectedTab == 2,
                        onOpen = { onOpenDoc(doc) },
                        onToggleFav = { onToggleFav(doc) },
                        onRename = {
                            renameTarget = doc
                            renameText = doc.name.removeSuffix(".pdf")
                        },
                        onDuplicate = { onDuplicate(doc) },
                        onSaveAs = {
                            pendingSaveDoc = doc
                            saveLauncher.launch(doc.name)
                        },
                        onShare = { LocalStorageManager.shareFile(context, File(doc.filePath)) },
                        onPrint = { LocalStorageManager.printPdf(context, File(doc.filePath)) },
                        onTrash = { onTrash(doc) },
                        onRestore = { onRestore(doc) },
                        onDeleteForever = { deleteConfirmTarget = doc }
                    )
                }
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename PDF") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    renameTarget?.let { onRename(it, renameText) }
                    renameTarget = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (deleteConfirmTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Permanently?") },
            text = { Text("This removes '${deleteConfirmTarget?.name}' permanently from local app storage.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteConfirmTarget?.let(onDeletePermanent)
                    deleteConfirmTarget = null
                }) { Text("Delete", color = StatError) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FileListRow(
    doc: DocumentEntity,
    isTrash: Boolean,
    onOpen: () -> Unit,
    onToggleFav: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onSaveAs: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val lc = LocalLuxuryColors.current
    var menuExpanded by remember { mutableStateOf(false) }
    val dateStr = remember(doc.updatedAt) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(doc.updatedAt))
    }

    LuxuryCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (isTrash) null else onOpen,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BurgundyCrimson.copy(0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (doc.isEncrypted) Icons.Filled.Lock else Icons.Filled.PictureAsPdf,
                    contentDescription = null,
                    tint = if (doc.isEncrypted) GoldLight else Color(0xFFEF4444),
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    doc.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = lc.primaryHeading,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${LocalStorageManager.formatBytes(doc.sizeBytes)} • ${doc.pageCount}p • $dateStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = lc.secondaryText
                )
            }
            if (isTrash) {
                IconButton(onClick = onRestore) {
                    Icon(Icons.Filled.RestoreFromTrash, "Restore", tint = StatSuccess)
                }
                IconButton(onClick = onDeleteForever) {
                    Icon(Icons.Filled.DeleteForever, "Delete permanently", tint = StatError)
                }
            } else {
                IconButton(onClick = onToggleFav) {
                    Icon(
                        imageVector = if (doc.isFavourite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = "Favourite",
                        tint = if (doc.isFavourite) StatGold else lc.secondaryText
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, "More actions", tint = lc.primaryHeading)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menuExpanded = false; onRename() }, leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, null) })
                        DropdownMenuItem(text = { Text("Duplicate / Copy") }, onClick = { menuExpanded = false; onDuplicate() }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) })
                        DropdownMenuItem(text = { Text("Save As...") }, onClick = { menuExpanded = false; onSaveAs() }, leadingIcon = { Icon(Icons.Filled.SaveAlt, null) })
                        DropdownMenuItem(text = { Text("Share") }, onClick = { menuExpanded = false; onShare() }, leadingIcon = { Icon(Icons.Filled.Share, null) })
                        DropdownMenuItem(text = { Text("Print") }, onClick = { menuExpanded = false; onPrint() }, leadingIcon = { Icon(Icons.Filled.Print, null) })
                        DropdownMenuItem(text = { Text("Move to Recycle Bin", color = StatError) }, onClick = { menuExpanded = false; onTrash() }, leadingIcon = { Icon(Icons.Filled.Delete, null, tint = StatError) })
                    }
                }
            }
        }
    }
}

@Composable
private fun FileGridCard(
    doc: DocumentEntity,
    isTrash: Boolean,
    onOpen: () -> Unit,
    onToggleFav: () -> Unit,
    onRestore: () -> Unit,
    onTrash: () -> Unit
) {
    val lc = LocalLuxuryColors.current
    LuxuryCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (isTrash) null else onOpen,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BurgundyCrimson.copy(0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PictureAsPdf, null, tint = Color(0xFFEF4444), modifier = Modifier.size(22.dp))
            }
            if (isTrash) {
                IconButton(onClick = onRestore) {
                    Icon(Icons.Filled.RestoreFromTrash, "Restore", tint = StatSuccess, modifier = Modifier.size(20.dp))
                }
            } else {
                IconButton(onClick = onToggleFav) {
                    Icon(
                        if (doc.isFavourite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        "Favourite",
                        tint = if (doc.isFavourite) StatGold else lc.secondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(doc.name, style = MaterialTheme.typography.titleSmall, color = lc.primaryHeading, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text("${LocalStorageManager.formatBytes(doc.sizeBytes)} • ${doc.pageCount}p", style = MaterialTheme.typography.bodySmall, color = lc.secondaryText)
        if (!isTrash) {
            TextButton(onClick = onTrash, contentPadding = PaddingValues(0.dp)) {
                Text("Trash", color = StatError, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
