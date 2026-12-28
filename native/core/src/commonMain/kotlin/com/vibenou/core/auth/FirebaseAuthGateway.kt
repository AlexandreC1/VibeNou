package com.vibenou.core.auth

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class FirebaseAuthGateway(
    private val http: HttpClient,
    private val apiKey: String,
    private val baseUrl: String = "https://identitytoolkit.googleapis.com/v1",
) : AuthGateway {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun signIn(email: String, password: String): AuthResult = try {
        val response = post("signInWithPassword", json.encodeToString(SignInBody(email, password)))
        if (response.status.isSuccess()) {
            val body = json.decodeFromString<SignInReply>(response.bodyAsText())
            AuthResult.Success(Session(body.localId, body.email, body.idToken, body.refreshToken))
        } else {
            AuthResult.Failure(problemOf(response.bodyAsText()))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        AuthResult.Failure(AuthProblem.Offline)
    } catch (e: Exception) {
        AuthResult.Failure(AuthProblem.Unknown)
    }

    override suspend fun sendPasswordReset(email: String): AuthProblem? = try {
        val response = post("sendOobCode", json.encodeToString(ResetBody(email)))
        if (response.status.isSuccess()) null else problemOf(response.bodyAsText())
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        AuthProblem.Offline
    } catch (e: Exception) {
        AuthProblem.Unknown
    }

    private suspend fun post(action: String, body: String): HttpResponse =
        http.post("$baseUrl/accounts:$action") {
            header("x-goog-api-key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    private fun problemOf(body: String): AuthProblem {
        val code = runCatching { json.decodeFromString<ErrorReply>(body).error.message }
            .getOrNull()?.substringBefore(' ').orEmpty()
        return when (code) {
            "INVALID_LOGIN_CREDENTIALS", "INVALID_PASSWORD", "EMAIL_NOT_FOUND", "INVALID_EMAIL" ->
                AuthProblem.WrongCredentials
            "TOO_MANY_ATTEMPTS_TRY_LATER" -> AuthProblem.TooManyTries
            "USER_DISABLED" -> AuthProblem.Disabled
            else -> AuthProblem.Unknown
        }
    }
}

@Serializable
private data class SignInBody(val email: String, val password: String, val returnSecureToken: Boolean = true)

@Serializable
private data class ResetBody(val email: String, val requestType: String = "PASSWORD_RESET")

@Serializable
private data class SignInReply(
    val localId: String,
    val email: String,
    val idToken: String,
    val refreshToken: String,
)

@Serializable
private data class ErrorReply(@SerialName("error") val error: ErrorBody)

@Serializable
private data class ErrorBody(val message: String = "")
