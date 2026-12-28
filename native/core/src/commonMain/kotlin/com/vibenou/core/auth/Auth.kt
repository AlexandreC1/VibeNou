package com.vibenou.core.auth

data class Session(val userId: String, val email: String, val idToken: String, val refreshToken: String)

enum class AuthProblem { WrongCredentials, TooManyTries, Disabled, Offline, Unknown }

sealed interface AuthResult {
    data class Success(val session: Session) : AuthResult
    data class Failure(val problem: AuthProblem) : AuthResult
}

interface AuthGateway {
    suspend fun signIn(email: String, password: String): AuthResult
    suspend fun sendPasswordReset(email: String): AuthProblem?
}

interface SessionVault {
    fun read(): Session?
    fun write(session: Session)
    fun clear()
}
