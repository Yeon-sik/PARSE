package com.pricetrace.receiptscanner.recovery

import com.pricetrace.receiptscanner.ingestion.*
import com.pricetrace.receiptscanner.ingestion.IngestionProjection.CASHOS_TRANSACTION
import com.pricetrace.receiptscanner.ingestion.IngestionProjection.FITNESS_NUTRITION
import com.pricetrace.receiptscanner.ingestion.IngestionProjection.PRICETRACE_PRICE_OBSERVATION
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import java.io.File

internal const val PURCHASE_FIXTURE = "yeonsik-ocr.v5.restaurant-purchase.example.json"
internal const val SESSION_ID = "v5-recovery"
private const val DOCUMENT_ID = "v5-restaurant"
private val targets = setOf(CASHOS_TRANSACTION, PRICETRACE_PRICE_OBSERVATION, FITNESS_NUTRITION)
private fun IngestionSession.state(target: IngestionProjection) = projections.single { it.projection == target }

internal enum class Interruption { RESPONSE_LOST, BEFORE_LOCAL_COMMIT, OWNER_REJECTED }
private class InterruptedCommit : RuntimeException()

/** Fail after the receiver committed but before the new local success snapshot is durable. */
private class StopBeforeCommit(private val store: IngestionSessionStore) : IngestionSessionStore by store {
    override suspend fun save(session: IngestionSession) {
        if (session.state(PRICETRACE_PRICE_OBSERVATION).status == ProjectionStatus.UPLOADED) {
            throw InterruptedCommit()
        }
        store.save(session)
    }
}

/** Models an idempotent external service. Owner rejection is an input, not server authorization proof. */
private class Receiver(private val interruption: Interruption) : IngestionProjectionSubmitter {
    val attempts = mutableListOf<ProjectionRequest>()
    val effects = mutableMapOf<String, String>()
    var rejectOwner = false

    override suspend fun submit(request: ProjectionRequest): ProjectionSubmission {
        attempts += request
        if (rejectOwner) return ProjectionSubmission.Failure("account_changed", false, requiresReview = true)
        val first = request.idempotencyKey !in effects
        val remoteId = effects.getOrPut(request.idempotencyKey) { "remote-${effects.size}" }
        if (first && request.projection == PRICETRACE_PRICE_OBSERVATION &&
            interruption != Interruption.BEFORE_LOCAL_COMMIT
        ) return ProjectionSubmission.Failure("response_lost", retryable = true)
        return ProjectionSubmission.Success(remoteId)
    }
}

/** Run exactly the same V5 sequence against both physical local stores. No network. */
internal suspend fun verifyProjectionRecovery(
    json: String,
    interruption: Interruption,
    snapshot: File,
    reopen: () -> IngestionSessionStore,
): IngestionSession {
    val receiver = Receiver(interruption)
    val ports = targets.associateWith { receiver }
    val store = reopen()
    val input = YeonsikOcrEnvelopeCodec.decode(json, DOCUMENT_ID)
    val evidence = input.source.sourceFiles.map { LocalEvidence(it.id, it.type, true) }
    val app = CanonicalIngestionUseCase(store, ports)
    val draft = app.importJson(json, DOCUMENT_ID, SESSION_ID, evidence) as CanonicalImportResult.Success
    app.submitSelected(SESSION_ID, draft.envelope, targets)
    assertTrue(receiver.attempts.isEmpty())
    val confirmed = app.confirm(SESSION_ID, draft.envelope, evidence)
    assertTrue(confirmed.result is IngestionStartResult.Success)
    val approved = requireNotNull(store.get(SESSION_ID))
    assertTrue(approved.verifiedArtifactFingerprints.isNotEmpty())
    snapshot.writeText(YeonsikOcrEnvelopeCodec.encodePersisted(confirmed.envelope))

    // Cash is independent of the restaurant identity, nutrition must wait for PRIC.
    app.submitSelected(SESSION_ID, confirmed.envelope, setOf(CASHOS_TRANSACTION))
    val paid = requireNotNull(store.get(SESSION_ID)).state(CASHOS_TRANSACTION)
    assertEquals(ProjectionStatus.UPLOADED, paid.status)
    val stop = interruption == Interruption.BEFORE_LOCAL_COMMIT
    val sender = if (stop) CanonicalIngestionUseCase(StopBeforeCommit(store), ports) else app
    val failure = runCatching {
        sender.submitSelected(SESSION_ID, confirmed.envelope, setOf(FITNESS_NUTRITION))
    }.exceptionOrNull()
    if (stop) assertTrue(failure is InterruptedCommit) else if (failure != null) throw failure
    assertEquals(listOf(CASHOS_TRANSACTION, PRICETRACE_PRICE_OBSERVATION), receiver.attempts.map { it.projection })
    assertEquals(2, receiver.effects.size)

    val restored = reopen()
    val restart = CanonicalIngestionUseCase(restored, ports)
    val envelope = YeonsikOcrEnvelopeCodec.decode(snapshot.readText(), DOCUMENT_ID, preservePersistedVerification = true)
    val session = requireNotNull(restart.prepareExistingSession(SESSION_ID, envelope, restoredSnapshot = true))
    assertEquals(approved.verifiedArtifactFingerprints, session.verifiedArtifactFingerprints)
    assertEquals(approved.canonicalFingerprint, session.canonicalFingerprint)
    assertEquals(session.canonicalFingerprint, session.verifiedCanonicalFingerprint)
    assertEquals(paid, session.state(CASHOS_TRANSACTION))
    val uncertain = session.state(PRICETRACE_PRICE_OBSERVATION)
    assertEquals(if (stop) ProjectionStatus.PENDING else ProjectionStatus.FAILED, uncertain.status)
    assertEquals(1, uncertain.attemptCount)
    assertEquals(receiver.attempts.last().idempotencyKey, uncertain.idempotencyKey)
    assertNotNull(uncertain.projectionPayloadFingerprint)
    assertEquals(2, receiver.attempts.size) // Opening a session did not write to a remote service.

    // Even with a matching document ID, a draft export cannot substitute for the reviewed snapshot.
    val unverified = YeonsikOcrEnvelopeCodec.decode(YeonsikOcrEnvelopeCodec.encode(envelope), DOCUMENT_ID)
    restart.submitSelected(SESSION_ID, unverified, setOf(PRICETRACE_PRICE_OBSERVATION))
    assertEquals(2, receiver.attempts.size)

    receiver.rejectOwner = interruption == Interruption.OWNER_REJECTED
    restart.submitSelected(SESSION_ID, envelope, targets)
    val after = requireNotNull(restored.get(SESSION_ID))
    assertEquals(paid, after.state(CASHOS_TRANSACTION))
    val price = after.state(PRICETRACE_PRICE_OBSERVATION)
    assertEquals("price=${price.status}/${price.lastError} session=${after.reviewStatus}", 2, price.attemptCount)
    assertEquals(uncertain.idempotencyKey, price.idempotencyKey)
    assertEquals(uncertain.projectionPayloadFingerprint, price.projectionPayloadFingerprint)
    assertEquals(receiver.attempts[1].canonicalPayload, receiver.attempts[2].canonicalPayload)
    if (receiver.rejectOwner) {
        assertEquals(ProjectionStatus.BLOCKED, price.status)
        assertEquals("account_changed", price.lastError)
        assertEquals(IngestionReviewStatus.NEEDS_REVIEW, after.reviewStatus)
        assertEquals(0, after.state(FITNESS_NUTRITION).attemptCount)
        assertEquals(2, receiver.effects.size)
    } else {
        assertEquals(ProjectionStatus.UPLOADED, price.status)
        assertEquals(receiver.effects[requireNotNull(price.idempotencyKey)], price.remoteId)
        assertEquals(ProjectionStatus.UPLOADED, after.state(FITNESS_NUTRITION).status)
        assertEquals(3, receiver.effects.size)
    }
    val calls = receiver.attempts.size
    val finalStore = reopen()
    CanonicalIngestionUseCase(finalStore, ports).submitSelected(SESSION_ID, envelope, targets)
    assertEquals(calls, receiver.attempts.size)
    return requireNotNull(finalStore.get(SESSION_ID))
}
