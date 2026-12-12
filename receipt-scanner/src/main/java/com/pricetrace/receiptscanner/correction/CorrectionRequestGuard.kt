package com.pricetrace.receiptscanner.correction

import com.pricetrace.receiptscanner.nutrition.NutritionCorrectionFieldPaths
import com.pricetrace.receiptscanner.nutrition.NutritionCorrectionRequest

/** Fail closed at the HTTP boundary, including requests assembled outside the normal factories. */
object CorrectionRequestGuard {
    const val RECEIPT_IMAGES = 8
    const val NUTRITION_IMAGES = 10
    const val NUTRITION_LINES = 48
    private val identifier = Regex("[A-Za-z0-9_.:-]{1,180}")

    private fun validId(value: String) = identifier.matches(value) && !CorrectionPrivacy.isPrivate(value)

    fun allows(request: ReceiptCorrectionRequest): Boolean {
        if (!identifier.matches(request.documentId) || request.targets.size !in 1..ReceiptCorrectionRequestFactory.MAX_TARGETS ||
            request.evidenceImages.size > RECEIPT_IMAGES || request.evidenceLines.isEmpty()
        ) return false
        val lines = request.evidenceLines.associateBy { it.id }
        if (lines.size != request.evidenceLines.size || !lines.keys.all(::validId)) return false
        val (merchant, products) = request.targets.partition { ReceiptMerchantFieldSemantics.isMerchantFieldPath(it.fieldPath) }
        if (products.size > 7 || merchant.distinctBy { it.fieldPath }.size != merchant.size) return false
        if (merchant.any { target ->
                target.lineItemId != "merchant_identity" || target.description != null || target.quantity != null ||
                    target.unitPriceAmountMinor != null || target.netAmountMinor != null ||
                    target.currentValue?.let { !ReceiptMerchantFieldSemantics.isPotentialEvidence(it) } == true ||
                    target.sourceLineIds.any { id -> lines[id]?.text?.let(ReceiptMerchantFieldSemantics::isPotentialEvidence) != true }
            }
        ) return false
        if (products.any { target ->
                !validId(target.lineItemId) || target.lineItemId.startsWith("line_user_") ||
                    (target.fieldPath.isNotEmpty() && target.fieldPath != "line_items[" + target.lineItemId + "]") ||
                    listOfNotNull(target.currentValue, target.description, target.quantity).any(CorrectionPrivacy::isSensitiveProductText) ||
                    target.sourceLineIds.isEmpty() ||
                    target.sourceLineIds.any { id -> lines[id]?.text?.let(CorrectionPrivacy::isSensitiveProductText) != false }
            }
        ) return false
        if (request.targets.flatMap { it.sourceLineIds }.toSet() != lines.keys) return false
        return request.evidenceImages.all {
            validId(it.id) && it.mimeType == "image/jpeg" && it.sourceLineIds.singleOrNull()?.let(lines::containsKey) == true
        }
    }

    fun allows(request: NutritionCorrectionRequest): Boolean {
        if (!identifier.matches(request.documentId) || request.targets.isEmpty() ||
            request.evidenceLines.size !in 1..NUTRITION_LINES || request.evidenceImages.size > NUTRITION_IMAGES
        ) return false
        val lines = request.evidenceLines.associateBy { it.id }
        if (lines.size != request.evidenceLines.size || !lines.keys.all(::validId)) return false
        if (request.evidenceLines.any { CorrectionPrivacy.isSensitiveProductText(it.text) }) return false
        if (request.targets.any { target ->
                !NutritionCorrectionFieldPaths.isNutritionFieldPath(target.fieldPath) ||
                    target.currentValue?.let(CorrectionPrivacy::isSensitiveProductText) == true ||
                    target.sourceLineIds.isEmpty()
            }
        ) return false
        if (request.targets.flatMap { it.sourceLineIds }.toSet() != lines.keys) return false
        return request.evidenceImages.all {
            validId(it.id) && it.mimeType == "image/jpeg" && it.sourceLineIds.singleOrNull()?.let(lines::containsKey) == true
        }
    }
}
