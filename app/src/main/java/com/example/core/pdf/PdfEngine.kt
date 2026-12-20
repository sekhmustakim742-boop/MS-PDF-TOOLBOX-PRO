package com.example.core.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.core.model.PageSizePreset
import com.example.core.model.PdfMetadataInfo
import com.example.core.model.PdfOperationResult
import com.example.core.storage.LocalStorageManager
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PdfEngine {
    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    initialized = true
                }
            }
        }
    }

    fun getPageCount(file: File, password: String = ""): Int {
        if (!file.exists()) return 0
        return try {
            val doc = if (password.isNotEmpty()) {
                PDDocument.load(file, password, MemoryUsageSetting.setupTempFileOnly())
            } else {
                PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly())
            }
            doc.use { it.numberOfPages }
        } catch (_: Exception) {
            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { it.pageCount }
                }
            } catch (_: Exception) {
                0
            }
        }
    }

    fun isEncrypted(file: File): Boolean {
        return try {
            PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly()).use { it.isEncrypted }
        } catch (e: Exception) {
            e.message?.contains("password", ignoreCase = true) == true ||
                e.javaClass.simpleName.contains("InvalidPassword", ignoreCase = true)
        }
    }

    fun inspectMetadata(file: File, password: String = ""): PdfMetadataInfo {
        return try {
            val doc = if (password.isNotEmpty()) {
                PDDocument.load(file, password, MemoryUsageSetting.setupTempFileOnly())
            } else {
                PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly())
            }
            doc.use { d ->
                val info = d.documentInformation
                PdfMetadataInfo(
                    title = info?.title.orEmpty(),
                    author = info?.author.orEmpty(),
                    subject = info?.subject.orEmpty(),
                    keywords = info?.keywords.orEmpty(),
                    creator = info?.creator.orEmpty(),
                    producer = info?.producer.orEmpty(),
                    pageCount = d.numberOfPages,
                    fileSizeBytes = file.length(),
                    isEncrypted = d.isEncrypted,
                    pdfVersion = d.version.toString()
                )
            }
        } catch (e: Exception) {
            PdfMetadataInfo(
                pageCount = 0,
                fileSizeBytes = file.length(),
                isEncrypted = isEncrypted(file),
                subject = e.message ?: "Unable to read metadata"
            )
        }
    }

    fun editMetadata(
        inputFile: File,
        outputDir: File,
        title: String,
        author: String,
        subject: String,
        keywords: String
    ): PdfOperationResult {
        val outFile = LocalStorageManager.uniqueFile(outputDir, "${inputFile.nameWithoutExtension}_meta.pdf")
        PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            val info = doc.documentInformation
            info.title = title
            info.author = author
            info.subject = subject
            info.keywords = keywords
            info.creator = "MS PDF TOOLBOX PRO by MUSTAKIM"
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = inputFile.length(),
                outputSizeBytes = outFile.length(),
                pageCount = doc.numberOfPages,
                note = "Metadata updated and saved as a new file."
            )
        }
    }

    fun compressPdf(
        inputFile: File,
        outputDir: File,
        targetSizeBytes: Long?,
        qualityPercent: Int,
        dpiScale: Float,
        grayscale: Boolean,
        onProgress: (Float) -> Unit = {}
    ): PdfOperationResult {
        val origSize = inputFile.length()
        val outFile = LocalStorageManager.uniqueFile(outputDir, "${inputFile.nameWithoutExtension}_compressed.pdf")

        // Render pages via PdfRenderer for reliable, predictable compression
        val pageCount = getPageCount(inputFile)
        require(pageCount > 0) { "PDF has no readable pages or is password-protected." }

        fun buildCompressedAt(q: Int, scale: Float, target: File): Long {
            ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { outDoc ->
                        for (i in 0 until renderer.pageCount) {
                            onProgress((i + 1f) / renderer.pageCount)
                            renderer.openPage(i).use { page ->
                                val wPt = page.width.toFloat()
                                val hPt = page.height.toFloat()
                                val bmpW = max(240, (wPt * scale).roundToInt().coerceAtMost(2400))
                                val bmpH = max(240, (hPt * scale).roundToInt().coerceAtMost(3200))
                                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                val processed = if (grayscale) PdfImageEngine.toGrayscale(bmp) else bmp
                                val jpegBytes = ByteArrayOutputStream().use { bos ->
                                    processed.compress(Bitmap.CompressFormat.JPEG, q.coerceIn(12, 95), bos)
                                    bos.toByteArray()
                                }
                                if (processed !== bmp) processed.recycle()
                                bmp.recycle()

                                val pdPage = PDPage(PDRectangle(wPt, hPt))
                                outDoc.addPage(pdPage)
                                val pdImg = PDImageXObject.createFromByteArray(outDoc, jpegBytes, "p$i.jpg")
                                PDPageContentStream(outDoc, pdPage).use { cs ->
                                    cs.drawImage(pdImg, 0f, 0f, wPt, hPt)
                                }
                            }
                        }
                        outDoc.save(target)
                    }
                }
            }
            return target.length()
        }

        val initialQuality = qualityPercent.coerceIn(15, 95)
        val initialScale = dpiScale.coerceIn(0.6f, 2.0f)

        var chosenSize: Long
        var note: String
        var targetMet = true

        if (targetSizeBytes == null || targetSizeBytes <= 0L) {
            chosenSize = buildCompressedAt(initialQuality, initialScale, outFile)
            val savedPct = if (origSize > 0) ((origSize - chosenSize) * 100f / origSize).roundToInt() else 0
            note = if (savedPct >= 0) {
                "Compressed by $savedPct% (${LocalStorageManager.formatBytes(origSize)} → ${LocalStorageManager.formatBytes(chosenSize)})."
            } else {
                "Re-encoded output (${LocalStorageManager.formatBytes(chosenSize)}) is larger than original text-heavy PDF (${LocalStorageManager.formatBytes(origSize)}). Original file preserved."
            }
        } else {
            val attempts = listOf(
                Pair(initialQuality, initialScale),
                Pair(65, 1.35f),
                Pair(50, 1.15f),
                Pair(38, 0.95f),
                Pair(28, 0.80f),
                Pair(20, 0.68f),
                Pair(14, 0.58f)
            ).distinct()

            var bestSize = Long.MAX_VALUE
            var bestParams = attempts.last()
            var achieved = false
            val tempAttempt = File(outputDir, ".compress_tmp_${System.currentTimeMillis()}.pdf")

            try {
                for ((q, s) in attempts) {
                    val sz = buildCompressedAt(q, s, tempAttempt)
                    if (sz < bestSize) {
                        bestSize = sz
                        bestParams = Pair(q, s)
                        tempAttempt.copyTo(outFile, overwrite = true)
                    }
                    if (sz <= targetSizeBytes) {
                        achieved = true
                        bestSize = sz
                        bestParams = Pair(q, s)
                        break
                    }
                }
            } finally {
                tempAttempt.delete()
            }

            chosenSize = outFile.length()
            targetMet = achieved
            note = if (achieved) {
                "Target ${LocalStorageManager.formatBytes(targetSizeBytes)} met at quality ${bestParams.first}% (${LocalStorageManager.formatBytes(chosenSize)})."
            } else {
                "Target ${LocalStorageManager.formatBytes(targetSizeBytes)} could not be reached without severe quality loss for $pageCount page(s). Closest valid output: ${LocalStorageManager.formatBytes(chosenSize)}. Try enabling Grayscale or splitting pages."
            }
        }

        return PdfOperationResult(
            outputFilePath = outFile.absolutePath,
            outputFileName = outFile.name,
            originalSizeBytes = origSize,
            outputSizeBytes = chosenSize,
            pageCount = pageCount,
            note = note,
            targetMet = targetMet
        )
    }

    fun mergePdfs(
        inputFiles: List<File>,
        outputDir: File,
        outputName: String = "merged_${System.currentTimeMillis()}.pdf"
    ): PdfOperationResult {
        require(inputFiles.size >= 2) { "Select at least 2 PDF files to merge." }
        val finalName = if (outputName.endsWith(".pdf", true)) outputName else "$outputName.pdf"
        val outFile = LocalStorageManager.uniqueFile(outputDir, finalName)
        val totalOriginal = inputFiles.sumOf { it.length() }

        val merger = PDFMergerUtility()
        merger.destinationFileName = outFile.absolutePath
        inputFiles.forEach { merger.addSource(it) }
        merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())

        val pages = getPageCount(outFile)
        return PdfOperationResult(
            outputFilePath = outFile.absolutePath,
            outputFileName = outFile.name,
            originalSizeBytes = totalOriginal,
            outputSizeBytes = outFile.length(),
            pageCount = pages,
            note = "Merged ${inputFiles.size} PDFs into $pages pages."
        )
    }

    fun parsePageSelection(spec: String, maxPages: Int): List<Int> {
        if (spec.isBlank()) return (1..maxPages).toList()
        val result = mutableListOf<Int>()
        spec.split(",", ";").map { it.trim() }.filter { it.isNotEmpty() }.forEach { part ->
            if (part.contains("-")) {
                val bounds = part.split("-").mapNotNull { it.trim().toIntOrNull() }
                if (bounds.size == 2) {
                    val start = bounds[0].coerceIn(1, maxPages)
                    val end = bounds[1].coerceIn(1, maxPages)
                    if (start <= end) result.addAll(start..end)
                    else result.addAll(start downTo end)
                }
            } else {
                part.toIntOrNull()?.let { if (it in 1..maxPages) result.add(it) }
            }
        }
        return result.ifEmpty { (1..maxPages).toList() }
    }

    fun splitPdf(
        inputFile: File,
        outputDir: File,
        rangeSpec: String,
        splitEveryPage: Boolean = false
    ): PdfOperationResult {
        val origSize = inputFile.length()
        PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly()).use { src ->
            val maxPages = src.numberOfPages
            require(maxPages > 0) { "PDF contains no pages." }

            if (splitEveryPage) {
                val createdFiles = mutableListOf<File>()
                for (i in 0 until maxPages) {
                    val outFile = LocalStorageManager.uniqueFile(
                        outputDir,
                        "${inputFile.nameWithoutExtension}_page_${i + 1}.pdf"
                    )
                    PDDocument().use { single ->
                        single.importPage(src.getPage(i))
                        single.save(outFile)
                    }
                    createdFiles.add(outFile)
                }
                val first = createdFiles.first()
                return PdfOperationResult(
                    outputFilePath = first.absolutePath,
                    outputFileName = "${createdFiles.size} split PDFs",
                    originalSizeBytes = origSize,
                    outputSizeBytes = createdFiles.sumOf { it.length() },
                    pageCount = maxPages,
                    note = "Split into ${createdFiles.size} individual PDF files.",
                    outputFiles = createdFiles.map { it.absolutePath }
                )
            } else {
                val pages = parsePageSelection(rangeSpec, maxPages)
                val outFile = LocalStorageManager.uniqueFile(
                    outputDir,
                    "${inputFile.nameWithoutExtension}_split.pdf"
                )
                PDDocument().use { outDoc ->
                    pages.forEach { pageNum ->
                        outDoc.importPage(src.getPage(pageNum - 1))
                    }
                    outDoc.save(outFile)
                }
                return PdfOperationResult(
                    outputFilePath = outFile.absolutePath,
                    outputFileName = outFile.name,
                    originalSizeBytes = origSize,
                    outputSizeBytes = outFile.length(),
                    pageCount = pages.size,
                    note = "Extracted ${pages.size} page(s): ${pages.joinToString(", ")}."
                )
            }
        }
    }

    fun resizePdf(
        inputFile: File,
        outputDir: File,
        preset: PageSizePreset,
        customWidthPt: Float,
        customHeightPt: Float,
        landscape: Boolean,
        maintainAspect: Boolean,
        selectedRangeSpec: String
    ): PdfOperationResult {
        val outFile = LocalStorageManager.uniqueFile(outputDir, "${inputFile.nameWithoutExtension}_${preset.label}.pdf")
        val rawW = if (preset == PageSizePreset.CUSTOM) customWidthPt.coerceIn(100f, 3000f) else preset.widthPt
        val rawH = if (preset == PageSizePreset.CUSTOM) customHeightPt.coerceIn(100f, 3000f) else preset.heightPt
        val targetW = if (landscape) max(rawW, rawH) else min(rawW, rawH)
        val targetH = if (landscape) min(rawW, rawH) else max(rawW, rawH)

        val totalPages = getPageCount(inputFile)
        val targetIndices = parsePageSelection(selectedRangeSpec, totalPages).toSet()

        ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { outDoc ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val shouldResize = (i + 1) in targetIndices
                            val wPt = if (shouldResize) targetW else page.width.toFloat()
                            val hPt = if (shouldResize) targetH else page.height.toFloat()

                            val bmp = Bitmap.createBitmap(
                                max(600, (page.width * 1.5f).roundToInt().coerceAtMost(2000)),
                                max(600, (page.height * 1.5f).roundToInt().coerceAtMost(2600)),
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            val pdImg = JPEGFactory.createFromImage(outDoc, bmp, 0.88f)
                            bmp.recycle()

                            val newPage = PDPage(PDRectangle(wPt, hPt))
                            outDoc.addPage(newPage)
                            PDPageContentStream(outDoc, newPage).use { cs ->
                                if (maintainAspect) {
                                    val srcRatio = page.width.toFloat() / page.height.toFloat()
                                    val dstRatio = wPt / hPt
                                    val drawW: Float
                                    val drawH: Float
                                    if (srcRatio > dstRatio) {
                                        drawW = wPt
                                        drawH = wPt / srcRatio
                                    } else {
                                        drawH = hPt
                                        drawW = hPt * srcRatio
                                    }
                                    val dx = (wPt - drawW) / 2f
                                    val dy = (hPt - drawH) / 2f
                                    cs.drawImage(pdImg, dx, dy, drawW, drawH)
                                } else {
                                    cs.drawImage(pdImg, 0f, 0f, wPt, hPt)
                                }
                            }
                        }
                    }
                    outDoc.save(outFile)
                }
            }
        }

        return PdfOperationResult(
            outputFilePath = outFile.absolutePath,
            outputFileName = outFile.name,
            originalSizeBytes = inputFile.length(),
            outputSizeBytes = outFile.length(),
            pageCount = totalPages,
            note = "Resized to ${preset.label} (${targetW.roundToInt()}×${targetH.roundToInt()} pt)."
        )
    }

    fun organizePages(
        inputFile: File,
        outputDir: File,
        pageOrder1Based: List<Int>,
        rotationsDeg: Map<Int, Int> = emptyMap(),
        blankAfterIndices: Set<Int> = emptySet(),
        cropMarginPt: Float = 0f
    ): PdfOperationResult {
        val outFile = LocalStorageManager.uniqueFile(outputDir, "${inputFile.nameWithoutExtension}_organized.pdf")
        PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly()).use { src ->
            PDDocument().use { outDoc ->
                pageOrder1Based.forEachIndexed { pos, pageNum ->
                    if (pageNum in 1..src.numberOfPages) {
                        val imported = outDoc.importPage(src.getPage(pageNum - 1))
                        val extraRot = rotationsDeg[pos] ?: 0
                        if (extraRot != 0) {
                            imported.rotation = (imported.rotation + extraRot) % 360
                        }
                        if (cropMarginPt > 0f) {
                            val mb = imported.mediaBox
                            val safeMargin = cropMarginPt.coerceAtMost(min(mb.width, mb.height) / 4f)
                            imported.cropBox = PDRectangle(
                                mb.lowerLeftX + safeMargin,
                                mb.lowerLeftY + safeMargin,
                                mb.width - safeMargin * 2f,
                                mb.height - safeMargin * 2f
                            )
                        }
                        if (pos in blankAfterIndices) {
                            outDoc.addPage(PDPage(imported.mediaBox))
                        }
                    }
                }
                if (outDoc.numberOfPages == 0) {
                    outDoc.addPage(PDPage(PDRectangle.A4))
                }
                outDoc.save(outFile)
                return PdfOperationResult(
                    outputFilePath = outFile.absolutePath,
                    outputFileName = outFile.name,
                    originalSizeBytes = inputFile.length(),
                    outputSizeBytes = outFile.length(),
                    pageCount = outDoc.numberOfPages,
                    note = "Organized ${outDoc.numberOfPages} page(s) safely."
                )
            }
        }
    }

    fun protectPdf(
        inputFile: File,
        outputDir: File,
        userPassword: String,
        ownerPassword: String,
        allowPrinting: Boolean = true,
        allowCopying: Boolean = false,
        allowModifying: Boolean = false
    ): PdfOperationResult {
        require(userPassword.isNotBlank()) { "Please enter a password to protect this PDF." }
        val outFile = LocalStorageManager.uniqueFile(outputDir, "${inputFile.nameWithoutExtension}_protected.pdf")
        PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            val ap = AccessPermission().apply {
                setCanPrint(allowPrinting)
                setCanExtractContent(allowCopying)
                setCanModify(allowModifying)
            }
            val spp = StandardProtectionPolicy(
                ownerPassword.ifBlank { userPassword },
                userPassword,
                ap
            ).apply {
                encryptionKeyLength = 128
                permissions = ap
            }
            doc.protect(spp)
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = inputFile.length(),
                outputSizeBytes = outFile.length(),
                pageCount = doc.numberOfPages,
                note = "Protected with 128-bit encryption. Password was not stored anywhere."
            )
        }
    }

    fun unlockPdf(inputFile: File, outputDir: File, password: String): PdfOperationResult {
        require(password.isNotEmpty()) { "Enter the PDF password to unlock it." }
        val outFile = LocalStorageManager.uniqueFile(outputDir, "${inputFile.nameWithoutExtension}_unlocked.pdf")
        PDDocument.load(inputFile, password, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = inputFile.length(),
                outputSizeBytes = outFile.length(),
                pageCount = doc.numberOfPages,
                note = "Password removed using authorized credential."
            )
        }
    }

    fun addWatermarkHeaderFooter(
        inputFile: File,
        outputDir: File,
        watermarkText: String,
        headerText: String,
        footerText: String,
        addPageNumbers: Boolean,
        opacity: Float = 0.25f,
        fontSize: Float = 42f
    ): PdfOperationResult {
        val outFile = LocalStorageManager.uniqueFile(outputDir, "${inputFile.nameWithoutExtension}_stamped.pdf")
        PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            val font = PDType1Font.HELVETICA_BOLD
            val total = doc.numberOfPages
            for (i in 0 until total) {
                val page = doc.getPage(i)
                val box = page.mediaBox
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    if (watermarkText.isNotBlank()) {
                        val gs = PDExtendedGraphicsState()
                        gs.nonStrokingAlphaConstant = opacity.coerceIn(0.08f, 0.85f)
                        cs.setGraphicsStateParameters(gs)
                        cs.setNonStrokingColor(147, 18, 46)
                        cs.beginText()
                        cs.setFont(font, fontSize.coerceIn(14f, 72f))
                        val safeWm = sanitizeAscii(watermarkText)
                        val cx = box.width / 2f
                        val cy = box.height / 2f
                        cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(35.0), cx - safeWm.length * fontSize * 0.22f, cy - 20f))
                        cs.showText(safeWm)
                        cs.endText()

                        val resetGs = PDExtendedGraphicsState()
                        resetGs.nonStrokingAlphaConstant = 1f
                        cs.setGraphicsStateParameters(resetGs)
                    }
                    cs.setNonStrokingColor(60, 20, 30)
                    if (headerText.isNotBlank()) {
                        cs.beginText()
                        cs.setFont(PDType1Font.HELVETICA, 10f)
                        cs.newLineAtOffset(36f, box.height - 24f)
                        cs.showText(sanitizeAscii(headerText))
                        cs.endText()
                    }
                    val footerLine = buildString {
                        if (footerText.isNotBlank()) append(sanitizeAscii(footerText))
                        if (addPageNumbers) {
                            if (isNotEmpty()) append("   |   ")
                            append("Page ${i + 1} of $total")
                        }
                    }
                    if (footerLine.isNotBlank()) {
                        cs.beginText()
                        cs.setFont(PDType1Font.HELVETICA, 10f)
                        cs.newLineAtOffset(36f, 18f)
                        cs.showText(footerLine)
                        cs.endText()
                    }
                }
            }
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = inputFile.length(),
                outputSizeBytes = outFile.length(),
                pageCount = total,
                note = "Applied watermark/header/footer/page numbers to $total page(s)."
            )
        }
    }

    fun overlayBitmapOnPage(
        inputFile: File,
        outputDir: File,
        overlayBitmap: Bitmap,
        pageIndex: Int,
        xRatio: Float = 0.5f,
        yRatio: Float = 0.15f,
        widthRatio: Float = 0.35f,
        suffix: String = "signed"
    ): PdfOperationResult {
        val outFile = LocalStorageManager.uniqueFile(outputDir, "${inputFile.nameWithoutExtension}_$suffix.pdf")
        PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            val idx = pageIndex.coerceIn(0, max(0, doc.numberOfPages - 1))
            val page = doc.getPage(idx)
            val box = page.mediaBox
            val pdImg = LosslessFactory.createFromImage(doc, overlayBitmap)

            val drawW = box.width * widthRatio.coerceIn(0.08f, 1.0f)
            val aspect = overlayBitmap.height.toFloat() / max(1, overlayBitmap.width)
            val drawH = (drawW * aspect).coerceAtMost(box.height)
            val drawX = (box.width - drawW) * xRatio.coerceIn(0f, 1f)
            val drawY = (box.height - drawH) * yRatio.coerceIn(0f, 1f)

            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                cs.drawImage(pdImg, drawX, drawY, drawW, drawH)
            }
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = inputFile.length(),
                outputSizeBytes = outFile.length(),
                pageCount = doc.numberOfPages,
                note = "Overlay applied to page ${idx + 1}."
            )
        }
    }

    fun addTextAnnotationOnPage(
        inputFile: File,
        outputDir: File,
        pageIndex: Int,
        text: String,
        fontSize: Float = 16f,
        xRatio: Float = 0.08f,
        yRatio: Float = 0.85f,
        colorRgb: Triple<Int, Int, Int> = Triple(112, 14, 38),
        redactBox: Boolean = false
    ): PdfOperationResult {
        val outFile = LocalStorageManager.uniqueFile(outputDir, "${inputFile.nameWithoutExtension}_edited.pdf")
        PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            val idx = pageIndex.coerceIn(0, max(0, doc.numberOfPages - 1))
            val page = doc.getPage(idx)
            val box = page.mediaBox
            PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                val px = box.width * xRatio.coerceIn(0.02f, 0.9f)
                val py = box.height * yRatio.coerceIn(0.05f, 0.95f)
                if (redactBox) {
                    cs.setNonStrokingColor(0, 0, 0)
                    cs.addRect(px, py - 10f, box.width * 0.45f, fontSize + 18f)
                    cs.fill()
                }
                if (text.isNotBlank()) {
                    cs.setNonStrokingColor(colorRgb.first, colorRgb.second, colorRgb.third)
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA_BOLD, fontSize.coerceIn(8f, 64f))
                    cs.newLineAtOffset(px, py)
                    cs.showText(sanitizeAscii(text))
                    cs.endText()
                }
            }
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = inputFile.length(),
                outputSizeBytes = outFile.length(),
                pageCount = doc.numberOfPages,
                note = "Edit saved to page ${idx + 1}."
            )
        }
    }

    fun extractText(inputFile: File, password: String = ""): String {
        val doc = if (password.isNotEmpty()) {
            PDDocument.load(inputFile, password, MemoryUsageSetting.setupTempFileOnly())
        } else {
            PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly())
        }
        return doc.use { PDFTextStripper().getText(it).trim() }
    }

    fun textToPdf(
        rawText: String,
        outputDir: File,
        fileName: String,
        isHtml: Boolean = false,
        pageSize: PageSizePreset = PageSizePreset.A4,
        fontSize: Float = 12f
    ): PdfOperationResult {
        val cleaned = if (isHtml) {
            rawText
                .replace(Regex("(?is)<style.*?</style>"), "")
                .replace(Regex("(?is)<script.*?</script>"), "")
                .replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</li>|</h[1-6]>"), "\n")
                .replace(Regex("<[^>]+>"), "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
        } else rawText

        val outFile = LocalStorageManager.uniqueFile(
            outputDir,
            if (fileName.endsWith(".pdf", true)) fileName else "$fileName.pdf"
        )
        val rect = PDRectangle(pageSize.widthPt, pageSize.heightPt)
        val margin = 48f
        val lineHeight = fontSize * 1.45f
        val maxChars = ((rect.width - margin * 2f) / (fontSize * 0.52f)).toInt().coerceAtLeast(20)

        val wrappedLines = mutableListOf<String>()
        cleaned.lines().forEach { line ->
            val safe = sanitizeAscii(line)
            if (safe.isEmpty()) {
                wrappedLines.add("")
            } else {
                var remaining = safe
                while (remaining.length > maxChars) {
                    val splitAt = remaining.lastIndexOf(' ', maxChars).let { if (it > 0) it else maxChars }
                    wrappedLines.add(remaining.substring(0, splitAt))
                    remaining = remaining.substring(splitAt).trimStart()
                }
                wrappedLines.add(remaining)
            }
        }
        if (wrappedLines.isEmpty()) wrappedLines.add("(Empty document)")

        val linesPerPage = ((rect.height - margin * 2f) / lineHeight).toInt().coerceAtLeast(5)
        val chunks = wrappedLines.chunked(linesPerPage)

        PDDocument().use { doc ->
            chunks.forEach { pageLines ->
                val page = PDPage(rect)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, fontSize)
                    cs.newLineAtOffset(margin, rect.height - margin - fontSize)
                    pageLines.forEach { l ->
                        cs.showText(l)
                        cs.newLineAtOffset(0f, -lineHeight)
                    }
                    cs.endText()
                }
            }
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = rawText.toByteArray().size.toLong(),
                outputSizeBytes = outFile.length(),
                pageCount = doc.numberOfPages,
                note = "Created ${doc.numberOfPages}-page PDF from ${if (isHtml) "HTML" else "Text"}. Note: standard Latin font used."
            )
        }
    }

    fun extractImagesFromPdf(inputFile: File, outputDir: File): PdfOperationResult {
        val saved = mutableListOf<File>()
        PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            doc.pages.forEachIndexed { pageIdx, page ->
                val resources = page.resources ?: return@forEachIndexed
                resources.xObjectNames.forEach { name: COSName ->
                    val xObj = resources.getXObject(name)
                    if (xObj is PDImageXObject) {
                        val bmp = xObj.image
                        if (bmp != null) {
                            val imgFile = LocalStorageManager.uniqueFile(
                                outputDir,
                                "${inputFile.nameWithoutExtension}_p${pageIdx + 1}_${saved.size + 1}.jpg"
                            )
                            FileOutputStream(imgFile).use { fos ->
                                bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                            }
                            bmp.recycle()
                            saved.add(imgFile)
                        }
                    }
                }
            }
            return PdfOperationResult(
                outputFilePath = saved.firstOrNull()?.absolutePath ?: inputFile.absolutePath,
                outputFileName = if (saved.isNotEmpty()) "${saved.size} extracted image(s)" else "No embedded images found",
                originalSizeBytes = inputFile.length(),
                outputSizeBytes = saved.sumOf { it.length() },
                pageCount = doc.numberOfPages,
                note = if (saved.isNotEmpty()) "Saved ${saved.size} image(s) to app exports." else "No raster images found inside this PDF.",
                outputFiles = saved.map { it.absolutePath }
            )
        }
    }

    fun repairPdf(inputFile: File, outputDir: File): PdfOperationResult {
        val outFile = LocalStorageManager.uniqueFile(outputDir, "${inputFile.nameWithoutExtension}_repaired.pdf")
        PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = inputFile.length(),
                outputSizeBytes = outFile.length(),
                pageCount = doc.numberOfPages,
                note = "Rebuilt PDF structure and saved recovered copy (${doc.numberOfPages} pages)."
            )
        }
    }

    private fun sanitizeAscii(input: String): String {
        return buildString {
            for (ch in input) {
                if (ch.code in 32..126) append(ch)
                else if (ch == '\t') append("    ")
                else append(' ')
            }
        }
    }
}
