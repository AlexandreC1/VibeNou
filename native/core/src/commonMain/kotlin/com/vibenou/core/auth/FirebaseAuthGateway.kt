package com.vibenou.core.auth

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Parameters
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
    private val tokenUrl: String = "https://securetoken.googleapis.com/v1",
) : AuthGateway {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun signIn(email: String, password: String): AuthResult =
        enter("signInWithPassword", email, password)

    override suspend fun signUp(email: String, password: String): AuthResult = enter("signUp", email, password)

    override suspend fun sendPasswordReset(email: String): AuthProblem? =
        attempt { post("sendOobCode", json.encodeToString(ResetBody(email))) }

    override suspend fun sendConfirmation(session: Session, language: String): AuthProblem? =
        attempt { post("sendOobCode", json.encodeToString(ConfirmBody(session.idToken)), language) }

    override suspend fun confirmed(session: Session): Boolean? = try {
        val response = post("lookup", json.encodeToString(TokenBody(session.idToken)))
        if (!response.status.isSuccess()) null
        else json.decodeFromString<LookupReply>(response.bodyAsText()).users.firstOrNull()?.emailVerified ?: false
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    override suspend fun renew(session: Session): AuthResult = guarded {
        val response = http.submitForm(
            "$tokenUrl/token",
            Parameters.build {
                append("grant_type", "refresh_token")
                append("refresh_token", session.refreshToken)
            },
        ) { header("x-goog-api-key", apiKey) }
        if (response.status.isSuccess()) {
            val body = json.decodeFromString<RenewReply>(response.bodyAsText())
            AuthResult.Success(session.copy(idToken = body.idToken, refreshToken = body.refreshToken))
        } else {
            AuthResult.Failure(problemOf(response.bodyAsText()))
        }
    }

    private suspend fun enter(action: String, email: String, password: String): AuthResult = guarded {
        val response = post(action, json.encodeToString(SignInBody(email, password)))
        if (response.status.isSuccess()) {
            val body = json.decodeFromString<SignInReply>(response.bodyAsText())
            AuthResult.Success(Session(body.localId, body.email, body.idToken, body.refreshToken))
        } else {
            AuthResult.Failure(problemOf(response.bodyAsText()))
        }
    }

    private suspend fun guarded(block: suspend () -> AuthResult): AuthResult = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        AuthResult.Failure(AuthProblem.Offline)
    } catch (e: Exception) {
        AuthResult.Failure(AuthProblem.Unknown)
    }

    private suspend fun attempt(block: suspend () -> HttpResponse): AuthProblem? = try {
        val response = block()
        if (response.status.isSuccess()) null else problemOf(response.bodyAsText())
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        AuthProblem.Offline
    } catch (e: Exception) {
        AuthProblem.Unknown
    }

    private suspend fun post(action: String, body: String, language: String? = null): HttpResponse =
        http.post("$baseUrl/accounts:$action") {
            header("x-goog-api-key", apiKey)
            if (language != null) header("X-Firebase-Locale", language)
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    private fun problemOf(body: String): AuthProblem {
        val code = runCatching { json.decodeFromString<ErrorReply>(body).error.message }
            .getOrNull()?.substringBefore(' ').orEmpty()
        return when (code) {
            "INVALID_LOGIN_CREDENTIALS", "INVALID_PASSWORD", "EMAIL_NOT_FOUND", "INVALID_EMAIL" ->
                AuthProblem.WrongCredentials
            "EMAIL_EXISTS" -> AuthProblem.EmailTaken
            "WEAK_PASSWORD" -> AuthProblem.WeakPassword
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
private data class ConfirmBody(val idToken: String, val requestType: String = "VERIFY_EMAIL")

@Serializable
private data class TokenBody(val idToken: String)

@Serializable
private data class LookupReply(val users: List<LookupUser> = emptyList())

@Serializable
private data class LookupUser(val emailVerified: Boolean = false)

@Serializable
private data class RenewReply(
    @SerialName("id_token") val idToken: String,
    @SerialName("refresh_token") val refreshToken: String,
)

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
