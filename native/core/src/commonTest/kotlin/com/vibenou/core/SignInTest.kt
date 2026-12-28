package com.vibenou.core

import com.vibenou.core.auth.AuthProblem
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.FirebaseAuthGateway
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.auth.SignInModel
import com.vibenou.core.auth.SignInNotice
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class MemoryVault(var kept: Session? = null) : SessionVault {
    override fun read() = kept
    override fun write(session: Session) {
        kept = session
    }
    override fun clear() {
        kept = null
    }
}

class SignInTest {
    private val reply =
        """{"localId":"u1","email":"a@b.ht","idToken":"id","refreshToken":"re","registered":true,"expiresIn":"3600"}"""
    private var calls = mutableListOf<Pair<String, String>>()

    private fun gateway(status: HttpStatusCode, body: String) = FirebaseAuthGateway(
        HttpClient(
            MockEngine { request ->
                calls += request.url.toString() to request.body.toByteArray().decodeToString()
                respond(body, status)
            },
        ),
        "key",
    )

    private fun error(code: String) =
        gateway(HttpStatusCode.BadRequest, """{"error":{"code":400,"message":"$code","errors":[]}}""")

    @Test
    fun signsInAndKeepsSession() = runTest {
        val vault = MemoryVault()
        val model = SignInModel(gateway(HttpStatusCode.OK, reply), vault)
        model.email("  a@b.ht ")
        model.password("secret")
        model.submit()
        assertEquals("u1", model.state.value.session?.userId)
        assertEquals("re", vault.kept?.refreshToken)
        assertEquals("", model.state.value.password)
        assertTrue(calls.single().first.endsWith("accounts:signInWithPassword"))
        assertTrue("\"email\":\"a@b.ht\"" in calls.single().second)
        assertTrue("\"returnSecureToken\":true" in calls.single().second)
    }

    @Test
    fun onlyNetworkFailuresReadAsOffline() = runTest {
        val cut = FirebaseAuthGateway(HttpClient(MockEngine { throw IOException("cut") }), "key")
        assertEquals(AuthProblem.Offline, assertIs<AuthResult.Failure>(cut.signIn("a@b.ht", "x")).problem)
        assertEquals(AuthProblem.Offline, cut.sendPasswordReset("a@b.ht"))
        val odd = gateway(HttpStatusCode.OK, """{"mfaPendingCredential":"m"}""")
        assertEquals(AuthProblem.Unknown, assertIs<AuthResult.Failure>(odd.signIn("a@b.ht", "x")).problem)
    }

    @Test
    fun mapsFirebaseErrors() = runTest {
        val expected = mapOf(
            "INVALID_LOGIN_CREDENTIALS" to AuthProblem.WrongCredentials,
            "TOO_MANY_ATTEMPTS_TRY_LATER : Access disabled" to AuthProblem.TooManyTries,
            "USER_DISABLED" to AuthProblem.Disabled,
            "SOMETHING_NEW" to AuthProblem.Unknown,
        )
        expected.forEach { (code, problem) ->
            val result = assertIs<AuthResult.Failure>(error(code).signIn("a@b.ht", "x"))
            assertEquals(problem, result.problem)
        }
    }

    @Test
    fun checksFieldsBeforeCalling() = runTest {
        val model = SignInModel(gateway(HttpStatusCode.OK, reply), MemoryVault())
        model.email("nadege")
        model.submit()
        assertEquals(SignInNotice.NeedEmail, model.state.value.notice)
        model.email("nadege@b.ht")
        assertNull(model.state.value.notice)
        model.submit()
        assertEquals(SignInNotice.NeedPassword, model.state.value.notice)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun resetNeverRevealsWhetherAccountExists() = runTest {
        val model = SignInModel(error("EMAIL_NOT_FOUND"), MemoryVault())
        model.email("a@b.ht")
        model.resetPassword()
        assertEquals(SignInNotice.ResetSent, model.state.value.notice)
    }

    @Test
    fun signOutForgetsSession() = runTest {
        val vault = MemoryVault(Session("u1", "a@b.ht", "id", "re"))
        val model = SignInModel(error("X"), vault)
        assertEquals("u1", model.state.value.session?.userId)
        model.signOut()
        assertNull(vault.kept)
        assertNull(model.state.value.session)
    }
}
