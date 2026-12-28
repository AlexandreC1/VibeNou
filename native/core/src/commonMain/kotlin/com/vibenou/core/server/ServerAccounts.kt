package com.vibenou.core.server

import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.AuthProblem
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.ProofNotice
import com.vibenou.core.auth.SecondStep
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.Step
import com.vibenou.core.auth.StepAnswer
import com.vibenou.core.auth.StepKey
import com.vibenou.core.auth.problem
import com.vibenou.core.chat.Devices
import com.vibenou.core.me.AccountEraser
import com.vibenou.core.me.Kept
import kotlinx.serialization.Serializable

@Serializable
private data class Entry(val email: String, val password: String, val language: String? = null)

@Serializable
private data class Entered(val id: String, val email: String, val token: String, val step: Boolean = false)

@Serializable
private data class Asked(val email: String, val language: String)

@Serializable
private data class Tongue(val language: String)

@Serializable
private data class Reset(val email: String, val code: String, val password: String)

@Serializable
private data class Code(val code: String)

@Serializable
private data class Proof(val password: String, val code: String? = null)

@Serializable
private data class Doing(val `do`: String, val code: String? = null)

@Serializable
private data class Answered(val done: Boolean = false, val codes: List<String> = emptyList(), val left: Int? = null, val wait: Int? = null)

@Serializable
private data class Key(val secret: String, val link: String)

@Serializable
internal data class Known(val confirmed: Boolean = false)

@Serializable
private data class Phone(val token: String, val system: String)

class ServerAuth(private val server: Server, private val language: () -> String) : AuthGateway {
    override suspend fun signIn(email: String, password: String) = enter("/auth/sign-in", Entry(email, password))

    override suspend fun signUp(email: String, password: String) = enter("/auth/join", Entry(email, password, language()))

    override suspend fun signOut(session: Session) {
        server.with(session) { post("/auth/sign-out") }
    }

    override suspend fun forgot(email: String, language: String) =
        server.with(null) { post("/auth/forgot", encode(Asked(email, language))) }.trouble()

    override suspend fun reset(email: String, code: String, password: String) =
        server.with(null) { post("/auth/reset", encode(Reset(email, code, password))) }.trouble()

    override suspend fun sendConfirmation(session: Session, language: String) =
        server.with(session) { post("/auth/code", encode(Tongue(language))) }.trouble()

    override suspend fun confirm(session: Session, code: String) =
        server.with(session) { post("/auth/confirm", encode(Code(code))) }.trouble()

    override suspend fun confirmed(session: Session): Boolean? =
        (server.with(session) { json.decodeFromString<Known>(get("/me")).confirmed } as? Kept.Yes)?.value

    override suspend fun prove(session: Session, password: String, code: String?): ProofNotice? =
        when (val kept = server.with(session) { json.decodeFromString<Answered>(post("/auth/again", encode(Proof(password, code)))) }) {
            is Kept.Yes -> StepAnswer(kept.value.done, left = kept.value.left, wait = kept.value.wait).problem()
            is Kept.No -> when {
                kept.offline -> ProofNotice.Offline
                kept.reason == "wrong" -> ProofNotice.WrongPassword
                kept.reason == "slow" -> ProofNotice.Wait(15)
                kept.reason == "out" -> ProofNotice.SignedOut
                else -> ProofNotice.Failed
            }
        }

    private suspend fun enter(path: String, entry: Entry): AuthResult =
        when (val kept = server.with(null) { json.decodeFromString<Entered>(post(path, encode(entry))) }) {
            is Kept.Yes -> kept.value.let { AuthResult.Success(Session(it.id, it.email, it.token, if (it.step) Step.Asked else Step.Off)) }
            is Kept.No -> AuthResult.Failure(kept.trouble() ?: AuthProblem.Unknown)
        }

    private fun Kept<*>.trouble(): AuthProblem? = when {
        this !is Kept.No -> null
        offline -> AuthProblem.Offline
        reason == "wrong" -> AuthProblem.WrongCredentials
        reason == "taken" -> AuthProblem.EmailTaken
        reason == "held" -> AuthProblem.Suspended
        reason == "slow" -> AuthProblem.TooManyTries
        reason == "code" -> AuthProblem.WrongCode
        else -> AuthProblem.Unknown
    }
}

class ServerSecondStep(private val server: Server) : SecondStep {
    override suspend fun start(session: Session): Kept<StepKey> = server.with(session) {
        json.decodeFromString<Key>(post("/auth/step", encode(Doing("start")))).let { StepKey(it.secret, it.link) }
    }

    override suspend fun confirm(session: Session, code: String) = answer(session, "confirm", code)
    override suspend fun pass(session: Session, code: String) = answer(session, "pass", code)
    override suspend fun stop(session: Session, code: String) = answer(session, "stop", code)

    private suspend fun answer(session: Session, what: String, code: String): Kept<StepAnswer> = server.with(session) {
        json.decodeFromString<Answered>(post("/auth/step", encode(Doing(what, code)))).let { StepAnswer(it.done, it.codes, it.left, it.wait) }
    }
}

class ServerEraser(private val server: Server) : AccountEraser {
    override suspend fun erase(session: Session): Kept<Unit> = server.with(session) { post("/me/leave") }.empty()
}

class ServerDevices(private val server: Server, private val system: String) : Devices {
    override suspend fun add(id: String, token: String): Kept<Unit> = server.run { put("/devices/$id", encode(Phone(token, system))) }.empty()
    override suspend fun remove(session: Session, id: String): Kept<Unit> = server.with(session) { delete("/devices/$id") }.empty()
}

internal fun Kept<*>.empty(): Kept<Unit> = if (this is Kept.No) this else Kept.Yes(Unit)
