package com.vibenou.core.me

import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.CODE_LIMIT
import com.vibenou.core.auth.ProofNotice
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.auth.problem
import com.vibenou.core.auth.stepOn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

fun interface AccountEraser {
    suspend fun erase(session: Session): Kept<Unit>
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
    private val eraser: AccountEraser,
    private val vault: SessionVault,
) {
    private val mutable = MutableStateFlow<LeaveState?>(null)
    private var unsure = false
    val state: StateFlow<LeaveState?> = mutable.asStateFlow()

    fun open() {
        unsure = false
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
        val session = vault.read() ?: return ProofNotice.Failed
        if (now.password.isEmpty()) return ProofNotice.WrongPassword
        val problem = auth.prove(session, now.password, now.code.takeIf { now.withCode })
        if (problem != null) return if (problem == ProofNotice.SignedOut && unsure) null else problem
        return when (val kept = eraser.erase(session)) {
            is Kept.Yes -> null
            is Kept.No -> if (kept.offline) ProofNotice.Unsure.also { unsure = true } else ProofNotice.Failed
        }
    }
}
