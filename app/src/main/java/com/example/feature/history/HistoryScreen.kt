package com.example.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.HistoryEntity
import com.example.core.i18n.LocalAppStrings
import com.example.core.storage.LocalStorageManager
import com.example.ui.components.LuxuryCard
import com.example.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    entries: List<HistoryEntity>,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    onOpenPath: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LocalLuxuryColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }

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
                Text(s.historyTitle, style = MaterialTheme.typography.headlineMedium, color = lc.primaryHeading)
                Text("${entries.size} operation(s) logged locally", style = MaterialTheme.typography.bodySmall, color = lc.secondaryText)
            }
            if (entries.isNotEmpty()) {
                IconButton(
                    onClick = { showClearDialog = true },
                    modifier = Modifier.testTag("history_clear_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, "Clear History", tint = StatError)
                }
            }
        }

        if (entries.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Filled.History, null, tint = lc.goldAccent.copy(0.6f), modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(12.dp))
                Text(s.emptyHistoryHint, style = MaterialTheme.typography.bodyMedium, color = lc.secondaryText)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(entries, key = { it.id }) { item ->
                    val dateStr = remember(item.timestamp) {
                        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(item.timestamp))
                    }
                    val statusColor = when (item.status) {
                        "SUCCESS" -> StatSuccess
                        "WARNING" -> GoldLight
                        else -> StatError
                    }
                    val fileExists = item.outputFilePath.isNotBlank() && File(item.outputFilePath).exists()

                    LuxuryCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = if (fileExists && item.outputFilePath.endsWith(".pdf", true)) {
                            { onOpenPath(item.outputFilePath) }
                        } else null,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(statusColor.copy(0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (item.status) {
                                        "SUCCESS" -> Icons.Filled.CheckCircle
                                        "WARNING" -> Icons.Filled.Info
                                        else -> Icons.Filled.Error
                                    },
                                    contentDescription = item.status,
                                    tint = statusColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${item.toolName} • ${item.outputFileName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = lc.primaryHeading,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${LocalStorageManager.formatBytes(item.originalSizeBytes)} → ${LocalStorageManager.formatBytes(item.outputSizeBytes)} • $dateStr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = lc.secondaryText
                                )
                                if (item.note.isNotBlank()) {
                                    Text(
                                        item.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.status == "WARNING") GoldLight else lc.secondaryText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (fileExists) {
                                IconButton(onClick = {
                                    LocalStorageManager.shareFile(context, File(item.outputFilePath))
                                }) {
                                    Icon(Icons.Filled.Share, "Share", tint = lc.goldAccent, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { onDeleteItem(item.id) }) {
                                Icon(Icons.Filled.Close, "Remove entry", tint = lc.secondaryText, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Activity History?") },
            text = { Text("This clears the history log only. Your actual PDF files remain safe.") },
            confirmButton = {
                TextButton(onClick = { onClearAll(); showClearDialog = false }) {
                    Text("Clear", color = StatError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}
