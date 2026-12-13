package com.pricetrace.receiptocr.gemini

import com.pricetrace.receiptscanner.domain.BoundingBox
import com.pricetrace.receiptscanner.ocr.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IsolatedEvidenceBoundsTest {
    private val line = OcrLine(
        "target", "page", 0, "우유", BoundingBox(0, 4, 60, 15), emptyList(), null, 1,
    )
    private val privateLine = line.copy(id = "other", text = "회원번호 7777", boundingBox = BoundingBox(0, 16, 60, 30))

    @Test
    fun adjacentPrivateLineIsOutsideExactCrop() {
        val bounds = isolatedEvidenceBounds(line, listOf(line, privateLine), line.text, 100, 50)
        assertEquals(BoundingBox(0, 4, 60, 15), bounds)
    }

    @Test
    fun ambiguousBoundsAndFullPageAreNotAttached() {
        for (other in listOf(
            privateLine.copy(boundingBox = BoundingBox(10, 12, 60, 22)),
            privateLine.copy(boundingBox = null),
            privateLine.copy(id = line.id),
        )) {
            assertNull(isolatedEvidenceBounds(line, listOf(line, other), line.text, 100, 50))
        }
        assertNull(isolatedEvidenceBounds(line, listOf(line), "다른 줄", 100, 50))
        val full = line.copy(boundingBox = BoundingBox(0, 0, 100, 50))
        assertNull(isolatedEvidenceBounds(full, listOf(full), full.text, 100, 50))
    }
}
