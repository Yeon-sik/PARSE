package com.yeonsik.ingestion.desktop

import com.pricetrace.receiptscanner.recovery.Interruption
import com.pricetrace.receiptscanner.recovery.PURCHASE_FIXTURE
import com.pricetrace.receiptscanner.recovery.SESSION_ID
import com.pricetrace.receiptscanner.recovery.verifyProjectionRecovery
import com.pricetrace.receiptscanner.review.CanonicalFieldType
import com.pricetrace.receiptscanner.review.CanonicalReviewEdit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

class DesktopProjectionRecoveryTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun lostResponseKeepsPaymentAndGatesNutrition() = exercise(Interruption.RESPONSE_LOST)
    @Test fun acceptedBeforeLocalCommitReusesKeyAfterReopen() = exercise(Interruption.BEFORE_LOCAL_COMMIT)
    @Test fun receiverOwnerRejectionRequiresReview() = exercise(Interruption.OWNER_REJECTED)

    private fun exercise(interruption: Interruption) = runBlocking {
        val json = File("../examples", PURCHASE_FIXTURE).readText()
        val directory = temp.newFolder("source").toPath()
        val canonical = temp.newFile("approved.json")
        val session = verifyProjectionRecovery(json, interruption, canonical) { DesktopSessionStore(directory) }
        val source = DesktopSessionStore(directory)
        val edits = listOf("First", "Second").mapIndexed { index, value ->
            CanonicalReviewEdit(
                id = "edit-$index",
                fieldPath = "merchant.name",
                previousValue = if (index == 0) "Original" else "First",
                newValue = value,
                provenanceJson = """{"source":"human-review"}""",
                editedAt = "2026-10-04T00:00:0${index}Z",
                valueType = CanonicalFieldType.TEXT,
            )
        }
        val evidence = session.attachments.map { item ->
            val input = temp.newFile().apply { writeText("synthetic ${item.attachmentId}") }
            source.copyEvidence(SESSION_ID, input.toPath(), item.type, attachmentId = item.attachmentId)
        }
        val record = DesktopSessionRecord(session, json, canonical.readText(), evidence, reviewEdits = edits)
        source.saveRecord(record)
        val original = directory.resolve("$SESSION_ID.json")
        val sourceBytes = Files.readAllBytes(original)
        assertFalse(sourceBytes.decodeToString().contains("access_token"))

        // Rehearse a data-only restore, rebasing the absolute attachment paths in the copy.
        val restore = DesktopSessionStore(temp.newFolder("restore").toPath())
        val copied = record.evidence.map { item ->
            val attachment = restore.copyEvidence(SESSION_ID, item.path, item.type, attachmentId = item.attachmentId)
            assertNotEquals(item.path, attachment.path)
            assertArrayEquals(hash(Files.readAllBytes(item.path)), hash(Files.readAllBytes(attachment.path)))
            attachment
        }
        val snapshot = record.copy(evidence = copied)
        restore.saveRecord(snapshot)
        val reopened = DesktopSessionStore(restore.directory)
        assertEquals(snapshot, reopened.loadRecord(SESSION_ID))
        assertEquals(1, reopened.recentRecords().size)
        val destination = restore.directory.resolve("$SESSION_ID.json")
        val encoded = Files.readAllBytes(destination)
        Files.write(destination, encoded.copyOf(encoded.size / 2))
        assertNull(reopened.loadRecord(SESSION_ID))
        assertArrayEquals(hash(sourceBytes), hash(Files.readAllBytes(original)))
        assertEquals(record, source.loadRecord(SESSION_ID))
    }

    private fun hash(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)
}
