package com.pricetrace.receiptscanner.information

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.AtomicMoveNotSupportedException
import java.time.Instant

enum class InformationDeliveryState { SENDING, DELIVERED, RETRY_REQUIRED }
data class InformationDeliveryAttempt(
    val recordId: String, val fingerprint: String, val target: InformationDeliveryTarget,
    val state: InformationDeliveryState, val attemptedAt: String, val message: String,
    val stage: InformationDeliveryStage? = null,
    val issue: InformationDeliveryIssue? = null,
    val attemptCount: Int = 1,
) {
    /** Diagnostic output is allowlisted. Never serialize a private journal entry for support. */
    fun diagnosticJson(): String = buildJsonObject {
        put("state", state.name)
        put("stage", stage?.name ?: "UNKNOWN")
        put("issue", issue?.name ?: if (state == InformationDeliveryState.DELIVERED) "NONE" else "UNKNOWN")
        put("attempt_count", attemptCount)
    }.toString()

    override fun toString() = diagnosticJson()
}

/** Durable, credential-free receipts. A restarted SENDING attempt remains visibly unresolved. */
class InformationDeliveryJournal(private val directory: File) {
    init { check(directory.mkdirs() || directory.isDirectory) }

    fun attempts(recordId: String): List<InformationDeliveryAttempt> = locked {
        validId(recordId)
        directory.listFiles { file -> file.name.startsWith("$recordId-") && file.extension == "json" }.orEmpty()
            .map { decode(it.readText(Charsets.UTF_8)) }.sortedByDescending { it.attemptedAt }
    }

    suspend fun deliver(record: InformationRecord, prepared: PreparedInformationDelivery, gateway: InformationDeliveryGateway): InformationDeliveryReceipt {
        require(record.id == prepared.recordId && record.fingerprint == prepared.fingerprint && record.owner == prepared.target.owner)
        val started = try {
            start(record, prepared)
        } catch (_: Exception) {
            throw InformationDeliveryFailure(InformationDeliveryStage.JOURNAL, InformationDeliveryIssue.LOCAL_STORAGE)
        }
        val receipt = try {
            gateway.deliver(record, prepared, verifyFirst = started.attemptCount > 1)
        } catch (cancelled: CancellationException) {
            // Even if persistence fails, SENDING survives and a caller still sees cancellation.
            runCatching { recordFailure(started, null, InformationDeliveryIssue.CANCELLED) }
            throw cancelled
        } catch (failure: InformationDeliveryFailure) {
            recordFailure(started, failure.stage, failure.issue)
            throw failure
        }
        finish(started.copy(
            state = InformationDeliveryState.DELIVERED, stage = InformationDeliveryStage.VERIFY,
            message = "검토함 도착 확인. 실제 기록 반영은 수신 앱에서 승인하세요.",
        ))
        return receipt
    }

    private fun start(record: InformationRecord, prepared: PreparedInformationDelivery): InformationDeliveryAttempt = locked {
        val attempt = InformationDeliveryAttempt(record.id, record.fingerprint, prepared.target, InformationDeliveryState.SENDING,
            Instant.now().toString(), "응답 확인 전입니다. 중단됐다면 수신 계정과 도착 여부를 다시 확인하세요.")
        val file = fileFor(attempt)
        val previous = if (file.exists()) decode(file.readText(Charsets.UTF_8)) else null
        val next = attempt.copy(attemptCount = Math.addExact(previous?.attemptCount ?: 0, 1))
        write(file, next)
        next
    }

    private fun recordFailure(attempt: InformationDeliveryAttempt, stage: InformationDeliveryStage?, issue: InformationDeliveryIssue) {
        finish(attempt.copy(state = InformationDeliveryState.RETRY_REQUIRED, stage = stage, issue = issue, message = issue.hint))
    }

    private fun finish(attempt: InformationDeliveryAttempt) {
        try {
            locked {
                val file = fileFor(attempt)
                // A slower request must not replace a newer attempt on a different window.
                if (decode(file.readText(Charsets.UTF_8)).attemptCount == attempt.attemptCount) write(file, attempt)
            }
        } catch (_: Exception) {
            throw InformationDeliveryFailure(InformationDeliveryStage.JOURNAL, InformationDeliveryIssue.LOCAL_STORAGE)
        }
    }

    private fun fileFor(attempt: InformationDeliveryAttempt): File {
        validId(attempt.recordId)
        val key = java.security.MessageDigest.getInstance("SHA-256").digest(
            "${attempt.target.owner.wire}\n${attempt.target.origin}\n${attempt.target.userId}".toByteArray(Charsets.UTF_8)
        ).joinToString("") { "%02x".format(it) }
        return File(directory, "${attempt.recordId}-$key.json")
    }

    private fun write(file: File, attempt: InformationDeliveryAttempt) {
        val target = file.toPath()
        val temporary = Files.createTempFile(directory.toPath(), ".delivery-", ".tmp")
        try {
            Files.write(temporary, encode(attempt).toByteArray(Charsets.UTF_8))
            try { Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
            catch (_: AtomicMoveNotSupportedException) { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING) }
        } finally { Files.deleteIfExists(temporary) }
    }
    private fun encode(value: InformationDeliveryAttempt): String = buildJsonObject {
        put("record_id", value.recordId); put("fingerprint", value.fingerprint)
        put("owner_app", value.target.owner.wire); put("origin", value.target.origin)
        put("user_id", value.target.userId); put("email", value.target.email)
        put("state", value.state.name); put("attempted_at", value.attemptedAt); put("message", value.message)
        value.stage?.let { put("stage", it.name) }
        value.issue?.let { put("issue", it.name) }
        put("attempt_count", value.attemptCount)
    }.toString()
    private fun decode(text: String): InformationDeliveryAttempt {
        val root = InformationRecordCodec.parseObject(text)
        fun value(key: String) = root.getValue(key).jsonPrimitive.content
        return InformationDeliveryAttempt(value("record_id"), value("fingerprint"), InformationDeliveryTarget(
            InformationOwner.entries.single { it.wire == value("owner_app") }, value("origin"), value("user_id"), value("email")),
            InformationDeliveryState.valueOf(value("state")), value("attempted_at"), value("message"),
            stage = root["stage"]?.let { InformationDeliveryStage.valueOf(it.jsonPrimitive.content) },
            issue = root["issue"]?.let { InformationDeliveryIssue.valueOf(it.jsonPrimitive.content) },
            attemptCount = root["attempt_count"]?.jsonPrimitive?.int?.also { require(it > 0) } ?: 1,
        )
    }
    private fun validId(id: String) = require(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}").matches(id))
    private fun <T> locked(action: () -> T): T = synchronized(processLock) {
        RandomAccessFile(File(directory, ".lock"), "rw").use { file ->
            file.channel.lock().use { action() }
        }
    }

    private companion object {
        // JVM file locks reject overlapping locks instead of waiting, even across journal instances.
        // Serialize short local file operations; network delivery remains outside this monitor.
        val processLock = Any()
    }
}
