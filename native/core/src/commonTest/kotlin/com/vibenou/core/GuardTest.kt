package com.vibenou.core

import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.AuthProblem
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.ProofNotice
import com.vibenou.core.auth.SecondStep
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.auth.SignInModel
import com.vibenou.core.auth.Step
import com.vibenou.core.auth.StepAnswer
import com.vibenou.core.auth.StepKey
import com.vibenou.core.auth.StepModel
import com.vibenou.core.auth.StepPage
import com.vibenou.core.auth.needsCode
import com.vibenou.core.auth.stepOn
import com.vibenou.core.me.Kept
import com.vibenou.core.me.LeaveModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

private class GuardServer : AuthGateway, SessionVault {
    var on = false
    var gone = false
    var kept: Session? = null
    var erasing: () -> Kept<Unit> = { gone = true; Kept.Yes(Unit) }

    val steps = object : SecondStep {
        override suspend fun start(session: Session): Kept<StepKey> = Kept.Yes(StepKey("ABCD", "otpauth://totp/x"))
        override suspend fun confirm(session: Session, code: String): Kept<StepAnswer> {
            if (code != "123456") return Kept.Yes(StepAnswer())
            on = true
            return Kept.Yes(StepAnswer(done = true, codes = listOf("aaaaa-bbbbb")))
        }

        override suspend fun pass(session: Session, code: String): Kept<StepAnswer> = when (code) {
            "123456" -> Kept.Yes(StepAnswer(done = true))
            "wait" -> Kept.Yes(StepAnswer(wait = 15))
            else -> Kept.Yes(StepAnswer(left = 4))
        }

        override suspend fun stop(session: Session, code: String): Kept<StepAnswer> {
            if (code != "123456") return Kept.Yes(StepAnswer(left = 4))
            on = false
            return Kept.Yes(StepAnswer(done = true))
        }
    }

    override suspend fun signIn(email: String, password: String): AuthResult =
        if (gone || password != "lakay2026") AuthResult.Failure(AuthProblem.WrongCredentials)
        else AuthResult.Success(Session("nadia", email, "word", if (on) Step.Asked else Step.Off))

    override suspend fun signUp(email: String, password: String) = signIn(email, password)
    override suspend fun signOut(session: Session) = Unit
    override suspend fun forgot(email: String, language: String): AuthProblem? = null
    override suspend fun reset(email: String, code: String, password: String): AuthProblem? = null
    override suspend fun sendConfirmation(session: Session, language: String): AuthProblem? = null
    override suspend fun confirm(session: Session, code: String): AuthProblem? = null
    override suspend fun confirmed(session: Session) = true
    override suspend fun prove(session: Session, password: String, code: String?): ProofNotice? = when {
        gone -> ProofNotice.SignedOut
        password != "lakay2026" -> ProofNotice.WrongPassword
        on && code != "123456" -> ProofNotice.WrongCode(4)
        else -> null
    }

    override fun read() = kept
    override fun write(session: Session) {
        kept = session
    }

    override fun clear() {
        kept = null
    }
}

class GuardTest {
    private val server = GuardServer()
    private val signIn = SignInModel(server, server, { "ht" }) { server.steps }
    private val step = StepModel(server, { server.steps }, server)
    private val leave = LeaveModel(server, { server.erasing() }, server)

    private suspend fun enter() {
        signIn.email("nadia@example.com")
        signIn.password("lakay2026")
        signIn.submit()
    }

    private suspend fun turnOn() {
        step.open()
        step.password("lakay2026")
        step.next()
        step.code("123456")
        step.next()
        step.next()
    }

    @Test
    fun turningItOnTakesThePasswordAndAWorkingCode() = runTest {
        enter()
        step.open()
        step.password("wrong")
        step.next()
        assertEquals(ProofNotice.WrongPassword, step.state.value.notice)
        step.password("lakay2026")
        step.next()
        assertEquals(StepPage.Key, step.state.value.page)
        step.code("000000")
        step.next()
        assertEquals(ProofNotice.WrongCode(null), step.state.value.notice)
        assertFalse(step.state.value.on)
        step.code("123456")
        step.next()
        assertEquals(listOf("aaaaa-bbbbb"), step.state.value.codes)
        step.next()
        assertNull(step.state.value.page)
        assertTrue(step.state.value.on)
        assertFalse(server.kept!!.needsCode)
    }

    @Test
    fun aPasswordAloneDoesNotSignIn() = runTest {
        enter()
        turnOn()
        signIn.signOut()
        enter()
        assertNull(signIn.state.value.session)
        assertNotNull(signIn.state.value.halfway)
        assertNull(server.kept)
        signIn.code("000000")
        signIn.prove()
        assertEquals(ProofNotice.WrongCode(4), signIn.state.value.codeNotice)
        signIn.code("wait")
        signIn.prove()
        assertEquals(ProofNotice.Wait(15), signIn.state.value.codeNotice)
        signIn.code("123456")
        signIn.prove()
        assertNotNull(signIn.state.value.session)
        assertFalse(server.kept!!.needsCode)
        assertNull(signIn.state.value.halfway)
    }

    @Test
    fun aSessionFromBeforeAsksForACode() = runTest {
        server.kept = Session("nadia", "nadia@example.com", "word", Step.Asked)
        val again = SignInModel(server, server, { "ht" }) { server.steps }
        assertNull(again.state.value.session)
        assertNotNull(again.state.value.halfway)
    }

    @Test
    fun turningItOffTakesACode() = runTest {
        enter()
        turnOn()
        step.open()
        assertEquals(StepPage.TurnOff, step.state.value.page)
        step.code("000000")
        step.next()
        assertTrue(step.state.value.on)
        step.code("123456")
        step.next()
        assertFalse(step.state.value.on)
        assertFalse(server.kept!!.stepOn)
    }

    @Test
    fun deletingTakesThePasswordAndTheCode() = runTest {
        enter()
        turnOn()
        leave.open()
        assertTrue(leave.state.value!!.withCode)
        leave.password("wrong")
        leave.erase()
        assertEquals(ProofNotice.WrongPassword, leave.state.value!!.notice)
        leave.password("lakay2026")
        leave.code("000000")
        leave.erase()
        assertEquals(ProofNotice.WrongCode(4), leave.state.value!!.notice)
        assertFalse(server.gone)
        leave.code("123456")
        leave.erase()
        assertTrue(leave.state.value!!.gone)
        assertTrue(server.gone)
    }

    @Test
    fun aLostAnswerWhileDeletingIsNotCalledASuccessOrAFailure() = runTest {
        enter()
        server.erasing = { server.gone = true; Kept.No(offline = true) }
        leave.open()
        leave.password("lakay2026")
        leave.erase()
        assertEquals(ProofNotice.Unsure, leave.state.value!!.notice)
        assertFalse(leave.state.value!!.gone)
        leave.erase()
        assertTrue(leave.state.value!!.gone)
    }
}
