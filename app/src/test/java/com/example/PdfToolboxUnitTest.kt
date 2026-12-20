package com.example

import com.example.core.i18n.stringsForCode
import com.example.core.pdf.PdfEngine
import com.example.core.storage.LocalStorageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfToolboxUnitTest {

    @Test
    fun parsePageSelection_handlesRangesAndSinglePages() {
        val result = PdfEngine.parsePageSelection("1-3, 5, 8", 10)
        assertEquals(listOf(1, 2, 3, 5, 8), result)
    }

    @Test
    fun parsePageSelection_clampsOutOfBoundsSafely() {
        val result = PdfEngine.parsePageSelection("1-99", 4)
        assertEquals(listOf(1, 2, 3, 4), result)
    }

    @Test
    fun formatBytes_outputsReadableUnits() {
        assertEquals("0 B", LocalStorageManager.formatBytes(0))
        assertEquals("1 KB", LocalStorageManager.formatBytes(1024))
        assertEquals("1.5 MB", LocalStorageManager.formatBytes(1_572_864))
    }

    @Test
    fun localization_supportsEnglishBengaliHindi() {
        assertEquals("PDF Tools", stringsForCode("en").pdfToolsHeading)
        assertEquals("PDF টুলসমূহ", stringsForCode("bn").pdfToolsHeading)
        assertEquals("PDF टूल्स", stringsForCode("hi").pdfToolsHeading)
        assertTrue(stringsForCode("en").developerName == "MUSTAKIM")
        assertTrue(stringsForCode("bn").developerName == "MUSTAKIM")
        assertTrue(stringsForCode("hi").developerName == "MUSTAKIM")
    }
}
