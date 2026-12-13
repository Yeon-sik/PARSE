package com.pricetrace.receiptscanner.information

import com.pricetrace.receiptocr.fitness.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class InformationDeliveryTest {
    @get:Rule val temporary = TemporaryFolder()
    private val userId = "88888888-8888-4888-8888-888888888888"
    private fun record(owner: InformationOwner = InformationOwner.FITNESS): InformationRecord {
        val vectors = InformationRecordCodec.parseObject(Files.readString(Path.of("..", "contracts", "information-record.v1.cases.json")))
        return vectors.getValue("accepted").jsonArray.map { InformationRecordCodec.decode(it.jsonObject.getValue("record").toString()) }.single { it.owner == owner }
    }
    private inner class Connections : InformationConnectionStore {
        var config = InformationConnection("https://example.supabase.co", "sb_publishable_fixture_key_123456", userId, "fixture@example.test", "secret-access", "secret-refresh")
        override fun read(owner: InformationOwner) = config
        override fun saveConnection(owner: InformationOwner, url: String, publishableKey: String) { config = InformationConnection(url, publishableKey) }
        override fun saveSession(owner: InformationOwner, userId: String, email: String, accessToken: String, refreshToken: String) { config = InformationConnection(config.url, config.publishableKey, userId, email, accessToken, refreshToken) }
        override fun clearSession(owner: InformationOwner) { config = InformationConnection(config.url, config.publishableKey) }
    }
    private inner class Server : NutritionHttpTransport {
        val requests = mutableListOf<NutritionHttpRequest>()
        var stored: String? = null
        var loseFirstReply = false
        var responseId: String? = null
        var afterPost: (() -> Unit)? = null
        var returnWrongPayload = false
        var omitStoredFingerprint = false
        var beforeGet: (() -> Unit)? = null
        override suspend fun execute(request: NutritionHttpRequest): NutritionHttpResponse {
            requests += request
            return when {
                request.url.endsWith("/auth/v1/user") -> NutritionHttpResponse(200, "{\"id\":\"$userId\",\"email\":\"fixture@example.test\"}")
                request.url.contains("/rest/v1/rpc/") -> {
                    val body = InformationRecordCodec.parseObject(request.body!!, 4 * InformationRecordCodec.MAX_BYTES)
                    assertEquals(userId, body.getValue("p_expected_user_id").jsonPrimitive.content)
                    val payload = body.getValue("p_payload_text").jsonPrimitive.content
                    val duplicate = stored != null
                    if (stored != null && stored != payload) return NutritionHttpResponse(409, "{}")
                    stored = payload; afterPost?.invoke()
                    if (loseFirstReply && !duplicate) throw IOException("untrusted secret error")
                    val decoded = InformationRecordCodec.decode(payload)
                    NutritionHttpResponse(200, buildJsonObject {
                        put("record_id", responseId ?: decoded.id); put("duplicate", duplicate); put("content_fingerprint", decoded.fingerprint)
                    }.toString())
                }
                else -> {
                    beforeGet?.invoke()
                    val payload = if (returnWrongPayload) record().canonical else stored
                    NutritionHttpResponse(200, buildJsonArray {
                        if (payload != null) add(buildJsonObject {
                            put("payload_text", payload)
                            if (!omitStoredFingerprint) put("content_fingerprint", InformationRecordCodec.decode(payload).fingerprint)
                        })
                    }.toString())
                }
            }
        }
    }
    @Test fun `each owner routes only to its inbox after authenticated account confirmation`() = runTest {
        val routes = mapOf(InformationOwner.FITNESS to "fitness_ingest_information_record_v1", InformationOwner.CASHOS to "finance_ingest_information_record_v1",
            InformationOwner.PRICETRACE to "ingest_pricetrace_information_record_v1", InformationOwner.HEALTHTRACE to "health_ingest_information_record_v1")
        routes.forEach { (owner, rpc) ->
            val server = Server(); val gateway = InformationDeliveryGateway(Connections(), server); val record = record(owner)
            val prepared = gateway.prepare(record)
            assertEquals(0, server.requests.count { it.method == "POST" })
            assertFalse(gateway.deliver(record, prepared).duplicate)
            assertEquals(record.canonical, server.stored)
            assertTrue(server.requests.single { it.method == "POST" }.url.endsWith("/rpc/$rpc"))
            assertFalse(server.requests.any { it.url.contains("apply_") || it.url.contains("projection") })
        }
    }
    @Test fun `lost reply survives restart and retry does not add another remote record`() = runTest {
        val directory = temporary.newFolder("journal"); val server = Server().apply { loseFirstReply = true }
        val gateway = InformationDeliveryGateway(Connections(), server); val record = record(); val ready = gateway.prepare(record)
        assertTrue(runCatching { InformationDeliveryJournal(directory).deliver(record, ready, gateway) }.isFailure)
        val restarted = InformationDeliveryJournal(directory)
        assertEquals(InformationDeliveryState.RETRY_REQUIRED, restarted.attempts(record.id).single().state)
        assertTrue(restarted.deliver(record, gateway.prepare(record), gateway).duplicate)
        val confirmed = restarted.attempts(record.id).single()
        assertEquals(InformationDeliveryState.DELIVERED, confirmed.state)
        assertEquals(2, confirmed.attemptCount)
        assertEquals(1, server.requests.count { it.method == "POST" })
        directory.listFiles()!!.filter { it.extension == "json" }.forEach {
            assertFalse(it.readText().contains("secret-")); assertFalse(it.readText().contains("payload_text"))
        }
    }
    @Test fun `separate journal instances allow concurrent reads and delivery writes`() = runTest {
        val directory = temporary.newFolder("concurrent-journal")
        val gateway = InformationDeliveryGateway(Connections(), Server())
        val record = record()
        val prepared = gateway.prepare(record)
        InformationDeliveryJournal(directory).deliver(record, prepared, gateway)
        val start = java.util.concurrent.CountDownLatch(1)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(8)
        try {
            val tasks = (0 until 8).map { worker ->
                pool.submit<Unit> {
                    val journal = InformationDeliveryJournal(directory)
                    start.await()
                    if (worker == 0) {
                        repeat(30) { kotlinx.coroutines.runBlocking { journal.deliver(record, prepared, gateway) } }
                    } else {
                        repeat(100) { assertEquals(record.id, journal.attempts(record.id).single().recordId) }
                    }
                }
            }
            start.countDown()
            tasks.forEach { it.get(30, java.util.concurrent.TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
        assertEquals(InformationDeliveryState.DELIVERED, InformationDeliveryJournal(directory).attempts(record.id).single().state)
    }

    @Test fun `account and project changes invalidate confirmation before any write`() = runTest {
        val connections = Connections(); val server = Server(); val gateway = InformationDeliveryGateway(connections, server); val record = record()
        val prepared = gateway.prepare(record)
        connections.config = InformationConnection("https://other.supabase.co", connections.config.publishableKey, userId, "fixture@example.test", "new-access", "new-refresh")
        assertTrue(runCatching { gateway.deliver(record, prepared) }.isFailure)
        assertTrue(server.requests.none { it.method == "POST" })
        connections.config = InformationConnection("https://example.supabase.co", connections.config.publishableKey, "99999999-9999-4999-8999-999999999999", "other@example.test", "other", "refresh")
        assertTrue(runCatching { gateway.deliver(record, prepared) }.isFailure)
        assertNull(server.stored)
        assertEquals(1, server.requests.size) // Only the original preparation is allowed to contact a server.
    }
    @Test fun `changed source or mismatched server receipt never reports delivered`() = runTest {
        val server = Server(); val gateway = InformationDeliveryGateway(Connections(), server); val record = record()
        val prepared = gateway.prepare(record)
        val changed = InformationRecordCodec.decode(record.canonical.replace("12345678901234567890.0010", "123"))
        assertTrue(runCatching { gateway.deliver(changed, prepared) }.isFailure)
        assertNull(server.stored)
        server.responseId = "99999999-9999-4999-8999-999999999999"
        assertTrue(runCatching { gateway.deliver(record, prepared) }.isFailure)
    }
    @Test fun `missing stored fingerprint cannot be substituted from a successful POST`() = runTest {
        val server = Server().apply { omitStoredFingerprint = true }
        val gateway = InformationDeliveryGateway(Connections(), server)
        val record = record()
        val journal = InformationDeliveryJournal(temporary.newFolder())
        val prepared = gateway.prepare(record)
        repeat(2) {
            val failure = runCatching { journal.deliver(record, prepared, gateway) }.exceptionOrNull() as InformationDeliveryFailure
            assertEquals(InformationDeliveryStage.VERIFY, failure.stage)
            assertEquals(InformationDeliveryIssue.INVALID_RESPONSE, failure.issue)
            assertEquals(InformationDeliveryState.RETRY_REQUIRED, journal.attempts(record.id).single().state)
        }
        assertEquals(1, server.requests.count { it.method == "POST" })
    }

    @Test fun `session changes during delivery keep status unresolved`() = runTest {
        val connections = Connections(); val server = Server().apply { afterPost = { connections.clearSession(InformationOwner.FITNESS) } }
        val gateway = InformationDeliveryGateway(connections, server); val record = record(); val journal = InformationDeliveryJournal(temporary.newFolder())
        assertTrue(runCatching { journal.deliver(record, gateway.prepare(record), gateway) }.isFailure)
        assertEquals(InformationDeliveryState.RETRY_REQUIRED, journal.attempts(record.id).single().state)
    }
    @Test fun `stored payload is compared and escaped response envelope may exceed one MiB`() = runTest {
        val base = record()
        val large = InformationRecordCodec.decode(base.canonical.replace("\"보존\"", JsonPrimitive("\"".repeat(300000)).toString()))
        assertTrue(large.canonical.toByteArray().size < InformationRecordCodec.MAX_BYTES)
        val server = Server(); val gateway = InformationDeliveryGateway(Connections(), server)
        gateway.deliver(large, gateway.prepare(large))
        server.returnWrongPayload = true
        assertTrue(runCatching { gateway.deliver(large, gateway.prepare(large)) }.isFailure)
    }
    @Test fun `refresh is bound to original account and saves rotated tokens without logging them`() = runTest {
        val connections = Connections(); var refreshCalls = 0
        val gateway = InformationDeliveryGateway(connections, NutritionHttpTransport { request ->
            when {
                request.url.contains("grant_type=refresh_token") -> { refreshCalls++; NutritionHttpResponse(200,
                    "{\"user\":{\"id\":\"$userId\",\"email\":\"fixture@example.test\"},\"access_token\":\"rotated\",\"refresh_token\":\"rotated-refresh\"}") }
                request.headers["Authorization"] == "Bearer secret-access" -> NutritionHttpResponse(401, "{}")
                else -> NutritionHttpResponse(200, "{\"id\":\"$userId\",\"email\":\"fixture@example.test\"}")
            }
        })
        gateway.prepare(record())
        assertEquals(1, refreshCalls); assertEquals("rotated", connections.config.accessToken)
        assertFalse(connections.config.toString().contains("rotated"))
    }

    @Test fun `logout or another user during refresh cannot replace a session or submit`() = runTest {
        for (signOut in listOf(false, true)) {
            val connections = Connections()
            var refreshCalls = 0
            var requests = 0
            val owner = record().owner
            val broken = InformationDeliveryGateway(connections, NutritionHttpTransport { request ->
                requests++
                when {
                    request.url.endsWith("/auth/v1/user") -> NutritionHttpResponse(401, "{}")
                    request.url.endsWith("grant_type=refresh_token") -> {
                        refreshCalls++
                        if (signOut) connections.clearSession(owner)
                        val id = if (signOut) userId else "99999999-9999-4999-8999-999999999999"
                        NutritionHttpResponse(200, """{"user":{"id":"$id"},"access_token":"other","refresh_token":"other-refresh"}""")
                    }
                    else -> throw AssertionError("Unexpected write")
                }
            })
            val prepared = InformationDeliveryGateway(connections, Server()).prepare(record())
            val failure = runCatching { broken.deliver(record(), prepared) }.exceptionOrNull() as InformationDeliveryFailure
            assertEquals(InformationDeliveryIssue.ACCOUNT_CHANGED, failure.issue)
            assertEquals(1, refreshCalls)
            assertEquals(2, requests)
            assertEquals(if (signOut) "" else "secret-access", connections.config.accessToken)
        }
    }

    @Test fun `logout on a second adapter cannot be overwritten during session storage`() = runTest {
        val backing = Connections()
        val owner = InformationOwner.FITNESS
        val signOutAdapter = object : InformationConnectionStore by backing {}
        val otherWindow = InformationDeliveryGateway(signOutAdapter, Server())
        val started = CountDownLatch(1)
        val logoutDone = CountDownLatch(1)
        val logout = Thread {
            started.countDown()
            otherWindow.signOut(owner)
            logoutDone.countDown()
        }
        val savingAdapter = object : InformationConnectionStore by backing {
            override fun saveSession(
                owner: InformationOwner, userId: String, email: String, accessToken: String, refreshToken: String,
            ) {
                // Interleave the other window after the old session check, before the write.
                logout.start()
                assertTrue(started.await(5, TimeUnit.SECONDS))
                assertFalse(logoutDone.await(150, TimeUnit.MILLISECONDS))
                backing.saveSession(owner, userId, email, accessToken, refreshToken)
            }
        }
        val login = InformationDeliveryGateway(savingAdapter, NutritionHttpTransport {
            NutritionHttpResponse(200, """{"user":{"id":"$userId"},"access_token":"new","refresh_token":"rotated"}""")
        })
        login.signIn(owner, "fixture@example.test", "fixture-password")
        assertTrue(logoutDone.await(5, TimeUnit.SECONDS))
        assertEquals("", backing.config.userId)
        assertEquals("", backing.config.accessToken)
        assertEquals("", backing.config.refreshToken)
    }

    @Test fun `authentication permits only one refresh on repeated 401`() = runTest {
        val requests = mutableListOf<String>()
        val gateway = InformationDeliveryGateway(Connections(), NutritionHttpTransport { request ->
            requests += request.method
            if (request.method == "GET") NutritionHttpResponse(401, "{}")
            else NutritionHttpResponse(200, """{"user":{"id":"$userId"},"access_token":"next","refresh_token":"next-refresh"}""")
        })
        val failure = runCatching { gateway.prepare(record()) }.exceptionOrNull() as InformationDeliveryFailure
        assertEquals(InformationDeliveryIssue.SIGN_IN, failure.issue)
        assertEquals(listOf("GET", "POST", "GET"), requests)
    }

    @Test fun `delivery status selects a safe next action and does not automatically retry`() = runTest {
        val record = record()
        val marker = "fixture@example.test token-private /private/path ${record.canonical}"
        val errors = mapOf(
            400 to InformationDeliveryIssue.CORRECT_RECORD,
            401 to InformationDeliveryIssue.SIGN_IN,
            403 to InformationDeliveryIssue.SIGN_IN,
            409 to InformationDeliveryIssue.CONFLICT,
            422 to InformationDeliveryIssue.CORRECT_RECORD,
            429 to InformationDeliveryIssue.RATE_LIMIT,
            503 to InformationDeliveryIssue.SERVER,
            200 to InformationDeliveryIssue.INVALID_RESPONSE,
            -1 to InformationDeliveryIssue.TIMEOUT,
            -2 to InformationDeliveryIssue.NETWORK,
        )
        for ((code, expected) in errors) {
            var posts = 0
            val server = Server()
            val gateway = InformationDeliveryGateway(Connections(), NutritionHttpTransport { request ->
                if (request.method != "POST") return@NutritionHttpTransport server.execute(request)
                posts++
                when (code) {
                    -1 -> throw java.net.SocketTimeoutException(marker)
                    -2 -> throw IOException(marker)
                    else -> NutritionHttpResponse(code, marker)
                }
            })
            val journal = InformationDeliveryJournal(temporary.newFolder())
            val prepared = gateway.prepare(record)
            val failure = runCatching { journal.deliver(record, prepared, gateway) }.exceptionOrNull() as InformationDeliveryFailure
            val attempt = journal.attempts(record.id).single()
            assertEquals(1, posts)
            assertEquals(expected, failure.issue)
            assertEquals(expected.hint, failure.message)
            assertEquals(expected, attempt.issue)
            assertEquals(InformationDeliveryStage.SUBMIT, attempt.stage)
            assertEquals(expected.hint, attempt.message)
            // Even a hostile legacy message must never enter the diagnostic export.
            val output = attempt.copy(message = marker).diagnosticJson()
            assertEquals("""{"state":"RETRY_REQUIRED","stage":"SUBMIT","issue":"$expected","attempt_count":1}""", output)
            assertEquals(output, attempt.toString())
            assertFalse(attempt.target.toString().contains(userId))
        }
    }

    @Test fun `a failed retry lookup cannot submit and a confirmed empty inbox can`() = runTest {
        val server = Server()
        val record = record()
        val journal = InformationDeliveryJournal(temporary.newFolder())
        val gateway = InformationDeliveryGateway(Connections(), server)
        val prepared = gateway.prepare(record)
        server.afterPost = { server.stored = null; throw IOException("connection dropped") }
        assertTrue(runCatching { journal.deliver(record, prepared, gateway) }.isFailure)
        server.afterPost = null
        server.beforeGet = { throw IOException("read failed") }
        assertTrue(runCatching { journal.deliver(record, prepared, gateway) }.isFailure)
        assertEquals(InformationDeliveryStage.VERIFY, journal.attempts(record.id).single().stage)
        assertEquals(1, server.requests.count { it.method == "POST" })
        server.beforeGet = null
        assertFalse(journal.deliver(record, prepared, gateway).duplicate)
        assertEquals(2, server.requests.count { it.method == "POST" })
        assertEquals(3, journal.attempts(record.id).single().attemptCount)
    }

    @Test fun `interrupted journal from a previous version verifies before any new write`() = runTest {
        val server = Server()
        val record = record()
        val gateway = InformationDeliveryGateway(Connections(), server)
        val prepared = gateway.prepare(record)
        val directory = temporary.newFolder()
        val journal = InformationDeliveryJournal(directory)
        server.afterPost = { throw kotlinx.coroutines.CancellationException("private") }
        val cancelled = runCatching { journal.deliver(record, prepared, gateway) }.exceptionOrNull()
        assertTrue(cancelled is kotlinx.coroutines.CancellationException)
        assertEquals(InformationDeliveryIssue.CANCELLED, journal.attempts(record.id).single().issue)
        val file = directory.listFiles()!!.single { it.extension == "json" }
        val previous = InformationRecordCodec.parseObject(file.readText())
        file.writeText(JsonObject(previous.filterKeys { it !in setOf("stage", "issue", "attempt_count") } +
            ("state" to JsonPrimitive("SENDING"))).toString())
        val restarted = InformationDeliveryJournal(directory)
        assertEquals(1, restarted.attempts(record.id).single().attemptCount)
        assertTrue(restarted.deliver(record, prepared, gateway).duplicate)
        assertEquals(1, server.requests.count { it.method == "POST" })
    }
}
