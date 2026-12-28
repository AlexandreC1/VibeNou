package com.vibenou.core

import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.AuthProblem
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.ProofNotice
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.me.DraftKeeper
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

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

private class Door(var taken: Boolean = false) : AuthGateway {
    val session = Session("u1", "a@b.ht", "word")
    var mails = 0
    override suspend fun signIn(email: String, password: String) = AuthResult.Success(session)
    override suspend fun signUp(email: String, password: String) =
        if (taken) AuthResult.Failure(AuthProblem.EmailTaken) else AuthResult.Success(session)
    override suspend fun signOut(session: Session) = Unit
    override suspend fun forgot(email: String, language: String): AuthProblem? = null
    override suspend fun reset(email: String, code: String, password: String): AuthProblem? = null
    override suspend fun sendConfirmation(session: Session, language: String): AuthProblem? {
        mails++
        return null
    }
    override suspend fun confirm(session: Session, code: String) = if (code == "123456") null else AuthProblem.WrongCode
    override suspend fun confirmed(session: Session) = false
    override suspend fun prove(session: Session, password: String, code: String?): ProofNotice? = null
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

    private fun model(confirms: Boolean = true) = JoinModel(door, shelf, vault, drafts, confirms, { "ht" }) { "2026-12-28" }.apply { start() }

    private suspend fun JoinModel.account() {
        email("a@b.ht")
        password("lakay2026")
        next()
    }

    private suspend fun JoinModel.about() {
        name(" Nadège ")
        birth("12 / 03 / 1997")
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
        assertEquals("1997-03-12", shelf.saved?.born)
        assertEquals(29, join.state.value.age)
        assertEquals(JoinStep.Confirm, join.state.value.step)
        assertEquals(1, door.mails)
        join.next()
        assertEquals(JoinNotice.NeedCode, join.state.value.notice)
        join.code("654321")
        join.next()
        assertEquals(JoinNotice.WrongCode, join.state.value.notice)
        join.code("123 456 7")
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
        join.livesIn("Miyami")
        listOf("1203", "31021990", "12131990", "29021999", "01011899", "01013000").forEach {
            join.birth(it)
            join.next()
            assertEquals(JoinNotice.NeedBirth, join.state.value.notice, it)
        }
        join.birth("29122008")
        join.next()
        assertEquals(JoinNotice.TooYoung, join.state.value.notice)
        join.birth("28122008")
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
        val later = JoinModel(door, shelf, vault, drafts, false, { "ht" }) { "2026-12-28" }
        later.start(vault.kept)
        assertEquals(JoinStep.About, later.state.value.step)
        assertEquals("12031997", later.state.value.birthText)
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
        val known = MyProfile("Nadège", "1997-03-12", "Jakmèl", "Miyami", Gender.Woman, Seeking.Men, setOf(Interest.Sea))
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
}
