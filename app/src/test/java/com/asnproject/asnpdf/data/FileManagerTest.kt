package com.asnproject.asnpdf.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FileManagerTest {

    @Test
    fun formatFileSize_isCorrect() {
        assertEquals("0 B", FileManager.formatFileSize(0))
        assertEquals("0 B", FileManager.formatFileSize(-100))

        assertEquals("100 B", FileManager.formatFileSize(100))
        assertEquals("1023 B", FileManager.formatFileSize(1023))

        assertEquals("1 KB", FileManager.formatFileSize(1024))

        assertEquals("1.46 KB", FileManager.formatFileSize(1500))

        assertEquals("100 KB", FileManager.formatFileSize(102400))

        assertEquals("500 KB", FileManager.formatFileSize(512000))

        assertEquals("1024 KB", FileManager.formatFileSize(1048575))

        assertEquals("1.00 MB", FileManager.formatFileSize(1048576))

        assertEquals("1.50 MB", FileManager.formatFileSize(1572864))

        assertEquals("20.00 MB", FileManager.formatFileSize(20971520))

        assertEquals("25.00 MB", FileManager.formatFileSize(26214400))

        assertEquals("1.00 GB", FileManager.formatFileSize(1073741824))
    }
}
