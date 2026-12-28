package com.vibenou.core

import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.AuthProblem
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.firebase.Firestore
import com.vibenou.core.me.DraftKeeper
import com.vibenou.core.me.FirestoreProfileStore
import com.vibenou.core.me.Gender
import com.vibenou.core.me.JoinModel
import com.vibenou.core.me.JoinNotice
import com.vibenou.core.me.JoinStep
import com.vibenou.core.me.Kept
import com.vibenou.core.me.MyPhoto
import com.vibenou.core.me.MyProfile
import com.vibenou.core.me.ProfileStore
import com.vibenou.core.me.Seeking
import com.vibenou.core.people.Interest
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.PromptId
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class Vault(var kept: Session? = null) : SessionVault {
    override fun read() = kept
    override fun write(session: Session) {
        kept = session
    }
    override fun clear() {
        kept = null
    }
}

private class Drafts(var kept: MyProfile? = null) : DraftKeeper {
    override fun read() = kept
    override fun write(profile: MyProfile?) {
        kept = profile
    }
}

private class Door(var taken: Boolean = false, var isConfirmed: Boolean = false) : AuthGateway {
    val session = Session("u1", "a@b.ht", "id", "re")
    var mails = 0
    override suspend fun signIn(email: String, password: String) = AuthResult.Success(session)
    override suspend fun sendPasswordReset(email: String): AuthProblem? = null
    override suspend fun signUp(email: String, password: String) =
        if (taken) AuthResult.Failure(AuthProblem.EmailTaken) else AuthResult.Success(session)
    override suspend fun sendConfirmation(session: Session, language: String): AuthProblem? {
        mails++
        return null
    }
    override suspend fun confirmed(session: Session) = isConfirmed
    override suspend fun renew(session: Session) = AuthResult.Success(session.copy(idToken = "fresh"))
}

private class Shelf(var online: Boolean = true) : ProfileStore {
    var saved: MyProfile? = null
    var photo: MyPhoto? = null
    var wasNew: Boolean? = null
    override suspend fun load(userId: String) = Kept.Yes(saved)
    override suspend fun photo(userId: String) = Kept.Yes(photo?.card)
    override suspend fun save(userId: String, email: String, profile: MyProfile, photo: MyPhoto?, isNew: Boolean): Kept<Unit> {
        if (!online) return Kept.No(offline = true)
        saved = profile
        this.photo = photo
        wasNew = isNew
        return Kept.Yes(Unit)
    }
}

class JoinTest {
    private val door = Door()
    private val shelf = Shelf()
    private val vault = Vault()
    private val drafts = Drafts()

    private fun model(confirms: Boolean = true) = JoinModel(door, shelf, vault, drafts, confirms) { "ht" }.apply { start() }

    private suspend fun JoinModel.account() {
        email("a@b.ht")
        password("lakay2026")
        next()
    }

    private suspend fun JoinModel.about() {
        name(" Nadège ")
        age("29")
        from("Jakmèl")
        livesIn("Miyami")
        next()
    }

    private suspend fun JoinModel.seeking() {
        gender(Gender.Woman)
        seeking(Seeking.Everyone)
        next()
    }

    @Test
    fun joinsFromStartToConfirmedEmail() = runTest {
        val join = model()
        join.account()
        assertEquals(JoinStep.About, join.state.value.step)
        assertEquals("", join.state.value.password)
        assertEquals("u1", vault.kept?.userId)
        join.about()
        join.seeking()
        join.interest(Interest.Konpa)
        join.next()
        join.prompt(PromptId.MySunday)
        join.answer("Soup joumou, apre sa plaj.")
        join.next()
        join.next()
        assertEquals("Nadège", shelf.saved?.name)
        assertEquals(PhotoChoice.Hidden, shelf.saved?.photoChoice)
        assertEquals(true, shelf.wasNew)
        assertEquals(JoinStep.Confirm, join.state.value.step)
        assertEquals(1, door.mails)
        join.next()
        assertEquals(JoinNotice.NotConfirmed, join.state.value.notice)
        door.isConfirmed = true
        join.next()
        assertTrue(join.state.value.done)
    }

    @Test
    fun refusesMissingAnswersAndMinors() = runTest {
        val join = model()
        join.next()
        assertEquals(JoinNotice.NeedEmail, join.state.value.notice)
        join.email("a@b.ht")
        join.password("short")
        join.next()
        assertEquals(JoinNotice.NeedPassword, join.state.value.notice)
        join.account()
        join.next()
        assertEquals(JoinNotice.NeedName, join.state.value.notice)
        join.name("Nadège")
        join.age("17")
        join.livesIn("Miyami")
        join.next()
        assertEquals(JoinNotice.TooYoung, join.state.value.notice)
        join.age("18")
        join.next()
        assertEquals(JoinStep.Seeking, join.state.value.step)
        join.next()
        assertEquals(JoinNotice.NeedChoice, join.state.value.notice)
    }

    @Test
    fun saysWhenAnEmailHasAnAccount() = runTest {
        door.taken = true
        val join = model()
        join.account()
        assertEquals(JoinNotice.EmailTaken, join.state.value.notice)
        assertEquals(JoinStep.Account, join.state.value.step)
        assertNull(vault.kept)
    }

    @Test
    fun losesNothingWithoutConnection() = runTest {
        shelf.online = false
        val join = model(confirms = false)
        join.account()
        join.about()
        join.seeking()
        repeat(3) { join.next() }
        assertEquals(JoinNotice.Offline, join.state.value.notice)
        assertEquals("Jakmèl", join.state.value.draft.from)
        assertEquals("Jakmèl", drafts.kept?.from)
        val later = JoinModel(door, shelf, vault, drafts, false) { "ht" }
        later.start(vault.kept)
        assertEquals(JoinStep.About, later.state.value.step)
        assertEquals("29", later.state.value.ageText)
        shelf.online = true
        join.next()
        assertTrue(join.state.value.done)
        assertNull(drafts.kept)
        assertEquals(0, door.mails)
    }

    @Test
    fun goesBackButNeverIntoAMadeAccount() = runTest {
        val join = model()
        assertFalse(join.back())
        join.account()
        assertFalse(join.back())
        join.about()
        assertTrue(join.back())
        assertEquals(JoinStep.About, join.state.value.step)
    }

    @Test
    fun editsOnePartAndKeepsTheRest() = runTest {
        val known = MyProfile("Nadège", 29, "Jakmèl", "Miyami", Gender.Woman, Seeking.Men, setOf(Interest.Sea))
        vault.kept = door.session
        val join = model()
        join.edit(JoinStep.Interests, door.session, known, null)
        join.interest(Interest.Konpa)
        join.next()
        assertTrue(join.state.value.done)
        assertEquals(setOf(Interest.Sea, Interest.Konpa), shelf.saved?.interests)
        assertEquals("Jakmèl", shelf.saved?.from)
        assertEquals(false, shelf.wasNew)
    }

    @Test
    fun keepsPrivateAnswersOutOfTheProfileOthersRead() = runTest {
        var sent = ""
        val http = HttpClient(
            MockEngine { request ->
                sent = request.body.toByteArray().decodeToString()
                assertEquals("Bearer fresh", request.headers["Authorization"])
                respond("{}", if (request.method == HttpMethod.Get) HttpStatusCode.NotFound else HttpStatusCode.OK)
            },
        )
        vault.kept = door.session
        val store = FirestoreProfileStore(Firestore(http, door, vault, "p")) { "ht" }
        val profile = MyProfile("Nadège", 29, "Jakmèl", "Miyami", Gender.Woman, Seeking.Men, setOf(Interest.Sea))
        assertIs<Kept.Yes<Unit>>(store.save("u1", "a@b.ht", profile, null, isNew = true))
        val public = sent.substringAfter("documents/profiles/u1")
        assertTrue("Jakmèl" in public)
        listOf("a@b.ht", "gender", "preferredGender", "female").forEach { assertFalse(it in public) }
        assertTrue("a@b.ht" in sent)
    }
}
