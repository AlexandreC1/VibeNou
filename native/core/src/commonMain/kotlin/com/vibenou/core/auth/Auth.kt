package com.vibenou.core.auth

enum class Step { Off, On, Asked }

data class Session(val userId: String, val email: String, val token: String, val step: Step = Step.Off)

val Session.stepOn: Boolean get() = step != Step.Off
val Session.needsCode: Boolean get() = step == Step.Asked

enum class AuthProblem { WrongCredentials, EmailTaken, WeakPassword, TooManyTries, WrongCode, Suspended, Offline, Unknown }

sealed interface AuthResult {
    data class Success(val session: Session) : AuthResult
    data class Failure(val problem: AuthProblem) : AuthResult
}

interface AuthGateway {
    suspend fun signIn(email: String, password: String): AuthResult
    suspend fun signUp(email: String, password: String): AuthResult
    suspend fun signOut(session: Session)
    suspend fun forgot(email: String, language: String): AuthProblem?
    suspend fun reset(email: String, code: String, password: String): AuthProblem?
    suspend fun sendConfirmation(session: Session, language: String): AuthProblem?
    suspend fun confirm(session: Session, code: String): AuthProblem?
    suspend fun confirmed(session: Session): Boolean?
    suspend fun prove(session: Session, password: String, code: String?): ProofNotice?
}

interface SessionVault {
    fun read(): Session?
    fun write(session: Session)
    fun clear()
}

fun looksLikeEmail(value: String): Boolean {
    val at = value.indexOf('@')
    return at > 0 && value.indexOf('.', at) > at + 1 && !value.endsWith('.') && ' ' !in value
}
