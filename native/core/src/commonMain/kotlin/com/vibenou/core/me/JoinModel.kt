package com.vibenou.core.me

import com.vibenou.core.auth.AuthGateway
import com.vibenou.core.auth.AuthProblem
import com.vibenou.core.auth.AuthResult
import com.vibenou.core.auth.MAIL_CODE
import com.vibenou.core.auth.Session
import com.vibenou.core.auth.SessionVault
import com.vibenou.core.auth.looksLikeEmail
import com.vibenou.core.people.Interest
import com.vibenou.core.people.PhotoChoice
import com.vibenou.core.people.PromptId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class JoinStep { Account, About, Seeking, Interests, Words, Photo, Confirm }

enum class JoinNotice {
    NeedEmail, NeedPassword, EmailTaken, WeakPassword, TooManyTries, Suspended, NeedName, NeedBirth, TooYoung,
    NeedPlace, NeedChoice, NeedCode, WrongCode, SentAgain, Offline, Unknown,
}

data class JoinState(
    val step: JoinStep = JoinStep.Account,
    val email: String = "",
    val password: String = "",
    val birthText: String = "",
    val age: Int? = null,
    val code: String = "",
    val draft: MyProfile = MyProfile(),
    val prompt: PromptId = PromptId.MakesMeLaugh,
    val photo: MyPhoto? = null,
    val steps: List<JoinStep> = joining,
    val busy: Boolean = false,
    val notice: JoinNotice? = null,
    val session: Session? = null,
    val done: Boolean = false,
) {
    val position: Int get() = steps.indexOf(step)
    val editing: Boolean get() = steps.size == 1
    val canGoBack: Boolean get() = step != JoinStep.Confirm && (session == null || step != JoinStep.About || editing)
}

private val joining = listOf(
    JoinStep.Account, JoinStep.About, JoinStep.Seeking, JoinStep.Interests, JoinStep.Words, JoinStep.Photo,
)

interface DraftKeeper {
    fun read(): MyProfile?
    fun write(profile: MyProfile?)
}

class JoinModel(
    private val auth: AuthGateway,
    private val store: ProfileStore,
    private val vault: SessionVault,
    private val drafts: DraftKeeper,
    private val confirms: Boolean,
    private val language: () -> String,
    private val today: () -> String,
) {
    private val mutable = MutableStateFlow(JoinState())
    val state: StateFlow<JoinState> = mutable.asStateFlow()

    fun start(session: Session? = null) {
        val steps = if (confirms) joining + JoinStep.Confirm else joining
        val step = if (session == null) JoinStep.Account else JoinStep.About
        open(JoinState(step = step, steps = steps, session = session), drafts.read() ?: MyProfile())
    }

    fun edit(step: JoinStep, session: Session, profile: MyProfile, photo: MyPhoto?) =
        open(JoinState(step = step, steps = listOf(step), session = session, photo = photo), profile)

    fun email(value: String) = change { it.copy(email = value) }
    fun password(value: String) = change { it.copy(password = value) }
    fun name(value: String) = draft { it.copy(name = value.take(NAME_LIMIT)) }
    fun from(value: String) = draft { it.copy(from = value.take(PLACE_LIMIT)) }
    fun livesIn(value: String) = draft { it.copy(livesIn = value.take(PLACE_LIMIT)) }
    fun gender(value: Gender) = draft { it.copy(gender = value) }
    fun seeking(value: Seeking) = draft { it.copy(seeking = value) }
    fun photoChoice(value: PhotoChoice) = draft { it.copy(photoChoice = value) }
    fun photo(value: MyPhoto?) = change { it.copy(photo = value) }
    fun prompt(value: PromptId) = change { it.copy(prompt = value) }

    fun birth(value: String) = change {
        val digits = value.filter(Char::isDigit).take(8)
        val born = dateFrom(digits)
        it.copy(birthText = digits, age = born?.let { date -> ageOn(date, today()) }, draft = it.draft.copy(born = born))
    }

    fun code(value: String) = change { it.copy(code = value.filter(Char::isDigit).take(MAIL_CODE)) }

    fun interest(value: Interest) = draft {
        it.copy(interests = if (value in it.interests) it.interests - value else it.interests + value)
    }

    fun answer(value: String) = change {
        val text = value.take(ANSWER_LIMIT)
        val words = if (text.isBlank()) it.draft.words - it.prompt else it.draft.words + (it.prompt to text)
        it.copy(draft = it.draft.copy(words = words))
    }

    fun back(): Boolean {
        val now = mutable.value
        if (now.busy) return true
        if (!now.canGoBack) return false
        val before = now.steps.getOrNull(now.position - 1) ?: return false
        mutable.update { it.copy(step = before, notice = null) }
        return true
    }

    suspend fun next() {
        val now = mutable.value
        if (now.busy) return
        missing(now)?.let { problem ->
            mutable.update { it.copy(notice = problem) }
            return
        }
        when {
            now.step == JoinStep.Account -> register(now)
            now.step == JoinStep.Confirm -> confirm()
            now.editing || now.step == JoinStep.Photo -> save(now)
            else -> {
                drafts.write(now.draft)
                mutable.update { it.copy(step = it.steps[it.position + 1], notice = null) }
            }
        }
    }

    suspend fun sendAgain() {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true, notice = null) }
        val problem = askToConfirm()
        mutable.update { it.copy(busy = false, notice = problem?.toNotice() ?: JoinNotice.SentAgain) }
    }

    fun later() = mutable.update { it.copy(done = true) }

    private fun open(state: JoinState, profile: MyProfile) {
        mutable.value = state.copy(
            draft = profile,
            birthText = profile.born?.let(::digitsOf).orEmpty(),
            age = profile.born?.let { ageOn(it, today()) },
            prompt = profile.words.keys.firstOrNull() ?: PromptId.MakesMeLaugh,
        )
    }

    private suspend fun register(now: JoinState) {
        mutable.update { it.copy(busy = true, notice = null) }
        when (val result = auth.signUp(now.email.trim(), now.password)) {
            is AuthResult.Success -> {
                vault.write(result.session)
                mutable.update {
                    it.copy(busy = false, password = "", session = result.session, step = JoinStep.About)
                }
            }
            is AuthResult.Failure -> mutable.update { it.copy(busy = false, notice = result.problem.toNotice()) }
        }
    }

    private suspend fun save(now: JoinState) {
        val session = now.session ?: return
        mutable.update { it.copy(busy = true, notice = null) }
        val profile = now.draft.tidy().let { if (now.photo != null) it.copy(hasPhoto = true) else it }
        when (val kept = store.save(session.userId, session.email, profile, now.photo, isNew = !now.editing)) {
            is Kept.No -> mutable.update {
                it.copy(busy = false, notice = if (kept.offline) JoinNotice.Offline else JoinNotice.Unknown)
            }
            is Kept.Yes -> {
                drafts.write(null)
                if (JoinStep.Confirm in now.steps) {
                    val problem = askToConfirm()
                    mutable.update {
                        it.copy(busy = false, draft = profile, step = JoinStep.Confirm, notice = problem?.toNotice())
                    }
                } else {
                    mutable.update { it.copy(busy = false, draft = profile, done = true) }
                }
            }
        }
    }

    private suspend fun confirm() {
        val session = vault.read() ?: return
        mutable.update { it.copy(busy = true, notice = null) }
        val problem = auth.confirm(session, mutable.value.code)
        mutable.update { if (problem == null) it.copy(busy = false, done = true) else it.copy(busy = false, notice = problem.toNotice()) }
    }

    private suspend fun askToConfirm(): AuthProblem? {
        val session = vault.read() ?: return AuthProblem.Unknown
        return auth.sendConfirmation(session, language())
    }

    private fun missing(now: JoinState): JoinNotice? {
        val draft = now.draft
        val age = now.age
        return when (now.step) {
            JoinStep.Account -> when {
                !looksLikeEmail(now.email.trim()) -> JoinNotice.NeedEmail
                now.password.length < PASSWORD_MIN -> JoinNotice.NeedPassword
                else -> null
            }
            JoinStep.About -> when {
                draft.name.isBlank() -> JoinNotice.NeedName
                age == null || age !in 0..OLDEST -> JoinNotice.NeedBirth
                age < ADULT -> JoinNotice.TooYoung
                draft.livesIn.isBlank() -> JoinNotice.NeedPlace
                else -> null
            }
            JoinStep.Seeking -> if (draft.gender == null || draft.seeking == null) JoinNotice.NeedChoice else null
            JoinStep.Confirm -> if (now.code.length < MAIL_CODE) JoinNotice.NeedCode else null
            else -> null
        }
    }

    private fun MyProfile.tidy() = copy(
        name = name.trim(),
        from = from.trim(),
        livesIn = livesIn.trim(),
        words = words.mapValues { it.value.trim() },
    )

    private fun change(edit: (JoinState) -> JoinState) = mutable.update { edit(it).copy(notice = null) }

    private fun draft(edit: (MyProfile) -> MyProfile) = change { it.copy(draft = edit(it.draft)) }

    private fun AuthProblem.toNotice() = when (this) {
        AuthProblem.EmailTaken -> JoinNotice.EmailTaken
        AuthProblem.WeakPassword -> JoinNotice.WeakPassword
        AuthProblem.Suspended -> JoinNotice.Suspended
        AuthProblem.WrongCode -> JoinNotice.WrongCode
        AuthProblem.TooManyTries -> JoinNotice.TooManyTries
        AuthProblem.Offline -> JoinNotice.Offline
        AuthProblem.WrongCredentials, AuthProblem.Unknown -> JoinNotice.Unknown
    }
}
