package com.asnproject.asnpdf.domain.operations

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditableMetadataTest {

    @Test
    fun defaultAndBlankFieldsAreEmpty() {
        assertTrue(EditableMetadata().isEmpty)
        assertTrue(EditableMetadata(title = "  ", keywords = "\n").isEmpty)
    }

    @Test
    fun anyFilledFieldIsNotEmpty() {
        assertFalse(EditableMetadata(title = "Laporan").isEmpty)
        assertFalse(EditableMetadata(producer = "ASN PDF").isEmpty)
    }

    @Test
    fun clearingAllFieldsRestoresEmptyState() {
        val filled = EditableMetadata("a", "b", "c", "d", "e", "f")
        assertFalse(filled.isEmpty)
        assertTrue(EditableMetadata().isEmpty)
    }
}
