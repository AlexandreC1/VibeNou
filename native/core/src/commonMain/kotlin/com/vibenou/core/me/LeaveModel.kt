package com.vibenou.core.me

import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.CODE_LIMIT
import com.vibenou.core.auth.ProofNotice
import com.vibenou.core.auth.SecondStep
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.auth.needsCode
import com.vibenou.core.auth.problem
import com.vibenou.core.auth.stepOn
import com.vibenou.core.auth.toProof
import com.vibenou.core.firebase.Firestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

fun interface AccountEraser {
    suspend fun erase(session: Session): Kept<Unit>
}

class ServerEraser(private val firestore: Firestore) : AccountEraser {
    override suspend fun erase(session: Session): Kept<Unit> = firestore.with(session) { call("leave") }
}

data class LeaveState(
    val password: String = "",
    val code: String = "",
    val withCode: Boolean = false,
    val busy: Boolean = false,
    val notice: ProofNotice? = null,
    val gone: Boolean = false,
)

class LeaveModel(
    private val auth: AuthGateway,
    private val second: () -> SecondStep,
    private val eraser: AccountEraser,
    private val vault: SessionVault,
) {
    private val mutable = MutableStateFlow<LeaveState?>(null)
    private var lastTry: String? = null
    val state: StateFlow<LeaveState?> = mutable.asStateFlow()

    fun open() {
        lastTry = null
        mutable.value = LeaveState(withCode = vault.read()?.stepOn == true)
    }

    fun close() {
        if (mutable.value?.busy != true) mutable.value = null
    }

    fun password(value: String) = mutable.update { it?.copy(password = value, notice = null) }

    fun code(value: String) = mutable.update { it?.copy(code = value.take(CODE_LIMIT), notice = null) }

    suspend fun erase() {
        val now = mutable.value ?: return
        if (now.busy || now.gone) return
        mutable.update { it?.copy(busy = true, notice = null) }
        val notice = attempt(now)
        mutable.update { it?.copy(busy = false, notice = notice, gone = notice == null) }
    }

    private suspend fun attempt(now: LeaveState): ProofNotice? {
        val email = vault.read()?.email ?: return ProofNotice.Failed
        if (now.password.isEmpty()) return ProofNotice.WrongPassword
        var session = when (val result = auth.signIn(email, now.password)) {
            is AuthResult.Success -> result.session
            is AuthResult.Failure -> {
                val problem = result.problem.toProof()
                return if (problem == ProofNotice.WrongPassword && lastTry == now.password) null else problem
            }
        }
        if (session.needsCode) {
            mutable.update { it?.copy(withCode = true) }
            when (val kept = second().pass(session, now.code)) {
                is Kept.No -> return kept.problem()
                is Kept.Yes -> kept.value.problem()?.let { return it }
            }
            session = when (val result = auth.renew(session)) {
                is AuthResult.Success -> result.session
                is AuthResult.Failure -> return result.problem.toProof()
            }
        }
        vault.write(session)
        lastTry = now.password
        return when (val kept = eraser.erase(session)) {
            is Kept.Yes -> null
            is Kept.No -> if (kept.offline) ProofNotice.Unsure else ProofNotice.Failed
        }
    }
}
