package com.vibenou.core.auth

import com.vibenou.core.me.Kept
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class StepPage { Explain, Key, Codes, TurnOff }

data class StepState(
    val on: Boolean = false,
    val page: StepPage? = null,
    val password: String = "",
    val code: String = "",
    val key: StepKey? = null,
    val codes: List<String> = emptyList(),
    val busy: Boolean = false,
    val notice: ProofNotice? = null,
)

const val CODE_LIMIT = 12

class StepModel(private val auth: AuthGateway, private val second: () -> SecondStep, private val vault: SessionVault) {
    private val mutable = MutableStateFlow(StepState())
    val state: StateFlow<StepState> = mutable.asStateFlow()

    fun look() = mutable.update { it.copy(on = vault.read()?.stepOn == true) }

    fun open() {
        look()
        mutable.update { StepState(on = it.on, page = if (it.on) StepPage.TurnOff else StepPage.Explain) }
    }

    fun close() = mutable.update { StepState(on = it.on) }

    fun password(value: String) = mutable.update { it.copy(password = value, notice = null) }

    fun code(value: String) = mutable.update { it.copy(code = value.take(CODE_LIMIT), notice = null) }

    suspend fun next() {
        val now = mutable.value
        if (now.busy || now.page == null) return
        mutable.update { it.copy(busy = true, notice = null) }
        when (now.page) {
            StepPage.Explain -> begin(now.password)
            StepPage.Key -> confirm(now.code)
            StepPage.TurnOff -> stop(now.code)
            StepPage.Codes -> close()
        }
        mutable.update { it.copy(busy = false) }
    }

    private suspend fun begin(password: String) {
        val email = vault.read()?.email ?: return
        if (password.isEmpty()) return tell(ProofNotice.WrongPassword)
        val fresh = when (val result = auth.signIn(email, password)) {
            is AuthResult.Success -> result.session
            is AuthResult.Failure -> return tell(result.problem.toProof())
        }
        vault.write(fresh)
        when (val kept = second().start(fresh)) {
            is Kept.Yes -> mutable.update { it.copy(page = StepPage.Key, key = kept.value, password = "", code = "") }
            is Kept.No -> tell(kept.problem())
        }
    }

    private suspend fun confirm(code: String) {
        val session = vault.read() ?: return
        when (val kept = second().confirm(session, code)) {
            is Kept.Yes -> {
                val problem = kept.value.problem()
                if (problem != null) return tell(problem)
                mutable.update { it.copy(page = StepPage.Codes, codes = kept.value.codes, on = true, key = null, code = "") }
                renew(session)
            }
            is Kept.No -> tell(kept.problem())
        }
    }

    private suspend fun stop(code: String) {
        val session = vault.read() ?: return
        when (val kept = second().stop(session, code)) {
            is Kept.Yes -> {
                val problem = kept.value.problem()
                if (problem != null) return tell(problem)
                renew(session)
                mutable.value = StepState()
            }
            is Kept.No -> tell(kept.problem())
        }
    }

    private suspend fun renew(session: Session) {
        (auth.renew(session) as? AuthResult.Success)?.let { vault.write(it.session) }
    }

    private fun tell(notice: ProofNotice) = mutable.update { it.copy(notice = notice) }
}
