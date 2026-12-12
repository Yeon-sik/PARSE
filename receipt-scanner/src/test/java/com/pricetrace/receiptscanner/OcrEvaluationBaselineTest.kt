package com.pricetrace.receiptscanner

import com.pricetrace.receiptscanner.domain.ConfidenceLevel
import com.pricetrace.receiptscanner.domain.ReceiptEvaluationCalculator
import com.pricetrace.receiptscanner.domain.ReceiptStatus
import com.pricetrace.receiptscanner.domain.TranscriptionStatus
import com.pricetrace.receiptscanner.domain.toReceiptV2
import com.pricetrace.receiptscanner.nutrition.NutritionDraftStatus
import com.pricetrace.receiptscanner.nutrition.NutritionField
import com.pricetrace.receiptscanner.nutrition.NutritionLabelParser
import com.pricetrace.receiptscanner.ocr.OcrDocument
import com.pricetrace.receiptscanner.parser.GenericReceiptParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Paired synthetic transcripts, not OCR quality or reviewer timing measurements. */
class OcrEvaluationBaselineTest {
    private val template = SyntheticFixtures.ocrDocument()

    @Test fun receiptTranscripts() {
        val parser = GenericReceiptParser()
        val cases = (0..2).map { i ->
            val expected = template.rawText.replace("14:35", "14:3${5 + i}")
            val changed = expected
                .let { if (i != 1) it.replace("07-31", "07-30") else it }
                .let { if (i != 0) it.replace("부가세 227원\n", "") else it }
            Case(expected, changed, listOf("가상마트", "2026-07-31", 227L, 2727L))
        }
        compare(parser.version, cases, expectedEdits = 20, expectedCharacters = 411) { input ->
            val parsed = parser.parse(input)
            val receipt = parsed.toReceiptV2()
            assertEquals(ReceiptStatus.DRAFT, receipt.document.status)
            assertEquals(TranscriptionStatus.PARSED, receipt.document.source.transcriptionStatus)
            assertFalse(receipt.lineItems.any { it.confidence == ConfidenceLevel.USER_VERIFIED })
            assertTrue(parsed.issuedOn.provenance.any { source -> input.lines.any { it.id == source.ocrLineId } })
            listOf(parsed.merchantName.value, parsed.issuedOn.value,
                parsed.totals.taxAmountMinor.value, parsed.totals.grandTotalAmountMinor.value)
        }
    }

    @Test fun nutritionTranscripts() {
        val parser = NutritionLabelParser()
        val cases = (0..2).map { i ->
            val expected = listOf("영양정보 1회 제공량 45 g", "열량 210 kcal", "나트륨 150 mg 8%",
                "탄수화물 23 g 7%", "당류 8 g 8%", "지방 9 g 17%", "단백질 ${15 + i} g 27%").joinToString("\n")
            val changed = expected
                .let { if (i != 1) it.replace("210 kcal", "218 kcal") else it }
                .let { if (i != 0) it.replace("나트륨 150 mg 8%\n", "") else it }
            Case(expected, changed, listOf(45.0, 210.0, 150.0, 15.0 + i))
        }
        compare(parser.version, cases, expectedEdits = 30, expectedCharacters = 267) { input ->
            val parsed = parser.parse(input)
            assertEquals(NutritionDraftStatus.PARSED, parsed.status)
            assertNull(parsed.confirmedAt)
            assertTrue(parsed.evidence.getValue(NutritionField.CALORIES_KCAL.wireKey)
                .any { source -> input.lines.any { it.id == source.ocrLineId } })
            listOf(parsed.basisAmount, parsed.value(NutritionField.CALORIES_KCAL),
                parsed.value(NutritionField.SODIUM_MG), parsed.value(NutritionField.PROTEIN_GRAMS))
        }
    }

    private data class Case(val truth: String, val changed: String, val fields: List<Any>)

    private fun compare(
        version: String,
        cases: List<Case>,
        expectedEdits: Int,
        expectedCharacters: Int,
        extract: (OcrDocument) -> List<Any?>,
    ) {
        val characters = cases.sumOf { it.truth.length }
        assertEquals(expectedCharacters, characters)
        for (changed in listOf(false, true)) {
            var characterEdits = 0
            var missing = 0
            var incorrect = 0
            val fieldEdits = cases.mapIndexed { i, case ->
                val transcript = if (changed) case.changed else case.truth
                characterEdits += ReceiptEvaluationCalculator.levenshteinDistance(case.truth, transcript)
                val actual = extract(document(i, transcript))
                assertEquals(case.fields.size, actual.size)
                missing += actual.count { it == null }
                val edits = actual.indices.filter { actual[it] != case.fields[it] }
                incorrect += edits.count { actual[it] != null }
                val expected = if (!changed) emptyList() else listOf(listOf(1), listOf(2), listOf(1, 2))[i]
                assertEquals(expected, edits)
                edits.size
            }
            assertEquals(if (changed) 2 else 0, missing)
            assertEquals(if (changed) 2 else 0, incorrect)
            assertEquals(if (changed) expectedEdits else 0, characterEdits)
            // Synthetic timing model for the test only, five seconds to inspect plus three per edit.
            val scriptedSeconds = fieldEdits.map { 5 + 3 * it }.sorted()
            val median = scriptedSeconds[scriptedSeconds.size / 2]
            assertEquals(if (changed) 8 else 5, median)
            println("SYNTHETIC parser=$version changed=$changed documents=${cases.size} fields=${cases.sumOf { it.fields.size }} " +
                "incorrect=$incorrect missing=$missing cer=${characterEdits.toDouble() / characters} " +
                "field_edits=${fieldEdits.sum()} simulated_median_seconds=$median")
        }
    }

    private fun document(index: Int, transcript: String): OcrDocument {
        val page = template.pages.single()
        val block = page.blocks.single()
        val lines = transcript.lines().mapIndexed { i, text -> block.lines[i].copy(text = text) }
        val updated = page.copy(rawText = transcript, blocks = listOf(block.copy(text = transcript, lines = lines)))
        return template.copy(documentId = "synthetic-$index", rawText = transcript, pages = listOf(updated))
    }
}
