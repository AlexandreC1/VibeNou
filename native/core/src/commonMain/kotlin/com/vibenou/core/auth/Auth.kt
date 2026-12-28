package com.vibenou.core.auth

data class Session(val userId: String, val email: String, val idToken: String, val refreshToken: String)

enum class AuthProblem { WrongCredentials, EmailTaken, WeakPassword, TooManyTries, Disabled, Offline, Unknown }

sealed interface AuthResult {
    data class Success(val session: Session) : AuthResult
    data class Failure(val problem: AuthProblem) : AuthResult
}

interface AuthGateway {
    suspend fun signIn(email: String, password: String): AuthResult
    suspend fun sendPasswordReset(email: String): AuthProblem?
    suspend fun signUp(email: String, password: String): AuthResult
    suspend fun sendConfirmation(session: Session, language: String): AuthProblem?
    suspend fun confirmed(session: Session): Boolean?
    suspend fun renew(session: Session): AuthResult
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
