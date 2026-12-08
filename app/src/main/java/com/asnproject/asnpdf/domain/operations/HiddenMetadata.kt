package com.asnproject.asnpdf.domain.operations

import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument

private val PIECE_INFO = COSName.getPDFName("PieceInfo")

/** Membuang metadata tersembunyi: XMP dan PieceInfo pada katalog serta setiap halaman. */
internal fun PDDocument.dropHiddenMetadata() {
    documentCatalog.apply {
        metadata = null
        cosObject.removeItem(PIECE_INFO)
    }
    for (page in pages) {
        page.cosObject.removeItem(PIECE_INFO)
        page.cosObject.removeItem(COSName.METADATA)
    }
}
