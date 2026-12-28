package com.vibenou.core

import com.vibenou.core.auth.AuthProblem
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.ResetNotice
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.auth.SignInModel
import com.vibenou.core.auth.SignInNotice
import com.vibenou.core.auth.Step
import com.vibenou.core.chat.Pending
import com.vibenou.core.chat.newId
import com.vibenou.core.me.Gender
import com.vibenou.core.me.Kept
import com.vibenou.core.me.MyPhoto
import com.vibenou.core.me.MyProfile
import com.vibenou.core.me.Seeking
import com.vibenou.core.people.Interest
import com.vibenou.core.people.Picture
import com.vibenou.core.people.PromptId
import com.vibenou.core.server.Server
import com.vibenou.core.server.ServerAuth
import com.vibenou.core.server.ServerChatStore
import com.vibenou.core.server.ServerPeople
import com.vibenou.core.server.ServerProfileStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

private class MemoryVault(var kept: Session? = null) : SessionVault {
    override fun read() = kept
    override fun write(session: Session) {
        kept = session
    }
    override fun clear() {
        kept = null
    }
}

private class Call(val line: String, val word: String?, val body: String)

class SignInTest {
    private val calls = mutableListOf<Call>()
    private val vault = MemoryVault()
    private var dropped = 0
    private val nadia = Session("u1", "a@b.ht", "word")
    private val entered = """{"id":"u1","email":"a@b.ht","token":"word","step":false}"""

    private fun server(answer: (String) -> Pair<Int, String>) = Server(
        HttpClient(
            MockEngine { request ->
                val line = request.method.value + " " + request.url.toString().substringAfter("//").substringAfter("/")
                calls += Call(line, request.headers["Authorization"], request.body.toByteArray().decodeToString())
                val (status, body) = answer(line)
                respond(body, HttpStatusCode.fromValue(status))
            },
        ),
        "http://server", vault,
    ) { dropped++ }

    private fun model(answer: (String) -> Pair<Int, String>) = SignInModel(ServerAuth(server(answer)) { "ht" }, vault, { "ht" })

    @Test
    fun signsInAndKeepsTheSession() = runTest {
        val model = model { 200 to entered }
        model.email("  a@b.ht ")
        model.password("secret")
        model.submit()
        assertEquals(nadia, vault.kept)
        assertEquals("", model.state.value.password)
        assertEquals("POST v1/auth/sign-in", calls.single().line)
        assertEquals("""{"email":"a@b.ht","password":"secret"}""", calls.single().body)
        assertNull(calls.single().word)
    }

    @Test
    fun asksForACodeWhenTheAccountHasTwoSteps() = runTest {
        val model = model { 200 to entered.replace("false", "true") }
        model.email("a@b.ht")
        model.password("secret")
        model.submit()
        assertNull(vault.kept)
        assertEquals(Step.Asked, model.state.value.halfway?.step)
    }

    @Test
    fun namesEachProblem() = runTest {
        val expected = mapOf(
            401 to "wrong" to AuthProblem.WrongCredentials, 429 to "slow" to AuthProblem.TooManyTries,
            409 to "taken" to AuthProblem.EmailTaken, 403 to "held" to AuthProblem.Suspended, 500 to "broken" to AuthProblem.Unknown,
        )
        expected.forEach { (answer, problem) ->
            val auth = ServerAuth(server { answer.first to """{"reason":"${answer.second}"}""" }) { "ht" }
            assertEquals(problem, assertIs<AuthResult.Failure>(auth.signIn("a@b.ht", "x")).problem)
        }
        val cut = ServerAuth(Server(HttpClient(MockEngine { throw IOException("cut") }), "http://server", vault)) { "ht" }
        assertEquals(AuthProblem.Offline, assertIs<AuthResult.Failure>(cut.signIn("a@b.ht", "x")).problem)
        assertEquals(AuthProblem.Unknown, assertIs<AuthResult.Failure>(ServerAuth(server { 200 to "<html>" }) { "ht" }.signIn("a", "x")).problem)
    }

    @Test
    fun checksFieldsBeforeCalling() = runTest {
        val model = model { 200 to entered }
        model.email("nadege")
        model.submit()
        assertEquals(SignInNotice.NeedEmail, model.state.value.notice)
        model.email("nadege@b.ht")
        model.submit()
        assertEquals(SignInNotice.NeedPassword, model.state.value.notice)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun aForgottenPasswordTakesTheMailedCode() = runTest {
        var right = false
        val model = model { line -> if ("reset" in line && !right) 400 to """{"reason":"code"}""" else 200 to "{}" }
        model.email("a@b.ht")
        model.forgot()
        assertEquals("a@b.ht", model.state.value.reset?.email)
        model.changePassword()
        assertEquals(ResetNotice.NeedCode, model.state.value.reset?.notice)
        model.resetCode("12 34 56 78")
        model.changePassword()
        assertEquals(ResetNotice.NeedPassword, model.state.value.reset?.notice)
        model.resetPassword("lakay2026")
        model.changePassword()
        assertEquals(ResetNotice.WrongCode, model.state.value.reset?.notice)
        right = true
        model.changePassword()
        assertNull(model.state.value.reset)
        assertEquals(SignInNotice.PasswordChanged, model.state.value.notice)
        assertEquals("""{"email":"a@b.ht","code":"123456","password":"lakay2026"}""", calls.last().body)
    }

    @Test
    fun aSessionTheServerForgotIsReportedOnce() = runTest {
        vault.kept = nadia
        val store = ServerChatStore(server { 401 to """{"reason":"out"}""" })
        assertIs<Kept.No>(store.rooms())
        assertEquals(1, dropped)
        assertEquals("Bearer word", calls.single().word)
    }

    @Test
    fun aRefusedMessageIsNotCalledOffline() = runTest {
        vault.kept = nadia
        val message = Pending(newId(), "u2", "Bonjou", PromptId.MySunday, 0)
        assertEquals(true, assertIs<Kept.No>(ServerChatStore(server { 403 to """{"reason":"closed"}""" }).send(message, null)).refused)
        val slow = assertIs<Kept.No>(ServerChatStore(server { 429 to """{"reason":"slow"}""" }).send(message, null))
        assertEquals(false to false, slow.refused to slow.offline)
        assertEquals("""{"id":"${message.id}","text":"Bonjou","about":"MySunday"}""", calls.last().body)
        assertTrue(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}").matches(message.id))
    }

    @Test
    fun photosFollowWhatTheServerAllows() = runTest {
        vault.kept = nadia
        fun card(photo: String) = """{"id":"u2","name":"Ralph","age":31,"livesIn":"Miyami","moments":[{"prompt":"MySunday","answer":"Plaj"}],"interests":["Konpa","Gone"],"photo":$photo}"""
        var photo = """{"state":"hidden"}"""
        val people = ServerPeople(server { line -> if (line.startsWith("GET photos")) 200 to "bytes" else 200 to card(photo) })
        val ralph = assertIs<Kept.Yes<*>>(people.person("u2")).value
        assertEquals(31, (ralph as com.vibenou.core.people.Person).age)
        assertEquals(setOf(Interest.Konpa), ralph.interests)
        assertEquals(Kept.Yes(Picture.Hidden), people.picture("u2", small = false))
        photo = """{"state":"open","card":"http://bucket/photos/card?x=1","small":"http://bucket/photos/small?x=1"}"""
        assertEquals("bytes", (assertIs<Kept.Yes<Picture>>(people.picture("u2", small = true)).value as Picture.Here).bytes.decodeToString())
        assertEquals("GET photos/small?x=1", calls.last().line)
        assertNull(calls.last().word)
    }

    @Test
    fun savesTheProfileThenBothPhotoSizes() = runTest {
        vault.kept = nadia
        val store = ServerProfileStore(server { 200 to "{}" }) { "ht" }
        val profile = MyProfile("Nadège", "1997-03-12", "Jakmèl", "Miyami", Gender.Woman, Seeking.Everyone, setOf(Interest.Sea))
        assertIs<Kept.Yes<Unit>>(store.save("u1", "a@b.ht", profile, MyPhoto("card".encodeToByteArray(), "small".encodeToByteArray()), isNew = true))
        assertEquals(listOf("PUT v1/me/profile", "PUT v1/me/photo?small=5"), calls.map { it.line })
        assertTrue("\"born\":\"1997-03-12\"" in calls.first().body && "seeking" !in calls.first().body)
        assertEquals("smallcard", calls.last().body)
    }

    @Test
    fun signOutForgetsTheSession() = runTest {
        vault.kept = nadia
        val model = model { 200 to "{}" }
        assertEquals("u1", model.state.value.session?.userId)
        model.signOut()
        assertNull(vault.kept)
        assertNull(model.state.value.session)
    }
}
