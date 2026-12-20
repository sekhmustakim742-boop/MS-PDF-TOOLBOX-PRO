package com.example.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.backup.CloudBackupRecord
import com.example.core.backup.onGoogleSignInClicked
import com.example.core.backup.signOutFromGoogle
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.PageSizePreset
import com.example.core.model.StorageSummary
import com.example.core.model.UiState
import com.example.core.model.UserPrefs
import com.example.core.storage.LocalStorageManager
import com.example.ui.components.LuxuryCard
import com.example.ui.theme.*
import com.google.firebase.auth.FirebaseUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    prefs: UserPrefs,
    storage: StorageSummary,
    currentUser: FirebaseUser?,
    cloudBackupsState: UiState<List<CloudBackupRecord>>,
    isSyncingCloud: Boolean,
    onSetTheme: (String) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetQuality: (Int) -> Unit,
    onSetPageSize: (String) -> Unit,
    onSetAutoBackup: (Boolean) -> Unit,
    onManualBackup: () -> Unit,
    onDeleteCloudRecord: (String) -> Unit,
    onClearTempCache: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LocalLuxuryColors.current
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var signingIn by remember { mutableStateOf(false) }
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(s.settingsTitle, style = MaterialTheme.typography.headlineMedium, color = lc.primaryHeading)
            Text("MS PDF TOOLBOX PRO • ${s.developedBy}${s.developerName}", style = MaterialTheme.typography.bodySmall, color = lc.goldAccent)
        }

        // Theme Mode (Dark / Light / System)
        item {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Palette, null, tint = lc.goldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(s.appearance, style = MaterialTheme.typography.titleMedium, color = lc.primaryHeading)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("dark" to s.themeDark, "light" to s.themeLight, "system" to s.themeSystem).forEach { (code, label) ->
                        FilterChip(
                            selected = prefs.themeMode == code,
                            onClick = { onSetTheme(code) },
                            label = { Text(label) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_chip_$code")
                        )
                    }
                }
            }
        }

        // Language Selection (English / Bengali / Hindi)
        item {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Language, null, tint = lc.goldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(s.language, style = MaterialTheme.typography.titleMedium, color = lc.primaryHeading)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("en" to "English", "bn" to "বাংলা", "hi" to "हिन्दी").forEach { (code, label) ->
                        FilterChip(
                            selected = prefs.languageCode == code,
                            onClick = { onSetLanguage(code) },
                            label = { Text(label) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lang_chip_$code")
                        )
                    }
                }
            }
        }

        // PDF Defaults
        item {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Tune, null, tint = lc.goldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(s.defaults, style = MaterialTheme.typography.titleMedium, color = lc.primaryHeading)
                }
                Spacer(Modifier.height(10.dp))
                Text("${s.defaultQuality}: ${prefs.defaultQuality}%", style = MaterialTheme.typography.bodyMedium, color = lc.primaryHeading)
                Slider(
                    value = prefs.defaultQuality.toFloat(),
                    onValueChange = { onSetQuality(it.roundToInt()) },
                    valueRange = 20f..100f
                )
                Spacer(Modifier.height(4.dp))
                Text(s.defaultPageSize, style = MaterialTheme.typography.bodyMedium, color = lc.primaryHeading)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(PageSizePreset.A4, PageSizePreset.A3, PageSizePreset.A5, PageSizePreset.LETTER, PageSizePreset.LEGAL).forEach { preset ->
                        FilterChip(
                            selected = prefs.defaultPageSize == preset.name,
                            onClick = { onSetPageSize(preset.name) },
                            label = { Text(preset.label, maxLines = 1) }
                        )
                    }
                }
            }
        }

        // Optional Google Cloud Backup (Firebase Auth + Firestore Metadata)
        item {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CloudSync, null, tint = StatCloudBlue)
                    Spacer(Modifier.width(8.dp))
                    Text(s.cloudAndBackup, style = MaterialTheme.typography.titleMedium, color = lc.primaryHeading)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Optional cloud sync for backup metadata and preferences via Google Sign-In & Cloud Firestore. All core PDF tools work 100% offline. Note: encrypted remote PDF file blobs require enabling Firebase Storage manually in the Firebase Console.",
                    style = MaterialTheme.typography.bodySmall,
                    color = lc.secondaryText
                )
                Spacer(Modifier.height(10.dp))

                if (currentUser == null) {
                    Button(
                        onClick = {
                            signingIn = true
                            onGoogleSignInClicked(
                                context = context,
                                scope = scope,
                                onAuthSuccess = {
                                    signingIn = false
                                    onToast("Signed in with Google.")
                                },
                                onAuthError = { msg ->
                                    signingIn = false
                                    onToast(msg)
                                },
                                onAuthCancelled = {
                                    signingIn = false
                                }
                            )
                        },
                        enabled = !signingIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("google_sign_in_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (lc.isDark) GoldLight else BurgundyRich,
                            contentColor = if (lc.isDark) BurgundyAbyss else PureWhite
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (signingIn) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.AccountCircle, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign in with Google")
                        }
                    }
                } else {
                    Text(
                        text = "Signed in as ${currentUser.displayName ?: currentUser.email ?: "Google User"}",
                        style = MaterialTheme.typography.titleSmall,
                        color = lc.goldAccent
                    )
                    if (prefs.lastBackupEpochMs > 0L) {
                        val lastStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                            .format(Date(prefs.lastBackupEpochMs))
                        Text("Last backup metadata sync: $lastStr", style = MaterialTheme.typography.labelSmall, color = lc.secondaryText)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.autoBackup, style = MaterialTheme.typography.bodyMedium, color = lc.primaryHeading, modifier = Modifier.weight(1f))
                        Switch(
                            checked = prefs.autoBackupEnabled,
                            onCheckedChange = onSetAutoBackup,
                            modifier = Modifier.testTag("auto_backup_switch")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onManualBackup,
                            enabled = !isSyncingCloud,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("manual_backup_button")
                        ) {
                            if (isSyncingCloud) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.CloudUpload, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Now")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                signOutFromGoogle(context, scope) {
                                    onToast("Signed out safely.")
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, lc.cardBorderStrong)
                        ) {
                            Text("Sign Out", color = lc.primaryHeading)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    when (cloudBackupsState) {
                        is UiState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        is UiState.Error -> Text(cloudBackupsState.message, color = StatError, style = MaterialTheme.typography.bodySmall)
                        is UiState.Success -> {
                            if (cloudBackupsState.data.isNotEmpty()) {
                                Text("Cloud Backup Records (${cloudBackupsState.data.size})", style = MaterialTheme.typography.labelLarge, color = lc.primaryHeading)
                                Spacer(Modifier.height(4.dp))
                                cloudBackupsState.data.take(6).forEach { rec ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.CloudDone, null, tint = StatSuccess, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rec.fileName, style = MaterialTheme.typography.bodySmall, color = lc.primaryHeading)
                                            Text("${rec.pageCount}p • ${LocalStorageManager.formatBytes(rec.originalSizeBytes)} • ${rec.status}", style = MaterialTheme.typography.labelSmall, color = lc.secondaryText)
                                        }
                                        IconButton(onClick = { onDeleteCloudRecord(rec.id) }) {
                                            Icon(Icons.Filled.Delete, "Remove cloud metadata", tint = lc.secondaryText, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Storage Management
        item {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Storage, null, tint = lc.goldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(s.storageManagement, style = MaterialTheme.typography.titleMedium, color = lc.primaryHeading)
                }
                Spacer(Modifier.height(8.dp))
                Text("Device Free Space: ${LocalStorageManager.formatBytes(storage.freeBytes)} / ${LocalStorageManager.formatBytes(storage.totalBytes)}", style = MaterialTheme.typography.bodySmall, color = lc.primaryHeading)
                Text("App PDFs & Exports: ${LocalStorageManager.formatBytes(storage.appFilesBytes)}", style = MaterialTheme.typography.bodySmall, color = lc.secondaryText)
                Text("Temporary Cache: ${LocalStorageManager.formatBytes(storage.tempCacheBytes)}", style = MaterialTheme.typography.bodySmall, color = lc.secondaryText)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onClearTempCache,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("clear_temp_button"),
                    border = BorderStroke(1.dp, lc.cardBorderStrong)
                ) {
                    Icon(Icons.Filled.CleaningServices, null, tint = lc.goldAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.clearTempFiles, color = lc.primaryHeading)
                }
            }
        }

        // About, Legal & Share
        item {
            LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Info, null, tint = lc.goldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(s.aboutApp, style = MaterialTheme.typography.titleMedium, color = lc.primaryHeading)
                }
                Spacer(Modifier.height(6.dp))
                Text("MS PDF TOOLBOX PRO", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.primaryHeading)
                Text("${s.versionLabel} • ${s.developedBy}${s.developerName}", style = MaterialTheme.typography.bodySmall, color = lc.goldAccent)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = {
                        infoDialog = s.privacyPolicy to "All core PDF operations run 100% offline on your device. No PDF files are uploaded without your explicit consent. Passwords used to encrypt/unlock PDFs are never saved in plain text or sent anywhere. Broad storage permissions are never requested — Android Storage Access Framework and Photo Picker are used."
                    }) { Text(s.privacyPolicy, color = lc.goldAccent) }
                    TextButton(onClick = {
                        infoDialog = s.termsConditions to "MS PDF TOOLBOX PRO (Developed by MUSTAKIM) processes PDF documents locally using unique output filenames so original files are never silently overwritten. Always verify critical legal or financial documents after editing or compression."
                    }) { Text(s.termsConditions, color = lc.goldAccent) }
                }
                OutlinedButton(
                    onClick = { LocalStorageManager.shareApp(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Share, null, tint = lc.goldAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.shareApp, color = lc.primaryHeading)
                }
            }
        }
    }

    if (infoDialog != null) {
        AlertDialog(
            onDismissRequest = { infoDialog = null },
            title = { Text(infoDialog!!.first) },
            text = { Text(infoDialog!!.second) },
            confirmButton = {
                TextButton(onClick = { infoDialog = null }) { Text("OK") }
            }
        )
    }
}
