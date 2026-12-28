package com.vibenou.core.auth

import com.vibenou.core.me.Kept
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class SignInNotice { NeedEmail, NeedPassword, WrongCredentials, TooManyTries, Disabled, Offline, Unknown, ResetSent, Erased }

data class SignInState(
    val email: String = "",
    val password: String = "",
    val busy: Boolean = false,
    val notice: SignInNotice? = null,
    val session: Session? = null,
    val halfway: Session? = null,
    val code: String = "",
    val codeNotice: ProofNotice? = null,
)

class SignInModel(
    private val gateway: AuthGateway,
    private val vault: SessionVault,
    private val second: () -> SecondStep? = { null },
) {
    private val mutable = MutableStateFlow(vault.read().let { SignInState(session = it).checked() })
    val state: StateFlow<SignInState> = mutable.asStateFlow()

    fun email(value: String) = mutable.update { it.copy(email = value, notice = null) }

    fun password(value: String) = mutable.update { it.copy(password = value, notice = null) }

    suspend fun submit() {
        val now = mutable.value
        if (now.busy) return
        val email = now.email.trim()
        val missing = when {
            !looksLikeEmail(email) -> SignInNotice.NeedEmail
            now.password.isEmpty() -> SignInNotice.NeedPassword
            else -> null
        }
        if (missing != null) {
            mutable.update { it.copy(notice = missing) }
            return
        }
        mutable.update { it.copy(busy = true, notice = null) }
        when (val result = gateway.signIn(email, now.password)) {
            is AuthResult.Success -> {
                if (!result.session.needsCode) vault.write(result.session)
                mutable.update { it.copy(busy = false, password = "", session = result.session).checked() }
            }
            is AuthResult.Failure -> mutable.update { it.copy(busy = false, notice = result.problem.toNotice()) }
        }
    }

    private fun SignInState.checked(): SignInState =
        if (session?.needsCode == true) copy(session = null, halfway = session, code = "", codeNotice = null) else this

    fun check() = mutable.update { it.copy(session = vault.read()).checked() }

    fun code(value: String) = mutable.update { it.copy(code = value.take(CODE_LIMIT), codeNotice = null) }

    suspend fun prove() {
        val now = mutable.value
        val session = now.halfway ?: return
        if (now.busy) return
        mutable.update { it.copy(busy = true, codeNotice = null) }
        val problem = when (val kept = second()?.pass(session, now.code)) {
            null -> ProofNotice.Failed
            is Kept.No -> kept.problem()
            is Kept.Yes -> kept.value.problem()
        }
        val renewed = if (problem == null) gateway.renew(session) else null
        if (renewed is AuthResult.Success && !renewed.session.needsCode) {
            vault.write(renewed.session)
            mutable.value = SignInState(session = renewed.session)
            return
        }
        val notice = problem ?: (renewed as? AuthResult.Failure)?.problem?.toProof() ?: ProofNotice.Failed
        mutable.update { it.copy(busy = false, codeNotice = notice) }
    }

    fun erased() {
        vault.clear()
        mutable.value = SignInState(notice = SignInNotice.Erased)
    }

    suspend fun resetPassword() {
        val now = mutable.value
        if (now.busy) return
        val email = now.email.trim()
        if (!looksLikeEmail(email)) {
            mutable.update { it.copy(notice = SignInNotice.NeedEmail) }
            return
        }
        mutable.update { it.copy(busy = true, notice = null) }
        val problem = gateway.sendPasswordReset(email)
        val hidden = problem == null || problem == AuthProblem.WrongCredentials
        mutable.update {
            it.copy(busy = false, notice = if (hidden) SignInNotice.ResetSent else problem!!.toNotice())
        }
    }

    fun joined(session: Session) {
        vault.write(session)
        mutable.value = SignInState(session = session)
    }

    fun signOut() {
        vault.clear()
        mutable.value = SignInState()
    }

    private fun AuthProblem.toNotice(): SignInNotice = when (this) {
        AuthProblem.WrongCredentials -> SignInNotice.WrongCredentials
        AuthProblem.TooManyTries -> SignInNotice.TooManyTries
        AuthProblem.Disabled -> SignInNotice.Disabled
        AuthProblem.Offline -> SignInNotice.Offline
        AuthProblem.EmailTaken, AuthProblem.WeakPassword, AuthProblem.Unknown -> SignInNotice.Unknown
    }
}
