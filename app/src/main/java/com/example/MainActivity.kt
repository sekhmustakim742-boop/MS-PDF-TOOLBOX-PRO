package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.MainViewModel
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsForCode
import com.example.core.model.BottomTab
import com.example.core.model.FileSortMode
import com.example.core.model.PdfToolId
import com.example.core.storage.LocalStorageManager
import com.example.feature.files.FilesScreen
import com.example.feature.history.HistoryScreen
import com.example.feature.home.AllToolsScreen
import com.example.feature.home.HomeScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.tools.*
import com.example.feature.viewer.PdfViewerScreen
import com.example.ui.components.BrandLogoMark
import com.example.ui.components.LuxuryAppBackground
import com.example.ui.components.LuxuryBottomNavigationBar
import com.example.ui.theme.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            MsPdfToolboxApp(vm)
        }
    }
}

private sealed interface ActiveOverlay {
    data class Tool(val toolId: PdfToolId, val initialFile: File? = null) : ActiveOverlay
    data class Viewer(val filePath: String) : ActiveOverlay
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MsPdfToolboxApp(vm: MainViewModel) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val strings = remember(prefs.languageCode) { stringsForCode(prefs.languageCode) }

    val activeDocs by vm.activeDocuments.collectAsStateWithLifecycle()
    val favDocs by vm.favouriteDocuments.collectAsStateWithLifecycle()
    val trashDocs by vm.trashedDocuments.collectAsStateWithLifecycle()
    val favCount by vm.favouriteCount.collectAsStateWithLifecycle()
    val recentCount by vm.recentCount.collectAsStateWithLifecycle()
    val history by vm.historyEntries.collectAsStateWithLifecycle()
    val storage by vm.storageSummary.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val toastMsg by vm.toastMessage.collectAsStateWithLifecycle()
    val cloudBackups by vm.cloudBackups.collectAsStateWithLifecycle()
    val isSyncingCloud by vm.isSyncingCloud.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(BottomTab.HOME) }
    var filesInitialTab by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<ActiveOverlay?>(null) }
    var showNotificationsSheet by remember { mutableStateOf(false) }

    // Firebase Auth observer (optional — offline core PDF tools never gated behind login)
    var currentUser by remember {
        mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull())
    }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        runCatching { Firebase.auth.addAuthStateListener(listener) }
        onDispose {
            runCatching { Firebase.auth.removeAuthStateListener(listener) }
        }
    }
    LaunchedEffect(currentUser?.uid) {
        vm.attachCloudObserver(currentUser?.uid)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMsg) {
        val msg = toastMsg
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val importPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.importPdfFromUri(uri)
        }
    }

    // Intercept back press from secondary tabs back to Home
    BackHandler(enabled = overlay == null && selectedTab != BottomTab.HOME) {
        selectedTab = BottomTab.HOME
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        MsPdfToolboxTheme(themeMode = prefs.themeMode, languageCode = prefs.languageCode) {
            val lc = LocalLuxuryColors.current

            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = overlay == null,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = if (lc.isDark) BurgundyDeep else IvoryBg,
                        drawerContentColor = lc.primaryHeading
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(292.dp)
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BrandLogoMark(size = 48.dp)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("MS PDF TOOLBOX PRO", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.primaryHeading)
                                    Text("Developed by MUSTAKIM", style = MaterialTheme.typography.labelSmall, color = lc.goldAccent)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StatSuccess.copy(0.16f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.OfflinePin, null, tint = StatSuccess, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.offlineBadge, style = MaterialTheme.typography.labelSmall, color = StatSuccess)
                            }
                            HorizontalDivider(color = lc.divider)

                            Text(strings.appearance, style = MaterialTheme.typography.labelLarge, color = lc.goldAccent)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("dark" to strings.themeDark, "light" to strings.themeLight, "system" to strings.themeSystem).forEach { (code, label) ->
                                    FilterChip(
                                        selected = prefs.themeMode == code,
                                        onClick = { vm.setThemeMode(code) },
                                        label = { Text(label) }
                                    )
                                }
                            }

                            Text(strings.language, style = MaterialTheme.typography.labelLarge, color = lc.goldAccent)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("en" to "EN", "bn" to "বাংলা", "hi" to "हिन्दी").forEach { (code, label) ->
                                    FilterChip(
                                        selected = prefs.languageCode == code,
                                        onClick = { vm.setLanguageCode(code) },
                                        label = { Text(label) }
                                    )
                                }
                            }

                            HorizontalDivider(color = lc.divider)
                            NavigationDrawerItem(
                                label = { Text(strings.navTools) },
                                icon = { Icon(Icons.Filled.GridView, null) },
                                selected = selectedTab == BottomTab.TOOLS,
                                onClick = {
                                    selectedTab = BottomTab.TOOLS
                                    scope.launch { drawerState.close() }
                                }
                            )
                            NavigationDrawerItem(
                                label = { Text(strings.importPdf) },
                                icon = { Icon(Icons.Filled.UploadFile, null) },
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    importPdfLauncher.launch(arrayOf("application/pdf"))
                                }
                            )
                            NavigationDrawerItem(
                                label = { Text(strings.cloudAndBackup) },
                                icon = { Icon(Icons.Filled.CloudSync, null) },
                                selected = false,
                                onClick = {
                                    selectedTab = BottomTab.SETTINGS
                                    scope.launch { drawerState.close() }
                                }
                            )
                            NavigationDrawerItem(
                                label = { Text(strings.shareApp) },
                                icon = { Icon(Icons.Filled.Share, null) },
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    LocalStorageManager.shareApp(context)
                                }
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "Version 1.0.0 • Privacy-first local PDF processing",
                                style = MaterialTheme.typography.labelSmall,
                                color = lc.secondaryText
                            )
                        }
                    }
                }
            ) {
                LuxuryAppBackground {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val activeOverlay = overlay
                        if (activeOverlay != null) {
                            when (activeOverlay) {
                                is ActiveOverlay.Viewer -> {
                                    PdfViewerScreen(
                                        filePath = activeOverlay.filePath,
                                        onBack = { overlay = null }
                                    )
                                }
                                is ActiveOverlay.Tool -> {
                                    val goBack = { overlay = null }
                                    when (activeOverlay.toolId) {
                                        PdfToolId.COMPRESS -> CompressPdfScreen(vm, activeOverlay.initialFile, goBack)
                                        PdfToolId.RESIZE -> ResizePdfScreen(vm, activeOverlay.initialFile, goBack)
                                        PdfToolId.MERGE -> MergePdfScreen(vm, goBack)
                                        PdfToolId.SPLIT -> SplitPdfScreen(vm, activeOverlay.initialFile, goBack)
                                        PdfToolId.ORGANIZE_PAGES,
                                        PdfToolId.ROTATE_CROP -> OrganizePagesScreen(vm, activeOverlay.initialFile, goBack)
                                        PdfToolId.IMAGE_TO_PDF -> ImageToPdfScreen(vm, goBack)
                                        PdfToolId.PDF_TO_IMAGE -> PdfToImageScreen(vm, activeOverlay.initialFile, goBack)
                                        PdfToolId.EDIT -> EditWatermarkScreen(vm, activeOverlay.initialFile, modeWatermark = false, onBack = goBack)
                                        PdfToolId.WATERMARK,
                                        PdfToolId.PAGE_NUMBERS -> EditWatermarkScreen(vm, activeOverlay.initialFile, modeWatermark = true, onBack = goBack)
                                        PdfToolId.PROTECT -> ProtectUnlockScreen(vm, unlockMode = false, initialFile = activeOverlay.initialFile, onBack = goBack)
                                        PdfToolId.UNLOCK -> ProtectUnlockScreen(vm, unlockMode = true, initialFile = activeOverlay.initialFile, onBack = goBack)
                                        PdfToolId.SIGN -> SignPdfScreen(vm, activeOverlay.initialFile, goBack)
                                        PdfToolId.SCAN,
                                        PdfToolId.OCR_TEXT,
                                        PdfToolId.ID_PASSPORT -> ScannerOcrScreen(vm, initialMode = activeOverlay.toolId, onBack = goBack)
                                        PdfToolId.PDF_VIEWER -> {
                                            if (activeOverlay.initialFile != null) {
                                                PdfViewerScreen(activeOverlay.initialFile.absolutePath, goBack)
                                            } else {
                                                UtilityToolScreen(vm, PdfToolId.METADATA, null, goBack)
                                            }
                                        }
                                        PdfToolId.MORE -> {
                                            selectedTab = BottomTab.TOOLS
                                            overlay = null
                                        }
                                        else -> UtilityToolScreen(vm, activeOverlay.toolId, activeOverlay.initialFile, goBack)
                                    }
                                }
                            }
                        } else {
                            Crossfade(targetState = selectedTab, label = "tabCrossfade") { tab ->
                                when (tab) {
                                    BottomTab.HOME -> HomeScreen(
                                        favouriteCount = favCount,
                                        recentCount = recentCount,
                                        storageSummary = storage,
                                        recentDocs = activeDocs,
                                        favouriteDocs = favDocs,
                                        searchQuery = searchQuery,
                                        onSearchChange = vm::updateSearchQuery,
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onOpenNotifications = { showNotificationsSheet = true },
                                        onOpenProfile = { selectedTab = BottomTab.SETTINGS },
                                        onOpenTool = { id ->
                                            vm.resetToolState()
                                            overlay = ActiveOverlay.Tool(id)
                                        },
                                        onOpenAllTools = { selectedTab = BottomTab.TOOLS },
                                        onOpenFavourites = {
                                            filesInitialTab = 1
                                            selectedTab = BottomTab.FILES
                                        },
                                        onOpenRecent = {
                                            filesInitialTab = 0
                                            selectedTab = BottomTab.FILES
                                        },
                                        onOpenCloudBackup = { selectedTab = BottomTab.SETTINGS },
                                        onOpenStorageSettings = { selectedTab = BottomTab.SETTINGS },
                                        onOpenDoc = { doc -> overlay = ActiveOverlay.Viewer(doc.filePath) }
                                    )
                                    BottomTab.TOOLS -> AllToolsScreen(
                                        onOpenTool = { id ->
                                            vm.resetToolState()
                                            overlay = ActiveOverlay.Tool(id)
                                        }
                                    )
                                    BottomTab.FILES -> FilesScreen(
                                        activeDocs = activeDocs,
                                        favouriteDocs = favDocs,
                                        trashedDocs = trashDocs,
                                        isGridView = prefs.isGridView,
                                        sortMode = FileSortMode.entries.firstOrNull { it.name == prefs.sortMode } ?: FileSortMode.DATE_DESC,
                                        initialFilterTab = filesInitialTab,
                                        onToggleGridView = vm::setGridView,
                                        onChangeSort = vm::setSortMode,
                                        onImportPdf = { importPdfLauncher.launch(arrayOf("application/pdf")) },
                                        onOpenDoc = { doc -> overlay = ActiveOverlay.Viewer(doc.filePath) },
                                        onToggleFav = vm::toggleFavourite,
                                        onRename = vm::renameDocument,
                                        onDuplicate = vm::duplicateDocument,
                                        onTrash = vm::moveToTrash,
                                        onRestore = vm::restoreFromTrash,
                                        onDeletePermanent = vm::deletePermanently,
                                        onEmptyTrash = vm::emptyTrash
                                    )
                                    BottomTab.HISTORY -> HistoryScreen(
                                        entries = history,
                                        onDeleteItem = vm::deleteHistoryItem,
                                        onClearAll = vm::clearHistory,
                                        onOpenPath = { path -> overlay = ActiveOverlay.Viewer(path) }
                                    )
                                    BottomTab.SETTINGS -> SettingsScreen(
                                        prefs = prefs,
                                        storage = storage,
                                        currentUser = currentUser,
                                        cloudBackupsState = cloudBackups,
                                        isSyncingCloud = isSyncingCloud,
                                        onSetTheme = vm::setThemeMode,
                                        onSetLanguage = vm::setLanguageCode,
                                        onSetQuality = vm::setDefaultQuality,
                                        onSetPageSize = vm::setDefaultPageSize,
                                        onSetAutoBackup = vm::setAutoBackupEnabled,
                                        onManualBackup = vm::triggerManualCloudBackup,
                                        onDeleteCloudRecord = vm::deleteCloudBackupRecord,
                                        onClearTempCache = vm::clearTempCache,
                                        onToast = vm::showToast
                                    )
                                }
                            }

                            LuxuryBottomNavigationBar(
                                selectedTab = selectedTab,
                                onSelect = { tab -> selectedTab = tab },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = if (overlay == null) 88.dp else 16.dp)
                                .navigationBarsPadding()
                        )
                    }
                }
            }

            if (showNotificationsSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showNotificationsSheet = false },
                    containerColor = if (lc.isDark) BurgundyDeep else IvoryBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Notifications & Status", style = MaterialTheme.typography.titleLarge, color = lc.primaryHeading)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.OfflinePin, null, tint = StatSuccess)
                            Spacer(Modifier.width(8.dp))
                            Text("All core PDF tools are active offline.", color = lc.primaryHeading)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Security, null, tint = lc.goldAccent)
                            Spacer(Modifier.width(8.dp))
                            Text("Zero background uploads without consent.", color = lc.secondaryText)
                        }
                        history.firstOrNull()?.let { latest ->
                            HorizontalDivider(color = lc.divider)
                            Text("Latest Activity: ${latest.toolName} — ${latest.outputFileName}", style = MaterialTheme.typography.bodySmall, color = lc.primaryHeading)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}
