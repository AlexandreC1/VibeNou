package com.vibenou.core.auth

import com.vibenou.core.firebase.Firestore
import com.vibenou.core.me.Kept
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

private val Session.claims: JsonObject?
    @OptIn(ExperimentalEncodingApi::class)
    get() = runCatching {
        val body = idToken.split('.')[1]
        val bytes = Base64.UrlSafe.decode(body.trimEnd('=').let { it.padEnd((it.length + 3) / 4 * 4, '=') })
        Json.parseToJsonElement(bytes.decodeToString()).jsonObject
    }.getOrNull()

val Session.stepOn: Boolean get() = claims?.get("step")?.jsonPrimitive?.booleanOrNull == true

val Session.needsCode: Boolean
    get() {
        val claims = claims ?: return false
        if (claims["step"]?.jsonPrimitive?.booleanOrNull != true) return false
        val time = claims["auth_time"]?.jsonPrimitive?.longOrNull
        return claims["ok"]?.jsonArray?.none { it.jsonPrimitive.longOrNull == time } ?: true
    }

data class StepKey(val secret: String, val link: String)

data class StepAnswer(
    val done: Boolean = false,
    val codes: List<String> = emptyList(),
    val left: Int? = null,
    val wait: Int? = null,
)

interface SecondStep {
    suspend fun start(session: Session): Kept<StepKey>
    suspend fun confirm(session: Session, code: String): Kept<StepAnswer>
    suspend fun pass(session: Session, code: String): Kept<StepAnswer>
    suspend fun stop(session: Session, code: String): Kept<StepAnswer>
}

class ServerSecondStep(private val firestore: Firestore) : SecondStep {
    override suspend fun start(session: Session): Kept<StepKey> = firestore.with(session) {
        val found = call("step", ask("start"))
        StepKey(found.getValue("secret").jsonPrimitive.content, found.getValue("link").jsonPrimitive.content)
    }

    override suspend fun confirm(session: Session, code: String) = answer(session, "confirm", code)
    override suspend fun pass(session: Session, code: String) = answer(session, "pass", code)
    override suspend fun stop(session: Session, code: String) = answer(session, "stop", code)

    private suspend fun answer(session: Session, what: String, code: String): Kept<StepAnswer> = firestore.with(session) {
        val found = call("step", ask(what, code))
        StepAnswer(
            done = found["done"]?.jsonPrimitive?.booleanOrNull == true,
            codes = found["codes"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
            left = found["left"]?.jsonPrimitive?.intOrNull,
            wait = found["wait"]?.jsonPrimitive?.intOrNull,
        )
    }

    private fun ask(what: String, code: String? = null) = buildJsonObject {
        put("do", what)
        if (code != null) put("code", JsonPrimitive(code))
    }
}

sealed interface ProofNotice {
    data object WrongPassword : ProofNotice
    data class WrongCode(val left: Int?) : ProofNotice
    data class Wait(val minutes: Int) : ProofNotice
    data object Offline : ProofNotice
    data object Failed : ProofNotice
    data object Unsure : ProofNotice
}

internal fun StepAnswer.problem(): ProofNotice? = when {
    done -> null
    wait != null -> ProofNotice.Wait(wait)
    else -> ProofNotice.WrongCode(left)
}

internal fun Kept.No.problem(): ProofNotice = if (offline) ProofNotice.Offline else ProofNotice.Failed

internal fun AuthProblem.toProof(): ProofNotice = when (this) {
    AuthProblem.WrongCredentials -> ProofNotice.WrongPassword
    AuthProblem.Offline -> ProofNotice.Offline
    AuthProblem.TooManyTries -> ProofNotice.Wait(15)
    else -> ProofNotice.Failed
}
