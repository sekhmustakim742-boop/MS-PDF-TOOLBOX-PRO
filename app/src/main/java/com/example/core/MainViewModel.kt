package com.example.core

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.backup.BackupSyncWorker
import com.example.core.backup.CloudBackupRecord
import com.example.core.backup.CloudBackupRepository
import com.example.core.database.AppDatabase
import com.example.core.database.DocumentEntity
import com.example.core.database.HistoryEntity
import com.example.core.model.FileSortMode
import com.example.core.model.PdfOperationResult
import com.example.core.model.PdfToolId
import com.example.core.model.StorageSummary
import com.example.core.model.UiState
import com.example.core.model.UserPrefs
import com.example.core.pdf.PdfEngine
import com.example.core.storage.LocalStorageManager
import com.example.core.storage.PreferencesRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ToolRunnerState(
    val isRunning: Boolean = false,
    val progress: Float = 0f,
    val statusText: String = "",
    val result: PdfOperationResult? = null,
    val error: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val docDao = db.documentDao()
    private val historyDao = db.historyDao()
    val prefsRepo = PreferencesRepository(application)

    private val _storageSummary = MutableStateFlow(StorageSummary())
    val storageSummary: StateFlow<StorageSummary> = _storageSummary.asStateFlow()

    private val _toolState = MutableStateFlow(ToolRunnerState())
    val toolState: StateFlow<ToolRunnerState> = _toolState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _cloudBackups = MutableStateFlow<UiState<List<CloudBackupRecord>>>(UiState.Success(emptyList()))
    val cloudBackups: StateFlow<UiState<List<CloudBackupRecord>>> = _cloudBackups.asStateFlow()

    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud: StateFlow<Boolean> = _isSyncingCloud.asStateFlow()

    private var activeJob: Job? = null
    private var cloudObserveJob: Job? = null

    val prefs: StateFlow<UserPrefs> = prefsRepo.prefsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPrefs()
    )

    val activeDocuments: StateFlow<List<DocumentEntity>> = combine(
        docDao.observeActiveDocuments(),
        prefs
    ) { docs, p ->
        when (p.sortMode) {
            FileSortMode.NAME_ASC.name -> docs.sortedBy { it.name.lowercase() }
            FileSortMode.SIZE_DESC.name -> docs.sortedByDescending { it.sizeBytes }
            else -> docs.sortedByDescending { it.updatedAt }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favouriteDocuments: StateFlow<List<DocumentEntity>> = docDao.observeFavouriteDocuments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedDocuments: StateFlow<List<DocumentEntity>> = docDao.observeTrashedDocuments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favouriteCount: StateFlow<Int> = docDao.observeFavouriteCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val recentCount: StateFlow<Int> = docDao.observeRecentCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val historyEntries: StateFlow<List<HistoryEntity>> = historyDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        PdfEngine.init(application)
        refreshStorageSummary()
    }

    fun refreshStorageSummary() {
        viewModelScope.launch(Dispatchers.IO) {
            _storageSummary.value = LocalStorageManager.getStorageSummary(getApplication())
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun resetToolState() {
        activeJob?.cancel()
        _toolState.value = ToolRunnerState()
    }

    fun cancelActiveTool() {
        activeJob?.cancel()
        _toolState.value = _toolState.value.copy(
            isRunning = false,
            statusText = "Operation cancelled",
            error = null
        )
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch { prefsRepo.setLanguageCode(code) }
    }

    fun setDefaultQuality(q: Int) {
        viewModelScope.launch { prefsRepo.setDefaultQuality(q) }
    }

    fun setDefaultPageSize(size: String) {
        viewModelScope.launch { prefsRepo.setDefaultPageSize(size) }
    }

    fun setGridView(isGrid: Boolean) {
        viewModelScope.launch { prefsRepo.setGridView(isGrid) }
    }

    fun setSortMode(mode: FileSortMode) {
        viewModelScope.launch { prefsRepo.setSortMode(mode.name) }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoBackupEnabled(enabled)
            if (enabled && Firebase.auth.currentUser != null) {
                BackupSyncWorker.enqueueIfConsented(getApplication())
            }
        }
    }

    fun clearTempCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = LocalStorageManager.clearTempCache(getApplication())
            refreshStorageSummary()
            _toastMessage.value = "Cleared ${LocalStorageManager.formatBytes(freed)} temporary files."
        }
    }

    fun importPdfFromUri(uri: Uri, onImported: ((DocumentEntity) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                val doc = withContext(Dispatchers.IO) {
                    val file = LocalStorageManager.copyUriToInternalFile(getApplication(), uri)
                    val pages = PdfEngine.getPageCount(file)
                    val encrypted = PdfEngine.isEncrypted(file)
                    val hash = LocalStorageManager.computeSha256Short(file)
                    val entity = DocumentEntity(
                        name = file.name,
                        filePath = file.absolutePath,
                        sizeBytes = file.length(),
                        pageCount = pages,
                        sha256Hash = hash,
                        isEncrypted = encrypted,
                        lastToolUsed = "IMPORT"
                    )
                    val id = docDao.insert(entity)
                    entity.copy(id = id)
                }
                refreshStorageSummary()
                _toastMessage.value = "Imported ${doc.name}"
                onImported?.invoke(doc)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _toastMessage.value = "Import failed: ${e.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    fun runPdfOperation(
        toolId: PdfToolId,
        inputLabel: String,
        initialStatus: String = "Processing PDF...",
        block: suspend (onProgress: (Float) -> Unit) -> PdfOperationResult
    ) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _toolState.value = ToolRunnerState(isRunning = true, progress = 0.05f, statusText = initialStatus)
            try {
                val result = withContext(Dispatchers.IO) {
                    block { p ->
                        _toolState.value = _toolState.value.copy(progress = p.coerceIn(0.05f, 0.98f))
                    }
                }
                withContext(Dispatchers.IO) {
                    val outFile = File(result.outputFilePath)
                    if (outFile.exists() && outFile.extension.equals("pdf", ignoreCase = true)) {
                        val hash = LocalStorageManager.computeSha256Short(outFile)
                        val existing = docDao.getByPath(outFile.absolutePath)
                        if (existing == null) {
                            docDao.insert(
                                DocumentEntity(
                                    name = outFile.name,
                                    filePath = outFile.absolutePath,
                                    sizeBytes = outFile.length(),
                                    pageCount = result.pageCount,
                                    sha256Hash = hash,
                                    isEncrypted = toolId == PdfToolId.PROTECT,
                                    lastToolUsed = toolId.name
                                )
                            )
                        }
                    }
                    historyDao.insert(
                        HistoryEntity(
                            toolName = toolId.title,
                            inputFileName = inputLabel,
                            outputFileName = result.outputFileName,
                            outputFilePath = result.outputFilePath,
                            originalSizeBytes = result.originalSizeBytes,
                            outputSizeBytes = result.outputSizeBytes,
                            pageCount = result.pageCount,
                            status = if (result.targetMet) "SUCCESS" else "WARNING",
                            note = result.note
                        )
                    )
                }
                refreshStorageSummary()
                _toolState.value = ToolRunnerState(
                    isRunning = false,
                    progress = 1f,
                    statusText = "Done",
                    result = result
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.IO) {
                    historyDao.insert(
                        HistoryEntity(
                            toolName = toolId.title,
                            inputFileName = inputLabel,
                            outputFileName = "—",
                            outputFilePath = "",
                            originalSizeBytes = 0L,
                            outputSizeBytes = 0L,
                            pageCount = 0,
                            status = "FAILED",
                            note = e.localizedMessage ?: "Operation failed"
                        )
                    )
                }
                _toolState.value = ToolRunnerState(
                    isRunning = false,
                    progress = 0f,
                    error = e.localizedMessage ?: "Unable to process PDF. Check password or file integrity."
                )
            }
        }
    }

    fun toggleFavourite(doc: DocumentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            docDao.setFavourite(doc.id, !doc.isFavourite)
        }
    }

    fun renameDocument(doc: DocumentEntity, newNameRaw: String) {
        val clean = newNameRaw.trim().replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
        if (clean.isBlank()) return
        val finalName = if (clean.endsWith(".pdf", true)) clean else "$clean.pdf"
        viewModelScope.launch(Dispatchers.IO) {
            val oldFile = File(doc.filePath)
            if (oldFile.exists() && oldFile.parentFile != null) {
                val target = LocalStorageManager.uniqueFile(oldFile.parentFile!!, finalName)
                if (oldFile.renameTo(target)) {
                    docDao.rename(doc.id, target.name, target.absolutePath)
                    _toastMessage.value = "Renamed to ${target.name}"
                }
            }
        }
    }

    fun duplicateDocument(doc: DocumentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val src = File(doc.filePath)
            if (!src.exists()) return@launch
            val copyFile = LocalStorageManager.uniqueFile(LocalStorageManager.getPdfsDir(getApplication()), src.name)
            src.copyTo(copyFile)
            docDao.insert(
                doc.copy(
                    id = 0L,
                    name = copyFile.name,
                    filePath = copyFile.absolutePath,
                    sizeBytes = copyFile.length(),
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    lastToolUsed = "COPY"
                )
            )
            refreshStorageSummary()
            _toastMessage.value = "Duplicated as ${copyFile.name}"
        }
    }

    fun moveToTrash(doc: DocumentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            docDao.moveToTrash(doc.id)
            _toastMessage.value = "Moved ${doc.name} to Recycle Bin"
        }
    }

    fun restoreFromTrash(doc: DocumentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            docDao.restoreFromTrash(doc.id)
            _toastMessage.value = "Restored ${doc.name}"
        }
    }

    fun deletePermanently(doc: DocumentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            File(doc.filePath).delete()
            docDao.deletePermanently(doc.id)
            refreshStorageSummary()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            val trashed = trashedDocuments.value
            trashed.forEach { File(it.filePath).delete() }
            docDao.emptyTrash()
            refreshStorageSummary()
            _toastMessage.value = "Recycle Bin emptied."
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            historyDao.deleteById(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            historyDao.clearAll()
        }
    }

    // --- Optional Google Cloud Backup Metadata Sync ---
    fun attachCloudObserver(uid: String?) {
        cloudObserveJob?.cancel()
        if (uid.isNullOrBlank()) {
            _cloudBackups.value = UiState.Success(emptyList())
            return
        }
        val repo = CloudBackupRepository(getApplication())
        cloudObserveJob = viewModelScope.launch {
            _cloudBackups.value = UiState.Loading
            repo.observeBackupRecords(uid)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    _cloudBackups.value = UiState.Error(
                        (firestoreError ?: error).localizedMessage ?: "Unable to load cloud backup records."
                    )
                }
                .collect { list ->
                    _cloudBackups.value = UiState.Success(list)
                }
        }
    }

    fun triggerManualCloudBackup() {
        val user = Firebase.auth.currentUser
        if (user == null) {
            _toastMessage.value = "Please sign in with Google first."
            return
        }
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                val repo = CloudBackupRepository(getApplication())
                val p = prefs.value
                repo.syncUserProfile(
                    displayName = user.displayName ?: "MS PDF User",
                    autoBackupEnabled = p.autoBackupEnabled,
                    defaultQuality = p.defaultQuality,
                    defaultPageSize = p.defaultPageSize,
                    preferredLanguage = p.languageCode
                )
                val docs = activeDocuments.value.take(25)
                var synced = 0
                var failed = 0
                docs.forEach { doc ->
                    val res = repo.backupDocumentMetadata(doc, "Manual backup metadata sync")
                    if (res.isSuccess) synced++ else failed++
                }
                prefsRepo.setLastBackupTime(System.currentTimeMillis())
                _toastMessage.value = if (failed == 0) {
                    "Synced metadata for $synced file(s) to Cloud Firestore."
                } else {
                    "Synced $synced file(s), $failed failed. Check network or retry."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _toastMessage.value = "Backup failed: ${e.localizedMessage ?: "Error"}"
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun deleteCloudBackupRecord(backupId: String) {
        viewModelScope.launch {
            val repo = CloudBackupRepository(getApplication())
            val res = repo.deleteBackupRecord(backupId)
            _toastMessage.value = if (res.isSuccess) "Removed backup metadata." else "Failed to remove record."
        }
    }
}
