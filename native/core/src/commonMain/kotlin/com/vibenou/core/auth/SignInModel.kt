package com.vibenou.core.auth

import com.vibenou.core.me.Kept
import com.vibenou.core.me.PASSWORD_MIN
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

const val MAIL_CODE = 6

enum class SignInNotice { NeedEmail, NeedPassword, WrongCredentials, TooManyTries, Suspended, Offline, Unknown, PasswordChanged, Erased }

data class SignInState(
    val email: String = "",
    val password: String = "",
    val busy: Boolean = false,
    val notice: SignInNotice? = null,
    val session: Session? = null,
    val halfway: Session? = null,
    val code: String = "",
    val codeNotice: ProofNotice? = null,
    val reset: ResetState? = null,
)

enum class ResetNotice { NeedCode, WrongCode, NeedPassword, SentAgain, TooManyTries, Offline, Unknown }

data class ResetState(
    val email: String,
    val code: String = "",
    val password: String = "",
    val busy: Boolean = false,
    val notice: ResetNotice? = null,
)

class SignInModel(
    private val gateway: AuthGateway,
    private val vault: SessionVault,
    private val language: () -> String,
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
        if (problem == null) {
            val passed = session.copy(step = Step.On)
            vault.write(passed)
            mutable.value = SignInState(session = passed)
            return
        }
        mutable.update { it.copy(busy = false, codeNotice = problem) }
    }

    fun erased() {
        vault.clear()
        mutable.value = SignInState(notice = SignInNotice.Erased)
    }

    suspend fun forgot() {
        val now = mutable.value
        if (now.busy) return
        val email = now.email.trim()
        if (!looksLikeEmail(email)) {
            mutable.update { it.copy(notice = SignInNotice.NeedEmail) }
            return
        }
        mutable.update { it.copy(busy = true, notice = null) }
        val problem = gateway.forgot(email, language())
        mutable.update {
            if (problem == null) it.copy(busy = false, reset = ResetState(email)) else it.copy(busy = false, notice = problem.toNotice())
        }
    }

    fun resetCode(value: String) = reset { it.copy(code = value.filter(Char::isDigit).take(MAIL_CODE), notice = null) }

    fun resetPassword(value: String) = reset { it.copy(password = value, notice = null) }

    fun leaveReset() = mutable.update { it.copy(reset = null) }

    suspend fun sendCodeAgain() {
        val now = mutable.value.reset?.takeIf { !it.busy } ?: return
        reset { it.copy(busy = true, notice = null) }
        val problem = gateway.forgot(now.email, language())
        reset { it.copy(busy = false, notice = problem?.toReset() ?: ResetNotice.SentAgain) }
    }

    suspend fun changePassword() {
        val now = mutable.value.reset?.takeIf { !it.busy } ?: return
        val missing = when {
            now.code.length < MAIL_CODE -> ResetNotice.NeedCode
            now.password.length < PASSWORD_MIN -> ResetNotice.NeedPassword
            else -> null
        }
        if (missing != null) return reset { it.copy(notice = missing) }
        reset { it.copy(busy = true, notice = null) }
        val problem = gateway.reset(now.email, now.code, now.password)
        if (problem == null) mutable.value = SignInState(email = now.email, notice = SignInNotice.PasswordChanged)
        else reset { it.copy(busy = false, notice = problem.toReset()) }
    }

    private fun reset(edit: (ResetState) -> ResetState) = mutable.update { it.copy(reset = it.reset?.let(edit)) }

    private fun AuthProblem.toReset(): ResetNotice = when (this) {
        AuthProblem.WrongCode -> ResetNotice.WrongCode
        AuthProblem.TooManyTries -> ResetNotice.TooManyTries
        AuthProblem.Offline -> ResetNotice.Offline
        else -> ResetNotice.Unknown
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
        AuthProblem.Suspended -> SignInNotice.Suspended
        AuthProblem.Offline -> SignInNotice.Offline
        else -> SignInNotice.Unknown
    }
}
