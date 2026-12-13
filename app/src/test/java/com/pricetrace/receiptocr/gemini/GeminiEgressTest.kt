package com.pricetrace.receiptocr.gemini

import com.pricetrace.receiptscanner.correction.ReceiptCorrectionRequestFactory
import com.pricetrace.receiptscanner.domain.BoundingBox
import com.pricetrace.receiptscanner.domain.ReceiptStatus
import com.pricetrace.receiptscanner.domain.toReceiptV2
import com.pricetrace.receiptscanner.nutrition.NutritionCorrectionRequestFactory
import com.pricetrace.receiptscanner.nutrition.NutritionLabelParser
import com.pricetrace.receiptscanner.ocr.OcrBlock
import com.pricetrace.receiptscanner.ocr.OcrDocument
import com.pricetrace.receiptscanner.ocr.OcrEngineInfo
import com.pricetrace.receiptscanner.ocr.OcrLine
import com.pricetrace.receiptscanner.ocr.OcrPage
import com.pricetrace.receiptscanner.parser.GenericReceiptParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiEgressTest {
    @Test
    fun mixedOcrIsFilteredBeforeHttpAndDoesNotVerifyDraft() = runTest {
        val sent = mutableListOf<String>()
        val transport = GeminiHttpTransport { _, body ->
            sent.add(body)
            GeminiHttpResponse(401, "private-failure-token")
        }
        val apiKey = "synthetic-api-key-local-only"
        val receiptClient = DirectGeminiReceiptCorrectionSuggester({ apiKey }, transport = transport)
        val labelClient = DirectGeminiNutritionCorrectionSuggester({ apiKey }, transport = transport)
        val receiptOcr = document(
            "상호 가상마트", "전화 02-123-4567", "주소 서울시 가상로 9 회원번호 private-member",
            "사업자번호 123-45-67890 카드 4111-1111-1111-1111", "합계 5000",
        )
        val receipt = GenericReceiptParser().parse(receiptOcr).toReceiptV2()
        val edited = receipt.copy(merchant = receipt.merchant.copy(name = "가상마트", address = "승인번호 private-auth"))
        val labelOcr = document("우유", "회원번호 private-member", "영양정보", "열량 210 kcal")
        val label = NutritionLabelParser().parse(labelOcr).copy(productName = "카드 private-product")
        val localId = "receipt_abcdefab-1234-4567-8901-abcdefabcdef"
        val receiptRequest = ReceiptCorrectionRequestFactory.create(edited, receiptOcr).copy(documentId = localId)
        val labelRequest = NutritionCorrectionRequestFactory.create(label, labelOcr).copy(documentId = localId)

        assertTrue(sent.isEmpty())
        val receiptOutcome = receiptClient.suggest(receiptRequest)
        val labelOutcome = labelClient.suggest(labelRequest)
        assertEquals(2, sent.size)
        assertTrue("가상마트" in sent[0])
        assertTrue("열량 210 kcal" in sent[1])
        for (marker in listOf("private-", "4111-1111-1111-1111", apiKey, localId)) {
            assertFalse(sent.any { marker in it })
            assertFalse(marker in receiptOutcome.toString())
            assertFalse(marker in labelOutcome.toString())
        }
        assertEquals(ReceiptStatus.DRAFT, edited.document.status)
        assertEquals("승인번호 private-auth", edited.merchant.address)
        assertEquals("카드 private-product", label.productName)
    }

    private fun document(vararg texts: String): OcrDocument {
        val lines = texts.mapIndexed { i, text ->
            OcrLine("ocr-$i", "p0", 0, text, BoundingBox(0, i * 24, 400, i * 24 + 20), emptyList(), null, i)
        }
        val raw = texts.joinToString("\n")
        val block = OcrBlock("b0", "p0", 0, raw, null, lines, 0)
        return OcrDocument("private-doc", raw, listOf(OcrPage("p0", 0, raw, listOf(block))), OcrEngineInfo("test", "1"))
    }
}
