package com.example.core.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.core.model.StorageSummary
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.DecimalFormat

object LocalStorageManager {
    private const val PDFS_DIR = "pdfs"
    private const val EXPORTS_DIR = "exports"
    private const val SHARED_CACHE = "shared"

    fun getPdfsDir(context: Context): File =
        File(context.filesDir, PDFS_DIR).apply { if (!exists()) mkdirs() }

    fun getExportsDir(context: Context): File =
        File(context.filesDir, EXPORTS_DIR).apply { if (!exists()) mkdirs() }

    fun getSharedCacheDir(context: Context): File =
        File(context.cacheDir, SHARED_CACHE).apply { if (!exists()) mkdirs() }

    fun uniqueFile(dir: File, desiredName: String): File {
        val safeName = desiredName
            .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .trim()
            .ifBlank { "document_${System.currentTimeMillis()}.pdf" }
        val dot = safeName.lastIndexOf('.')
        val base = if (dot > 0) safeName.substring(0, dot) else safeName
        val ext = if (dot > 0) safeName.substring(dot) else ".pdf"

        var candidate = File(dir, "$base$ext")
        var idx = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_$idx$ext")
            idx++
        }
        return candidate
    }

    fun copyUriToInternalFile(context: Context, uri: Uri, dir: File = getPdfsDir(context), fallbackExt: String = "pdf"): File {
        val name = queryDisplayName(context, uri) ?: "imported_${System.currentTimeMillis()}.$fallbackExt"
        val dest = uniqueFile(dir, name)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output, bufferSize = 16 * 1024)
            }
        } ?: throw IllegalStateException("Unable to open selected file stream.")
        return dest
    }

    fun saveFileToSafUri(context: Context, sourceFile: File, targetUri: Uri) {
        require(sourceFile.exists()) { "Output file no longer exists." }
        context.contentResolver.openOutputStream(targetUri)?.use { output ->
            FileInputStream(sourceFile).use { input ->
                input.copyTo(output, bufferSize = 16 * 1024)
            }
        } ?: throw IllegalStateException("Unable to open destination file for writing.")
    }

    fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun computeSha256Short(file: File): String {
        if (!file.exists()) return "00000000"
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            var read = input.read(buf)
            while (read > 0) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.take(32)
    }

    fun getStorageSummary(context: Context): StorageSummary {
        val stat = StatFs(context.filesDir.absolutePath)
        val freeBytes = stat.availableBytes
        val totalBytes = stat.totalBytes
        val appFilesBytes = dirSize(getPdfsDir(context)) + dirSize(getExportsDir(context))
        val tempCacheBytes = dirSize(context.cacheDir)
        return StorageSummary(
            freeBytes = freeBytes,
            totalBytes = totalBytes,
            appFilesBytes = appFilesBytes,
            tempCacheBytes = tempCacheBytes
        )
    }

    fun clearTempCache(context: Context): Long {
        val before = dirSize(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        return before
    }

    private fun dirSize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val df = DecimalFormat("0.#")
        return when {
            bytes >= 1_073_741_824L -> "${df.format(bytes / 1_073_741_824.0)} GB"
            bytes >= 1_048_576L -> "${df.format(bytes / 1_048_576.0)} MB"
            bytes >= 1_024L -> "${df.format(bytes / 1_024.0)} KB"
            else -> "$bytes B"
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String = "application/pdf") {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }

    fun shareApp(context: Context) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Check out MS PDF TOOLBOX PRO — Complete Offline PDF Toolbox developed by MUSTAKIM."
            )
        }
        context.startActivity(Intent.createChooser(intent, "Share MS PDF TOOLBOX PRO"))
    }

    fun printPdf(context: Context, file: File) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("No destination file descriptor.")
                    return
                }
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message ?: "Print failed")
                }
            }
        }
        printManager.print("MS_PDF_${file.nameWithoutExtension}", adapter, null)
    }
}
