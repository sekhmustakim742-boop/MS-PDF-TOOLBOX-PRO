package com.example.core.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.*

enum class PdfToolCategory(val label: String) {
    OPTIMIZE("Optimize & Resize"),
    ORGANIZE("Organize Pages"),
    CONVERT("Convert"),
    EDIT("Edit & Annotate"),
    SECURITY("Security & Sign"),
    SCAN("Scanner & OCR"),
    UTILITIES("Utilities & Tools")
}

enum class PdfToolId(
    val title: String,
    val subtitle: String,
    val category: PdfToolCategory,
    val topColor: Color,
    val bottomColor: Color,
    val isPrimaryHome: Boolean = false
) {
    // 12 Primary Home Grid Tools (exact order matching approved reference)
    COMPRESS("Compress PDF", "Reduce size to target KB/MB", PdfToolCategory.OPTIMIZE, TileCompressTop, TileCompressBot, true),
    MERGE("Merge PDF", "Combine multiple PDFs into one", PdfToolCategory.ORGANIZE, TileMergeTop, TileMergeBot, true),
    SPLIT("Split PDF", "Split by range or extract pages", PdfToolCategory.ORGANIZE, TileSplitTop, TileSplitBot, true),
    RESIZE("Resize PDF", "A4, A3, A5, Letter, Legal, Custom", PdfToolCategory.OPTIMIZE, TileResizeTop, TileResizeBot, true),
    IMAGE_TO_PDF("Image to PDF", "JPG, PNG, WebP images to PDF", PdfToolCategory.CONVERT, TileImgToPdfTop, TileImgToPdfBot, true),
    PDF_TO_IMAGE("PDF to Image", "Export pages as JPG, PNG, WebP", PdfToolCategory.CONVERT, TilePdfToImgTop, TilePdfToImgBot, true),
    EDIT("Edit PDF", "Text, image, draw, header, watermark", PdfToolCategory.EDIT, TileEditTop, TileEditBot, true),
    SCAN("Scan Document", "CameraX scan, filters & OCR", PdfToolCategory.SCAN, TileScanTop, TileScanBot, true),
    PROTECT("Protect PDF", "Encrypt with AES password", PdfToolCategory.SECURITY, TileProtectTop, TileProtectBot, true),
    UNLOCK("Unlock PDF", "Remove password with credential", PdfToolCategory.SECURITY, TileUnlockTop, TileUnlockBot, true),
    SIGN("Sign PDF", "Draw or import digital signature", PdfToolCategory.SECURITY, TileSignTop, TileSignBot, true),
    MORE("More Tools", "Browse all 24+ PDF utilities", PdfToolCategory.UTILITIES, TileMoreTop, TileMoreBot, true),

    // Additional Extended Tools
    ORGANIZE_PAGES("Organize Pages", "Reorder, delete, duplicate, reverse", PdfToolCategory.ORGANIZE, Color(0xFF7C3AED), Color(0xFF4C1D95)),
    ROTATE_CROP("Rotate & Crop", "Rotate pages or adjust crop margins", PdfToolCategory.ORGANIZE, Color(0xFF0EA5E9), Color(0xFF0369A1)),
    TEXT_TO_PDF("Text / HTML to PDF", "Convert TXT or HTML into clean PDF", PdfToolCategory.CONVERT, Color(0xFF14B8A6), Color(0xFF0F766E)),
    PDF_TO_TEXT("PDF to TXT / Extract", "Extract searchable text from PDF", PdfToolCategory.CONVERT, Color(0xFF06B6D4), Color(0xFF0E7490)),
    OFFICE_CONVERT("Office Docs", "DOCX/XLSX/PPTX notice & viewer", PdfToolCategory.CONVERT, Color(0xFF2563EB), Color(0xFF1E3A8A)),
    WATERMARK("Watermark & Stamp", "Diagonal text, headers & footers", PdfToolCategory.EDIT, Color(0xFFEC4899), Color(0xFF9D174D)),
    PAGE_NUMBERS("Page Numbers", "Add numbered footers to all pages", PdfToolCategory.EDIT, Color(0xFFF43F5E), Color(0xFF9F1239)),
    OCR_TEXT("Image OCR", "Extract Latin & Devanagari text", PdfToolCategory.SCAN, Color(0xFF8B5CF6), Color(0xFF5B21B6)),
    ID_PASSPORT("Passport & ID PDF", "ID card & passport photo A4 sheet", PdfToolCategory.SCAN, Color(0xFF10B981), Color(0xFF047857)),
    METADATA("Metadata & Info", "Inspect & edit author, title, size", PdfToolCategory.UTILITIES, Color(0xFFF59E0B), Color(0xFFB45309)),
    EXTRACT_IMAGES("Extract Images", "Save embedded images from PDF", PdfToolCategory.UTILITIES, Color(0xFFEF4444), Color(0xFF991B1B)),
    REPAIR("Repair PDF", "Rebuild xref & save recovered copy", PdfToolCategory.UTILITIES, Color(0xFF6366F1), Color(0xFF3730A3)),
    BATCH_PROCESS("Batch Process", "Bulk compress or watermark PDFs", PdfToolCategory.UTILITIES, Color(0xFFD97706), Color(0xFF78350F)),
    PDF_VIEWER("PDF Preview & Print", "View pages, search & print", PdfToolCategory.UTILITIES, Color(0xFF64748B), Color(0xFF334155))
}

enum class PageSizePreset(val label: String, val widthPt: Float, val heightPt: Float) {
    A4("A4", 595.28f, 841.89f),
    A3("A3", 841.89f, 1190.55f),
    A5("A5", 419.53f, 595.28f),
    LETTER("Letter", 612f, 792f),
    LEGAL("Legal", 612f, 1008f),
    CUSTOM("Custom", 595f, 842f)
}

enum class ImageExportFormat(val label: String, val ext: String, val mime: String) {
    JPG("JPG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WEBP", "webp", "image/webp")
}

enum class FileSortMode(val label: String) {
    DATE_DESC("Newest"),
    NAME_ASC("Name A-Z"),
    SIZE_DESC("Largest")
}

enum class ScanFilterMode(val label: String) {
    ORIGINAL("Original"),
    ENHANCED("Auto Enhance"),
    GRAYSCALE("Grayscale"),
    BLACK_WHITE("B&W Crisp")
}

enum class BottomTab(val route: String) {
    HOME("home"),
    TOOLS("tools"),
    FILES("files"),
    HISTORY("history"),
    SETTINGS("settings")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class PdfOperationResult(
    val outputFilePath: String,
    val outputFileName: String,
    val originalSizeBytes: Long,
    val outputSizeBytes: Long,
    val pageCount: Int,
    val note: String = "",
    val targetMet: Boolean = true,
    val outputFiles: List<String> = emptyList()
)

data class PdfMetadataInfo(
    val title: String = "",
    val author: String = "",
    val subject: String = "",
    val keywords: String = "",
    val creator: String = "",
    val producer: String = "",
    val pageCount: Int = 0,
    val fileSizeBytes: Long = 0L,
    val isEncrypted: Boolean = false,
    val pdfVersion: String = ""
)

data class StorageSummary(
    val freeBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val appFilesBytes: Long = 0L,
    val tempCacheBytes: Long = 0L
)

data class UserPrefs(
    val themeMode: String = "dark",
    val languageCode: String = "en",
    val defaultQuality: Int = 75,
    val defaultPageSize: String = "A4",
    val autoBackupEnabled: Boolean = false,
    val lastBackupEpochMs: Long = 0L,
    val isGridView: Boolean = false,
    val sortMode: String = FileSortMode.DATE_DESC.name
)
