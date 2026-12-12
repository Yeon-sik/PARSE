package com.pricetrace.receiptscanner.information

import com.pricetrace.receiptocr.fitness.*
import com.pricetrace.receiptocr.pricetrace.PriceTraceSupabaseConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.net.SocketTimeoutException
import kotlinx.serialization.json.*

/** Credentials remain in the platform's existing credential store, never in delivery receipts. */
class InformationConnection(
    val url: String, val publishableKey: String, val userId: String = "", val email: String = "",
    val accessToken: String = "", val refreshToken: String = "",
) {
    val origin: String get() = url.trim().trimEnd('/')
    override fun toString() = "InformationConnection(configured=${url.isNotBlank()})"
}

interface InformationConnectionStore {
    fun read(owner: InformationOwner): InformationConnection
    fun saveConnection(owner: InformationOwner, url: String, publishableKey: String)
    fun saveSession(owner: InformationOwner, userId: String, email: String, accessToken: String, refreshToken: String)
    fun clearSession(owner: InformationOwner)
}

data class InformationDeliveryTarget(val owner: InformationOwner, val origin: String, val userId: String, val email: String) {
    override fun toString() = "InformationDeliveryTarget(owner=$owner)"
}
class PreparedInformationDelivery internal constructor(val recordId: String, val fingerprint: String, val target: InformationDeliveryTarget)
data class InformationDeliveryReceipt(val recordId: String, val duplicate: Boolean, val remoteFingerprint: String)

/** Sends only to a private owner inbox. Native projection is deliberately absent from this client. */
class InformationDeliveryGateway(
    private val connections: InformationConnectionStore,
    private val transport: NutritionHttpTransport = HttpsNutritionHttpTransport(4 * InformationRecordCodec.MAX_BYTES),
) {
    private companion object {
        // Android creates independent adapters over the same preferences. Keep the session
        // comparison and mutation atomic across gateways, without locking network calls.
        val sessionMutationLock = Any()
    }

    fun connection(owner: InformationOwner): InformationConnection = connections.read(owner)
    fun configure(owner: InformationOwner, url: String, key: String) {
        require(PriceTraceSupabaseConfig.validateConnection(url, key) == null) { "HTTPS 서버 주소와 공개 키를 확인하세요." }
        synchronized(sessionMutationLock) { connections.saveConnection(owner, url.trim().trimEnd('/'), key.trim()) }
    }
    fun signOut(owner: InformationOwner) = synchronized(sessionMutationLock) { connections.clearSession(owner) }

    // Narrow RPC bridge: credentials stay in the existing encrypted owner stores.
    internal suspend fun careRpc(owner: InformationOwner, rpc: String, body: JsonObject, publicRead: Boolean = false): JsonElement {
        val allowed = when (owner) {
            InformationOwner.PRICETRACE -> setOf("search_care_places_v1", "register_care_place_v1")
            InformationOwner.CASHOS -> setOf("finance_care_expenses_v1", "finance_link_care_place_v1")
            else -> emptySet()
        }
        require(rpc in allowed && (!publicRead || rpc == "search_care_places_v1"))
        val config = if (publicRead) checkedConnection(owner) else authenticate(owner).first
        val response = request(config, "POST", "/rest/v1/rpc/$rpc", body.toString(), authenticated = !publicRead, stage = InformationDeliveryStage.CARE)
        checkUnchanged(owner, config, InformationDeliveryStage.CARE)
        return InformationRecordCodec.parseValue(response.body, 512 * 1024)
    }

    suspend fun signIn(owner: InformationOwner, email: String, password: String) {
        val config = checkedConnection(owner)
        require(email.isNotBlank() && password.isNotBlank()) { "이메일과 비밀번호를 입력하세요." }
        val result = request(config, "POST", "/auth/v1/token?grant_type=password", buildJsonObject {
            put("email", email.trim()); put("password", password)
        }.toString(), authenticated = false)
        saveAuth(owner, config, result.body, allowNewAccount = config.userId.isBlank())
    }

    suspend fun prepare(record: InformationRecord): PreparedInformationDelivery {
        val (config, user) = authenticate(record.owner)
        return PreparedInformationDelivery(record.id, record.fingerprint,
            InformationDeliveryTarget(record.owner, config.origin, user.text("id"), user["email"]?.jsonPrimitive?.content.orEmpty()))
    }

    suspend fun deliver(record: InformationRecord, prepared: PreparedInformationDelivery): InformationDeliveryReceipt =
        deliver(record, prepared, verifyFirst = false)

    internal suspend fun deliver(
        record: InformationRecord,
        prepared: PreparedInformationDelivery,
        verifyFirst: Boolean,
    ): InformationDeliveryReceipt {
        require(record.id == prepared.recordId && record.fingerprint == prepared.fingerprint && record.owner == prepared.target.owner) {
            "확인한 기록이 변경됐습니다. 수신 계정부터 다시 확인하세요."
        }
        val (config, _) = authenticate(record.owner, prepared.target)
        val (rpc, table) = routes(record.owner)
        // A prior POST may have committed despite a lost reply. Only an authenticated empty
        // inbox lookup permits retrying the exact same record on this explicit user action.
        if (verifyFirst) {
            val found = verify(record, config, table, expectedFingerprint = null)
            if (found != null) return InformationDeliveryReceipt(record.id, true, found)
        }
        val body = buildJsonObject {
            put("p_payload_text", record.canonical); put("p_expected_user_id", prepared.target.userId)
        }.toString()
        checkUnchanged(record.owner, config, InformationDeliveryStage.SUBMIT)
        val response = request(config, "POST", "/rest/v1/rpc/$rpc", body, stage = InformationDeliveryStage.SUBMIT)
        val receipt = parseResponse(InformationDeliveryStage.SUBMIT) {
            val json = InformationRecordCodec.parseObject(response.body)
            require(json.text("record_id") == record.id)
            val duplicate = json.getValue("duplicate").jsonPrimitive
            require(!duplicate.isString)
            InformationDeliveryReceipt(record.id, duplicate.boolean, json.fingerprint())
        }
        verify(record, config, table, receipt.remoteFingerprint)
        return receipt
    }

    private suspend fun verify(
        record: InformationRecord, config: InformationConnection, table: String, expectedFingerprint: String?,
    ): String? {
        val stage = InformationDeliveryStage.VERIFY
        checkUnchanged(record.owner, config, stage)
        val path = "/rest/v1/$table?select=payload_text,content_fingerprint" +
            "&record_id=eq.${record.id}&user_id=eq.${config.userId}&limit=1"
        val stored = request(config, "GET", path, stage = stage)
        val result = parseResponse(stage) {
            val rows = InformationRecordCodec.parseValue(stored.body, 4 * InformationRecordCodec.MAX_BYTES).jsonArray
            if (rows.isEmpty() && expectedFingerprint == null) return@parseResponse null
            val row = rows.single().jsonObject
            // SQL and JVM escaping may differ. Compare canonical content, not local and SQL hashes.
            val remote = InformationRecordCodec.decode(row.text("payload_text"), record.owner)
            if (remote.canonical != record.canonical) throw InformationDeliveryFailure(stage, InformationDeliveryIssue.CONFLICT)
            val fingerprint = row.fingerprint()
            require(expectedFingerprint == null || fingerprint == expectedFingerprint)
            fingerprint
        }
        checkUnchanged(record.owner, config, stage)
        return result
    }

    private fun JsonObject.fingerprint() = text("content_fingerprint").also { require(Regex("[0-9a-f]{64}").matches(it)) }

    private suspend fun authenticate(
        owner: InformationOwner, expected: InformationDeliveryTarget? = null,
    ): Pair<InformationConnection, JsonObject> {
        var config = checkedConnection(owner)
        if (expected != null && (config.origin != expected.origin || config.userId != expected.userId)) {
            throw InformationDeliveryFailure(InformationDeliveryStage.ACCOUNT, InformationDeliveryIssue.ACCOUNT_CHANGED)
        }
        if (config.userId.isBlank() || config.accessToken.isBlank()) {
            throw InformationDeliveryFailure(InformationDeliveryStage.ACCOUNT, InformationDeliveryIssue.SIGN_IN)
        }
        var response = request(config, "GET", "/auth/v1/user", allowRefresh = config.refreshToken.isNotBlank())
        if (response.statusCode == 401) {
            checkUnchanged(owner, config)
            val refreshed = request(config, "POST", "/auth/v1/token?grant_type=refresh_token", buildJsonObject {
                put("refresh_token", config.refreshToken)
            }.toString(), authenticated = false)
            config = saveAuth(owner, config, refreshed.body, allowNewAccount = false)
            response = request(config, "GET", "/auth/v1/user")
        }
        val user = parseResponse(InformationDeliveryStage.ACCOUNT) {
            InformationRecordCodec.parseObject(response.body).also {
                if (it.text("id") != config.userId) throw InformationDeliveryFailure(
                    InformationDeliveryStage.ACCOUNT, InformationDeliveryIssue.ACCOUNT_CHANGED,
                )
            }
        }
        checkUnchanged(owner, config)
        return config to user
    }

    private fun saveAuth(
        owner: InformationOwner, previous: InformationConnection, body: String, allowNewAccount: Boolean,
    ): InformationConnection {
        val next = parseResponse(InformationDeliveryStage.ACCOUNT) {
            val root = InformationRecordCodec.parseObject(body)
            val user = root.getValue("user").jsonObject
            val id = user.text("id")
            require(Regex("[0-9a-f-]{36}").matches(id))
            if (!allowNewAccount && id != previous.userId) throw InformationDeliveryFailure(
                InformationDeliveryStage.ACCOUNT, InformationDeliveryIssue.ACCOUNT_CHANGED,
            )
            InformationConnection(previous.url, previous.publishableKey, id, user["email"]?.jsonPrimitive?.content.orEmpty(),
                root.text("access_token"), root.text("refresh_token"))
        }
        synchronized(sessionMutationLock) {
            checkUnchanged(owner, previous)
            connections.saveSession(owner, next.userId, next.email, next.accessToken, next.refreshToken)
            checkUnchanged(owner, next)
        }
        return next
    }

    private fun checkedConnection(owner: InformationOwner): InformationConnection = connections.read(owner).also {
        if (PriceTraceSupabaseConfig.validateConnection(it.url, it.publishableKey) != null) {
            throw InformationDeliveryFailure(InformationDeliveryStage.ACCOUNT, InformationDeliveryIssue.ACCOUNT_CHANGED)
        }
    }

    private fun checkUnchanged(owner: InformationOwner, previous: InformationConnection, stage: InformationDeliveryStage = InformationDeliveryStage.ACCOUNT) {
        val current = connections.read(owner)
        if (current.origin != previous.origin || current.publishableKey != previous.publishableKey ||
            current.userId != previous.userId || current.accessToken != previous.accessToken || current.refreshToken != previous.refreshToken
        ) throw InformationDeliveryFailure(stage, InformationDeliveryIssue.ACCOUNT_CHANGED)
    }

    private inline fun <T> parseResponse(stage: InformationDeliveryStage, block: () -> T): T = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: InformationDeliveryFailure) {
        throw failure
    } catch (_: Exception) {
        throw InformationDeliveryFailure(stage, InformationDeliveryIssue.INVALID_RESPONSE)
    }

    private suspend fun request(
        config: InformationConnection, method: String, path: String, body: String? = null,
        authenticated: Boolean = true, stage: InformationDeliveryStage = InformationDeliveryStage.ACCOUNT,
        allowRefresh: Boolean = false,
    ): NutritionHttpResponse {
        currentCoroutineContext().ensureActive()
        val response = try {
            transport.execute(NutritionHttpRequest(method, config.origin + path, buildMap {
                put("apikey", config.publishableKey); put("Content-Type", "application/json")
                if (authenticated) put("Authorization", "Bearer ${config.accessToken}")
            }, body))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SocketTimeoutException) {
            throw InformationDeliveryFailure(stage, InformationDeliveryIssue.TIMEOUT)
        } catch (_: Exception) {
            throw InformationDeliveryFailure(stage, InformationDeliveryIssue.NETWORK)
        }
        currentCoroutineContext().ensureActive()
        if (response.statusCode in 200..299 || (response.statusCode == 401 && allowRefresh)) return response
        val issue = when (response.statusCode) {
            401, 403 -> InformationDeliveryIssue.SIGN_IN
            429 -> InformationDeliveryIssue.RATE_LIMIT
            408, 504 -> InformationDeliveryIssue.TIMEOUT
            in 500..599 -> InformationDeliveryIssue.SERVER
            409 -> if (stage == InformationDeliveryStage.SUBMIT) InformationDeliveryIssue.CONFLICT else InformationDeliveryIssue.INVALID_RESPONSE
            400, 422 -> if (stage == InformationDeliveryStage.ACCOUNT) InformationDeliveryIssue.SIGN_IN else InformationDeliveryIssue.CORRECT_RECORD
            else -> InformationDeliveryIssue.INVALID_RESPONSE
        }
        throw InformationDeliveryFailure(stage, issue)
    }

    private fun JsonObject.text(key: String): String = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?.takeIf { it.isNotBlank() } ?: error("필수 응답 값이 없습니다: $key")
    private fun routes(owner: InformationOwner): Pair<String, String> = when (owner) {
        InformationOwner.FITNESS -> "fitness_ingest_information_record_v1" to "fitness_information_inbox"
        InformationOwner.CASHOS -> "finance_ingest_information_record_v1" to "finance_information_inbox"
        InformationOwner.PRICETRACE -> "ingest_pricetrace_information_record_v1" to "pricetrace_information_inbox"
        InformationOwner.HEALTHTRACE -> "health_ingest_information_record_v1" to "health_information_inbox"
    }
}
