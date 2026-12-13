package com.pricetrace.receiptocr.gemini

import com.pricetrace.receiptscanner.domain.BoundingBox
import com.pricetrace.receiptscanner.ocr.OcrLine

/**
 * Use exactly the OCR line, never surrounding padding. If another line overlaps or
 * cannot be located, preserve the allowed text but omit the image for this target.
 */
internal fun isolatedEvidenceBounds(
    line: OcrLine,
    pageLines: List<OcrLine>,
    expectedText: String?,
    width: Int,
    height: Int,
): BoundingBox? {
    if (line.text != expectedText) return null
    val box = line.boundingBox ?: return null
    if (box.left < 0 || box.top < 0 || box.right > width || box.bottom > height ||
        box.width <= 0 || box.height <= 0 || (box.width == width && box.height == height)
    ) return null
    for (other in pageLines) {
        if (other === line) continue
        if (other.id == line.id) return null
        val adjacent = other.boundingBox ?: return null
        if (adjacent.width <= 0 || adjacent.height <= 0) return null
        if (box.left < adjacent.right && box.right > adjacent.left &&
            box.top < adjacent.bottom && box.bottom > adjacent.top
        ) return null
    }
    return box
}
