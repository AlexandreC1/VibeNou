package com.vibenou.core.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class SignInNotice { NeedEmail, NeedPassword, WrongCredentials, TooManyTries, Disabled, Offline, Unknown, ResetSent }

data class SignInState(
    val email: String = "",
    val password: String = "",
    val busy: Boolean = false,
    val notice: SignInNotice? = null,
    val session: Session? = null,
)

class SignInModel(private val gateway: AuthGateway, private val vault: SessionVault) {
    private val mutable = MutableStateFlow(SignInState(session = vault.read()))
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
                vault.write(result.session)
                mutable.update { it.copy(busy = false, password = "", session = result.session) }
            }
            is AuthResult.Failure -> mutable.update { it.copy(busy = false, notice = result.problem.toNotice()) }
        }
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

    fun signOut() {
        vault.clear()
        mutable.value = SignInState()
    }

    private fun looksLikeEmail(value: String): Boolean {
        val at = value.indexOf('@')
        return at > 0 && value.indexOf('.', at) > at + 1 && !value.endsWith('.') && ' ' !in value
    }

    private fun AuthProblem.toNotice(): SignInNotice = when (this) {
        AuthProblem.WrongCredentials -> SignInNotice.WrongCredentials
        AuthProblem.TooManyTries -> SignInNotice.TooManyTries
        AuthProblem.Disabled -> SignInNotice.Disabled
        AuthProblem.Offline -> SignInNotice.Offline
        AuthProblem.Unknown -> SignInNotice.Unknown
    }
}
