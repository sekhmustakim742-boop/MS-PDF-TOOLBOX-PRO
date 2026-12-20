package com.example.core.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import com.example.core.model.ImageExportFormat
import com.example.core.model.PageSizePreset
import com.example.core.model.PdfOperationResult
import com.example.core.model.ScanFilterMode
import com.example.core.storage.LocalStorageManager
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PdfImageEngine {
    private val renderMutex = Mutex()

    suspend fun renderPageBitmap(file: File, pageIndex: Int, maxWidthPx: Int = 900): Bitmap? {
        if (!file.exists()) return null
        return renderMutex.withLock {
            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex !in 0 until renderer.pageCount) return null
                        renderer.openPage(pageIndex).use { page ->
                            val scale = maxWidthPx.toFloat() / max(1, page.width)
                            val w = max(120, (page.width * scale).roundToInt())
                            val h = max(120, (page.height * scale).roundToInt())
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    fun pdfToImages(
        inputFile: File,
        outputDir: File,
        format: ImageExportFormat,
        quality: Int,
        scale: Float,
        selectedRange: String
    ): PdfOperationResult {
        val outFiles = mutableListOf<File>()
        ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val indices = PdfEngine.parsePageSelection(selectedRange, renderer.pageCount)
                val compressFmt = when (format) {
                    ImageExportFormat.JPG -> Bitmap.CompressFormat.JPEG
                    ImageExportFormat.PNG -> Bitmap.CompressFormat.PNG
                    ImageExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                }
                indices.forEach { pageNum ->
                    renderer.openPage(pageNum - 1).use { page ->
                        val w = max(240, (page.width * scale).roundToInt().coerceAtMost(2800))
                        val h = max(240, (page.height * scale).roundToInt().coerceAtMost(3600))
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                        val imgFile = LocalStorageManager.uniqueFile(
                            outputDir,
                            "${inputFile.nameWithoutExtension}_page_$pageNum.${format.ext}"
                        )
                        FileOutputStream(imgFile).use { fos ->
                            bmp.compress(compressFmt, quality.coerceIn(20, 100), fos)
                        }
                        bmp.recycle()
                        outFiles.add(imgFile)
                    }
                }
            }
        }
        return PdfOperationResult(
            outputFilePath = outFiles.firstOrNull()?.absolutePath ?: inputFile.absolutePath,
            outputFileName = "${outFiles.size} ${format.label} image(s)",
            originalSizeBytes = inputFile.length(),
            outputSizeBytes = outFiles.sumOf { it.length() },
            pageCount = outFiles.size,
            note = "Exported ${outFiles.size} page(s) as ${format.label}.",
            outputFiles = outFiles.map { it.absolutePath }
        )
    }

    fun imagesToPdf(
        context: Context,
        imageUris: List<Uri>,
        outputDir: File,
        outputName: String,
        pageSize: PageSizePreset = PageSizePreset.A4,
        quality: Int = 88,
        marginPt: Float = 24f
    ): PdfOperationResult {
        require(imageUris.isNotEmpty()) { "Select at least one image." }
        val finalName = if (outputName.endsWith(".pdf", true)) outputName else "$outputName.pdf"
        val outFile = LocalStorageManager.uniqueFile(outputDir, finalName)
        var origTotal = 0L

        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            imageUris.forEach { uri ->
                val bmp = decodeSampledBitmap(context, uri, 2000) ?: return@forEach
                origTotal += bmp.byteCount.toLong() / 4L
                val pageRect = PDRectangle(pageSize.widthPt, pageSize.heightPt)
                val page = PDPage(pageRect)
                doc.addPage(page)

                val pdImg = JPEGFactory.createFromImage(doc, bmp, quality.coerceIn(25, 100) / 100f)
                val availW = pageRect.width - marginPt * 2f
                val availH = pageRect.height - marginPt * 2f
                val ratio = min(availW / bmp.width, availH / bmp.height)
                val drawW = bmp.width * ratio
                val drawH = bmp.height * ratio
                val dx = (pageRect.width - drawW) / 2f
                val dy = (pageRect.height - drawH) / 2f

                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(pdImg, dx, dy, drawW, drawH)
                }
                bmp.recycle()
            }
            require(doc.numberOfPages > 0) { "No valid images could be decoded." }
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = origTotal,
                outputSizeBytes = outFile.length(),
                pageCount = doc.numberOfPages,
                note = "Created ${doc.numberOfPages}-page PDF from images."
            )
        }
    }

    fun bitmapsToPdf(
        bitmaps: List<Bitmap>,
        outputDir: File,
        outputName: String,
        pageSize: PageSizePreset = PageSizePreset.A4,
        quality: Int = 90
    ): PdfOperationResult {
        require(bitmaps.isNotEmpty()) { "Capture or import at least one scanned page." }
        val outFile = LocalStorageManager.uniqueFile(
            outputDir,
            if (outputName.endsWith(".pdf", true)) outputName else "$outputName.pdf"
        )
        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            bitmaps.forEach { bmp ->
                val rect = PDRectangle(pageSize.widthPt, pageSize.heightPt)
                val page = PDPage(rect)
                doc.addPage(page)
                val pdImg = JPEGFactory.createFromImage(doc, bmp, quality.coerceIn(25, 100) / 100f)
                val ratio = min((rect.width - 24f) / bmp.width, (rect.height - 24f) / bmp.height)
                val drawW = bmp.width * ratio
                val drawH = bmp.height * ratio
                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(pdImg, (rect.width - drawW) / 2f, (rect.height - drawH) / 2f, drawW, drawH)
                }
            }
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = bitmaps.sumOf { it.byteCount.toLong() / 4L },
                outputSizeBytes = outFile.length(),
                pageCount = doc.numberOfPages,
                note = "Saved ${doc.numberOfPages}-page scanned PDF."
            )
        }
    }

    fun createPassportSheetPdf(
        photo: Bitmap,
        outputDir: File,
        copies: Int = 8
    ): PdfOperationResult {
        val outFile = LocalStorageManager.uniqueFile(outputDir, "passport_sheet_${System.currentTimeMillis()}.pdf")
        PDDocument().use { doc ->
            val rect = PDRectangle.A4
            val page = PDPage(rect)
            doc.addPage(page)
            val pdImg = JPEGFactory.createFromImage(doc, photo, 0.92f)
            // Standard 35x45 mm in points: 99.2 x 127.6 pt
            val cellW = 99.2f
            val cellH = 127.6f
            val cols = 4
            val gap = 16f
            val startX = (rect.width - (cols * cellW + (cols - 1) * gap)) / 2f
            val startY = rect.height - 72f - cellH

            PDPageContentStream(doc, page).use { cs ->
                for (i in 0 until copies.coerceIn(1, 20)) {
                    val c = i % cols
                    val r = i / cols
                    val x = startX + c * (cellW + gap)
                    val y = startY - r * (cellH + gap)
                    if (y < 30f) break
                    cs.drawImage(pdImg, x, y, cellW, cellH)
                    cs.setStrokingColor(180, 180, 180)
                    cs.setLineWidth(0.6f)
                    cs.addRect(x, y, cellW, cellH)
                    cs.stroke()
                }
            }
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = (photo.byteCount / 4).toLong(),
                outputSizeBytes = outFile.length(),
                pageCount = 1,
                note = "Created A4 Passport Photo Sheet ($copies photos at 35×45 mm)."
            )
        }
    }

    fun createIdCardPdf(
        front: Bitmap,
        back: Bitmap?,
        outputDir: File
    ): PdfOperationResult {
        val outFile = LocalStorageManager.uniqueFile(outputDir, "id_card_${System.currentTimeMillis()}.pdf")
        PDDocument().use { doc ->
            val rect = PDRectangle.A4
            val page = PDPage(rect)
            doc.addPage(page)
            // ISO CR-80 ID card: 85.6 × 53.98 mm => 242.6 × 153 pt
            val cardW = 242.6f
            val cardH = 153f
            val cx = (rect.width - cardW) / 2f

            PDPageContentStream(doc, page).use { cs ->
                val frontImg = JPEGFactory.createFromImage(doc, front, 0.92f)
                cs.drawImage(frontImg, cx, rect.height - 230f, cardW, cardH)
                cs.setStrokingColor(160, 160, 160)
                cs.addRect(cx, rect.height - 230f, cardW, cardH)
                cs.stroke()

                if (back != null) {
                    val backImg = JPEGFactory.createFromImage(doc, back, 0.92f)
                    cs.drawImage(backImg, cx, rect.height - 440f, cardW, cardH)
                    cs.addRect(cx, rect.height - 440f, cardW, cardH)
                    cs.stroke()
                }
            }
            doc.save(outFile)
            return PdfOperationResult(
                outputFilePath = outFile.absolutePath,
                outputFileName = outFile.name,
                originalSizeBytes = (front.byteCount / 4).toLong(),
                outputSizeBytes = outFile.length(),
                pageCount = 1,
                note = "Created A4 ID Card layout (85.6 × 54 mm ISO ratio)."
            )
        }
    }

    fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int = 1800): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        val m = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
    }

    fun toGrayscale(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val cm = ColorMatrix().apply { setSaturation(0f) }
        val p = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        c.drawBitmap(src, 0f, 0f, p)
        return out
    }

    fun applyScanFilter(
        src: Bitmap,
        mode: ScanFilterMode,
        brightness: Float = 0f,
        contrast: Float = 1f
    ): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = ColorMatrix()

        when (mode) {
            ScanFilterMode.ORIGINAL -> Unit
            ScanFilterMode.ENHANCED -> {
                cm.set(
                    floatArrayOf(
                        1.25f, 0f, 0f, 0f, 12f,
                        0f, 1.25f, 0f, 0f, 12f,
                        0f, 0f, 1.25f, 0f, 12f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            ScanFilterMode.GRAYSCALE -> cm.setSaturation(0f)
            ScanFilterMode.BLACK_WHITE -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val high = ColorMatrix(
                    floatArrayOf(
                        2.6f, 0f, 0f, 0f, -190f,
                        0f, 2.6f, 0f, 0f, -190f,
                        0f, 0f, 2.6f, 0f, -190f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                gray.postConcat(high)
                cm.set(gray)
            }
        }

        if (brightness != 0f || contrast != 1f) {
            val adj = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, brightness,
                    0f, contrast, 0f, 0f, brightness,
                    0f, 0f, contrast, 0f, brightness,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(adj)
        }

        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }
}
