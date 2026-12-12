package com.pricetrace.receiptocr.gemini

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import com.pricetrace.receiptscanner.correction.CorrectionRequestGuard
import com.pricetrace.receiptscanner.domain.ReceiptPage
import com.pricetrace.receiptscanner.nutrition.NutritionCorrectionEvidenceImage
import com.pricetrace.receiptscanner.nutrition.NutritionCorrectionRequest
import com.pricetrace.receiptscanner.ocr.OcrDocument
import com.pricetrace.receiptscanner.storage.ReceiptFileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

object NutritionCorrectionEvidenceCropper {
    private const val MAX_IMAGES = CorrectionRequestGuard.NUTRITION_IMAGES
    private const val MAX_WIDTH = 1_600
    private const val JPEG_QUALITY = 82

    suspend fun attachEvidenceImages(
        request: NutritionCorrectionRequest,
        pages: List<ReceiptPage>,
        ocrDocument: OcrDocument,
        fileStore: ReceiptFileStore,
    ): NutritionCorrectionRequest = withContext(Dispatchers.Default) {
        val pageMetadata = pages.associateBy { it.id }
        val allLines = ocrDocument.lines
        val lines = allLines.associateBy { it.id }
        val pageLines = allLines.groupBy { it.pageId }
        val evidence = request.evidenceLines.associate { it.id to it.text }
        val pageBitmaps = mutableMapOf<String, Bitmap>()
        try {
            val images = buildList {
                val croppedLineIds = mutableSetOf<String>()
                request.targets.forEach { target ->
                    if (size >= MAX_IMAGES) return@forEach
                    target.sourceLineIds.forEach sourceLine@{ sourceLineId ->
                        if (size >= MAX_IMAGES || !croppedLineIds.add(sourceLineId)) return@sourceLine
                        val line = lines[sourceLineId] ?: return@sourceLine
                        val page = pageMetadata[line.pageId] ?: return@sourceLine
                        val bitmap = pageBitmaps[line.pageId]
                            ?: BitmapFactory.decodeFile(fileStore.resolveStorageKey(page.storageKey).absolutePath)
                                ?.also { decoded -> pageBitmaps[line.pageId] = decoded }
                            ?: return@sourceLine
                        val box = isolatedEvidenceBounds(
                            line, pageLines.getValue(line.pageId), evidence[line.id], bitmap.width, bitmap.height,
                        ) ?: return@sourceLine
                        val crop = Bitmap.createBitmap(bitmap, box.left, box.top, box.width, box.height)
                        val resized = crop.limitWidth(MAX_WIDTH)
                        val bytes = ByteArrayOutputStream().use { output ->
                            resized.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
                            output.toByteArray()
                        }
                        if (resized !== crop) resized.recycle()
                        crop.recycle()
                        if (bytes.isNotEmpty()) {
                            add(
                                NutritionCorrectionEvidenceImage(
                                    id = "nutrition_${target.fieldPath}_$sourceLineId",
                                    mimeType = "image/jpeg",
                                    bytes = bytes,
                                    sourceLineIds = listOf(sourceLineId),
                                ),
                            )
                        }
                    }
                }
            }
            request.copy(evidenceImages = images)
        } finally {
            pageBitmaps.values.forEach(Bitmap::recycle)
        }
    }

    private fun Bitmap.limitWidth(maxWidth: Int): Bitmap {
        if (width <= maxWidth) return this
        val nextHeight = (height.toFloat() * maxWidth / width).roundToInt().coerceAtLeast(1)
        return scale(maxWidth, nextHeight)
    }
}
