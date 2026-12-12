package com.pricetrace.receiptscanner.correction

import com.pricetrace.receiptscanner.domain.ConfidenceLevel
import com.pricetrace.receiptscanner.domain.ReceiptLineType
import com.pricetrace.receiptscanner.domain.ReceiptV2
import com.pricetrace.receiptscanner.domain.requireLocalDocumentId
import com.pricetrace.receiptscanner.domain.isUserEntered
import com.pricetrace.receiptscanner.ocr.OcrDocument

data class ReceiptCorrectionProvider(
    val id: String,
    val displayName: String,
    val model: String,
    val isAvailable: Boolean,
    val unavailableReason: String? = null,
)

data class ReceiptCorrectionTarget(
    val lineItemId: String,
    val description: String?,
    val quantity: String?,
    val unitPriceAmountMinor: Long?,
    val netAmountMinor: Long?,
    val sourceLineIds: List<String>,
    val fieldPath: String = "",
    val currentValue: String? = null,
)

data class ReceiptCorrectionEvidenceLine(
    val id: String,
    val pageIndex: Int,
    val text: String,
)

data class ReceiptCorrectionEvidenceImage(
    val id: String,
    val mimeType: String,
    val bytes: ByteArray,
    val sourceLineIds: List<String>,
)

data class ReceiptCorrectionRequest(
    val documentId: String,
    val targets: List<ReceiptCorrectionTarget>,
    val evidenceLines: List<ReceiptCorrectionEvidenceLine>,
    val evidenceImages: List<ReceiptCorrectionEvidenceImage> = emptyList(),
)

data class ReceiptCorrectionCandidate(
    val id: String,
    val fieldPath: String,
    val oldValue: String?,
    val proposedValue: String,
    val sourceLineIds: List<String>,
    val confidencePercent: Int,
    val reason: String,
    val providerId: String,
    val model: String,
    val promptVersion: String,
)

enum class ReceiptEvidenceVerdict(val wireValue: String) {
    PLAUSIBLE("plausible"),
    NEEDS_REVIEW("needs_review"),
    INSUFFICIENT_EVIDENCE("insufficient_evidence"),
    ;

    companion object {
        fun fromWireValue(value: String?): ReceiptEvidenceVerdict? = entries.firstOrNull {
            it.wireValue == value
        }
    }
}

enum class ReceiptFieldVerdict(val wireValue: String) {
    MATCHES_EVIDENCE("matches_evidence"),
    NEEDS_REVIEW("needs_review"),
    WRONG_FIELD_TYPE("wrong_field_type"),
    INSUFFICIENT_EVIDENCE("insufficient_evidence"),
    ;

    companion object {
        fun fromWireValue(value: String?): ReceiptFieldVerdict? = entries.firstOrNull {
            it.wireValue == value
        }
    }
}

data class ReceiptFieldCheck(
    val fieldPath: String,
    val verdict: ReceiptFieldVerdict,
    val sourceLineIds: List<String>,
    val reason: String,
)

data class ReceiptEvidenceAssessment(
    val verdict: ReceiptEvidenceVerdict,
    val merchantVerdict: ReceiptEvidenceVerdict? = null,
    val fieldChecks: List<ReceiptFieldCheck> = emptyList(),
) {
    val requiresFieldReview: Boolean
        get() = merchantVerdict in setOf(
            ReceiptEvidenceVerdict.NEEDS_REVIEW,
            ReceiptEvidenceVerdict.INSUFFICIENT_EVIDENCE,
        ) || fieldChecks.any { it.verdict != ReceiptFieldVerdict.MATCHES_EVIDENCE }
}

data class ReceiptCorrectionBatch(
    val candidates: List<ReceiptCorrectionCandidate>,
    val assessment: ReceiptEvidenceAssessment,
    val providerId: String,
    val model: String,
    val promptVersion: String,
)

enum class ReceiptCorrectionFailureReason {
    NOT_CONFIGURED,
    NO_ELIGIBLE_EVIDENCE,
    AUTHENTICATION,
    RATE_LIMITED,
    NETWORK,
    PROVIDER,
    INVALID_RESPONSE,
}

sealed interface ReceiptCorrectionOutcome {
    data class Success(val batch: ReceiptCorrectionBatch) : ReceiptCorrectionOutcome
    data class Failure(
        val reason: ReceiptCorrectionFailureReason,
        val safeDetail: String? = null,
    ) : ReceiptCorrectionOutcome
}

interface ReceiptCorrectionSuggester {
    val provider: ReceiptCorrectionProvider
    suspend fun suggest(request: ReceiptCorrectionRequest): ReceiptCorrectionOutcome
}

class UnavailableReceiptCorrectionSuggester(
    reason: String = "Gemini API 키를 먼저 저장하세요.",
) : ReceiptCorrectionSuggester {
    override val provider = ReceiptCorrectionProvider(
        id = "gemini-api-direct",
        displayName = "Gemini API 직접 연결",
        model = "gemini-3.5-flash-lite",
        isAvailable = false,
        unavailableReason = reason,
    )

    override suspend fun suggest(request: ReceiptCorrectionRequest): ReceiptCorrectionOutcome =
        ReceiptCorrectionOutcome.Failure(ReceiptCorrectionFailureReason.NOT_CONFIGURED)
}

object ReceiptCorrectionRequestFactory {
    const val MAX_TARGETS = 12

    fun create(receipt: ReceiptV2, ocrDocument: OcrDocument): ReceiptCorrectionRequest {
        val allLines = ocrDocument.lines
        val knownLines = allLines
            .asSequence()
            .filterNot { CorrectionPrivacy.isSensitiveProductText(it.text) }
            .associateBy { it.id }
        val merchantTargets = ReceiptMerchantFieldSemantics.FIELD_PATHS.map { fieldPath ->
            val current = ReceiptMerchantFieldSemantics.currentValue(receipt, fieldPath)
                ?.takeIf(ReceiptMerchantFieldSemantics::isPotentialEvidence)
            ReceiptCorrectionTarget(
                lineItemId = MERCHANT_TARGET_ID,
                description = null,
                quantity = null,
                unitPriceAmountMinor = null,
                netAmountMinor = null,
                sourceLineIds = ReceiptMerchantFieldSemantics.sourceLineIds(
                    fieldPath = fieldPath,
                    currentValue = current,
                    lines = allLines,
                ),
                fieldPath = fieldPath,
                currentValue = current,
            )
        }
        val lineTargets = receipt.lineItems
            .asSequence()
            .filterNot { it.isUserEntered() }
            .filter { it.type == ReceiptLineType.PRODUCT }
            .filterNot { it.confidence == ConfidenceLevel.USER_VERIFIED }
            .filterNot { item -> item.description?.let(CorrectionPrivacy::isSensitiveProductText) == true }
            .filter { item -> item.sourceLineReferences.any(knownLines::containsKey) }
            .sortedBy { item ->
                when (item.confidence) {
                    ConfidenceLevel.LOW -> 0
                    ConfidenceLevel.MEDIUM -> 1
                    ConfidenceLevel.HIGH -> 2
                    ConfidenceLevel.USER_VERIFIED -> 3
                }
            }
            .take((MAX_TARGETS - merchantTargets.size).coerceAtLeast(0))
            .map { item ->
                ReceiptCorrectionTarget(
                    lineItemId = item.id,
                    description = item.description,
                    quantity = item.quantity?.value,
                    unitPriceAmountMinor = item.unitPriceAmountMinor,
                    netAmountMinor = item.netAmountMinor,
                    sourceLineIds = item.sourceLineReferences.filter(knownLines::containsKey).distinct(),
                    fieldPath = "line_items[${item.id}]",
                )
            }
            .toList()
        val targets = merchantTargets + lineTargets
        val evidenceIds = targets.flatMap(ReceiptCorrectionTarget::sourceLineIds).toSet()
        val evidenceLines = allLines
            .asSequence()
            .filter { it.id in evidenceIds }
            .sortedWith(compareBy({ it.pageIndex }, { it.recognitionOrder }))
            .map { line ->
                ReceiptCorrectionEvidenceLine(
                    id = line.id,
                    pageIndex = line.pageIndex,
                    text = line.text,
                )
            }
            .toList()
        return ReceiptCorrectionRequest(
            documentId = receipt.document.requireLocalDocumentId(),
            targets = targets,
            evidenceLines = evidenceLines,
        )
    }

    private const val MERCHANT_TARGET_ID = "merchant_identity"
}
